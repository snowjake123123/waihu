# 账单与发票缺口 接口契约设计（充值流水 · 期末余额 · 开票 · 线路成本 · 对账）

> 适用版本：`waihu` main（基线 `dab9dff`），后端 `jiuhuo-wh-platform`、前端 `jiuhuo-wh-platform-web`。
> 性质：功能阶段的**契约级设计**（表结构 + 接口 + 权限码 + 前端改动 + 验收要点），不含实现代码。
> 关联：`03-line-design.md` §4.5（6 秒切片 + 线路成本入账单）、架构报告 G2/G4、R11（计费异常被吞）。

---

## 0. 现状与缺口（代码实证）

| 项 | 现状 | 证据 |
|---|---|---|
| 账单主表 | `wh_billing_invoice`：`period / total_calls / total_minutes / seat_count / minute_amount / seat_amount / monthly_amount / total_amount / status(UNPAID/PAID/VOID) / rule_id / rule_snapshot / paid_time` | `db/02_schema.sql` |
| 账户 | `wh_tenant_account`：`balance / credit_limit / arrears_amount / arrears_since / status` | `db/09_tenant_account.sql`（或 08） |
| 欠费明细 | `wh_arrears`：逐笔欠费 + `paid_amount` + `status(UNPAID/PAID)` | `db/08_seat_app_and_arrears.sql` |
| **充值** | **无表、无接口**。`balance` 只能靠人工改库或充值脚本 | 全仓无 recharge 相关代码 |
| **期末余额** | **无字段**。账单只有金额合计，无法回答「本期期初多少、充值多少、期末多少」 | `wh_billing_invoice` DDL |
| **开票** | **完全缺失**。无开票状态、无发票号、无抬头/税号/开户行，`status` 仅表示「账单是否已付」 | 同上 |
| 线路成本 | 现状 `wh_billing_usage` 只有客户费 `amount`，**无成本**；`03` 已设计 `line_cost` 与账单 `total_line_cost` | `03-line-design.md` §2.4 |
| 对账 | 无对账任务、无差异表；`settleFunds` 异常被吞（R11） | `WhBillingService.java:490` 附近 |
| 账单编号 | 无对外单号（只有雪花 `id`） | 同上 |

**结论**：现状能「算出账单金额」，但**资金闭环缺三块**：钱怎么进来（充值）、期末剩多少（余额台账）、发票怎么开（开票流），且成本未入账导致毛利不可算。本设计补齐「充值 → 消费 → 出账 → 开票 → 对账」全链。

---

## 1. 设计原则

1. **余额只由流水推导**：`wh_tenant_account.balance` 是缓存，权威值是 `wh_account_flow` 的累计；任何余额变更必须同步写一条流水（同事务）。
2. **充值幂等**：`order_no` 唯一，重复确认到账只生效一次。
3. **账单不可变**：出账后金额冻结，纠错走「调整单」（`ADJUST` 类型流水 + 下期账单），不直接改历史账单。
4. **成本与售价分离**：`wh_billing_usage` 同时存 `amount`（对客户）与 `line_cost`（对平台），账单表存汇总；**成本字段永不出现在租户端接口**。
5. **开票与账单解耦**：一张账单可多次开票（分期），但累计开票金额 ≤ 该账单已支付金额。

---

## 2. 数据模型

### 2.1 新表 `wh_recharge`（充值流水）

```sql
CREATE TABLE `wh_recharge` (
  `id` bigint NOT NULL COMMENT '主键',
  `recharge_no` varchar(32) NOT NULL COMMENT '充值单号 RC+yyyyMMdd+序号',
  `order_no` varchar(64) NOT NULL COMMENT '外部支付单号/银行流水号（幂等键）',
  `tenant_id` bigint NOT NULL COMMENT '充值租户',
  `tenant_name` varchar(128) DEFAULT NULL,
  `org_id` bigint NOT NULL DEFAULT '0' COMMENT '归属组织，0=租户级',
  `amount` decimal(14,2) NOT NULL COMMENT '充值金额（元）',
  `gift_amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '赠送金额（元），不计入开票额',
  `channel` varchar(16) NOT NULL DEFAULT 'OFFLINE' COMMENT 'BANK/ALIPAY/WECHAT/OFFLINE线下',
  `pay_status` varchar(16) NOT NULL DEFAULT 'UNPAID' COMMENT 'UNPAID待确认/PAID已到账/FAILED失败/REFUND已退款',
  `pay_time` datetime DEFAULT NULL COMMENT '到账时间',
  `transaction_no` varchar(64) DEFAULT NULL COMMENT '渠道交易号',
  `balance_before` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '充值前余额',
  `balance_after` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '充值后余额',
  `invoice_apply_id` bigint DEFAULT NULL COMMENT '已开票申请id，可空',
  `voucher_url` varchar(500) DEFAULT NULL COMMENT '回单/凭证附件',
  `remark` varchar(255) DEFAULT NULL,
  `operator_id` bigint DEFAULT NULL COMMENT '确认到账操作人',
  `operator_name` varchar(64) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_recharge_no` (`recharge_no`),
  UNIQUE KEY `uk_recharge_order` (`order_no`,`delete_flag`),
  KEY `idx_recharge_tenant` (`tenant_id`,`pay_status`,`pay_time`),
  KEY `idx_recharge_status` (`pay_status`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='租户充值流水';
```

### 2.2 新表 `wh_account_flow`（账户统一流水，余额唯一权威来源）

```sql
CREATE TABLE `wh_account_flow` (
  `id` bigint NOT NULL COMMENT '主键',
  `flow_no` varchar(32) NOT NULL COMMENT '流水号 AF+yyyyMMdd+序号',
  `tenant_id` bigint NOT NULL,
  `org_id` bigint NOT NULL DEFAULT '0',
  `flow_type` varchar(16) NOT NULL COMMENT 'RECHARGE充值/CONSUME消费/ADJUST调整/REFUND退款/ARREARS_PAY欠费补缴/GIFT赠送',
  `direction` tinyint NOT NULL COMMENT '1入账 -1出账',
  `amount` decimal(14,2) NOT NULL COMMENT '发生额（正数）',
  `balance_before` decimal(14,2) NOT NULL,
  `balance_after` decimal(14,2) NOT NULL,
  `biz_type` varchar(24) DEFAULT NULL COMMENT '关联业务：RECHARGE/CALL/INVOICE/ARREARS',
  `biz_id` bigint DEFAULT NULL COMMENT '关联业务id',
  `biz_no` varchar(64) DEFAULT NULL COMMENT '关联单号（通话流水号/充值单号/账单号）',
  `period` varchar(8) DEFAULT NULL COMMENT '所属账期 yyyy-MM',
  `remark` varchar(255) DEFAULT NULL,
  `operator_id` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_flow_no` (`flow_no`),
  KEY `idx_flow_tenant_time` (`tenant_id`,`create_time`),
  KEY `idx_flow_biz` (`biz_type`,`biz_id`),
  KEY `idx_flow_period` (`tenant_id`,`period`,`flow_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账户资金流水';
```

> `balance_before/after` 冗余存储，便于任意时点复算与对账；`uk_flow_no` 防重复入账。**余额只能由本表推导**，`wh_tenant_account.balance` 仅为缓存列，两者不一致即视为故障。

### 2.3 新表 `wh_invoice_apply`（开票申请）

```sql
CREATE TABLE `wh_invoice_apply` (
  `id` bigint NOT NULL COMMENT '主键',
  `apply_no` varchar(32) NOT NULL COMMENT '申请单号 IV+yyyyMMdd+序号',
  `tenant_id` bigint NOT NULL,
  `tenant_name` varchar(128) DEFAULT NULL,
  `period` varchar(8) DEFAULT NULL COMMENT '指定账期，空=按金额自由开票',
  `invoice_type` varchar(16) NOT NULL DEFAULT 'ELECTRONIC' COMMENT 'ELECTRONIC电子普票/SPECIAL专票/NORMAL纸质普票',
  `title_type` varchar(16) NOT NULL DEFAULT 'COMPANY' COMMENT 'COMPANY企业/PERSONAL个人',
  `title` varchar(200) NOT NULL COMMENT '发票抬头',
  `tax_no` varchar(32) DEFAULT NULL COMMENT '纳税人识别号',
  `bank_name` varchar(128) DEFAULT NULL COMMENT '开户行（专票必填）',
  `bank_account` varchar(64) DEFAULT NULL COMMENT '银行账号（专票必填）',
  `reg_address` varchar(255) DEFAULT NULL COMMENT '注册地址（专票必填）',
  `reg_phone` varchar(32) DEFAULT NULL COMMENT '注册电话（专票必填）',
  `receive_email` varchar(128) DEFAULT NULL COMMENT '电子票接收邮箱',
  `receive_name` varchar(64) DEFAULT NULL COMMENT '纸质票收件人',
  `receive_phone` varchar(32) DEFAULT NULL,
  `receive_address` varchar(255) DEFAULT NULL,
  `amount` decimal(14,2) NOT NULL COMMENT '申请开票金额（不含赠送）',
  `tax_rate` decimal(5,2) DEFAULT NULL COMMENT '税率%',
  `status` varchar(16) NOT NULL DEFAULT 'APPLIED' COMMENT 'APPLIED已申请/APPROVED已审核/ISSUED已开票/REJECTED已驳回/CANCELLED已撤销',
  `invoice_no` varchar(32) DEFAULT NULL COMMENT '发票号码',
  `invoice_code` varchar(32) DEFAULT NULL COMMENT '发票代码',
  `issued_time` datetime DEFAULT NULL COMMENT '开票时间',
  `file_url` varchar(500) DEFAULT NULL COMMENT '电子票文件/寄送凭证',
  `express_no` varchar(64) DEFAULT NULL COMMENT '快递单号（纸质票）',
  `reject_reason` varchar(255) DEFAULT NULL,
  `audit_by` bigint DEFAULT NULL,
  `audit_name` varchar(64) DEFAULT NULL,
  `audit_time` datetime DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apply_no` (`apply_no`),
  KEY `idx_apply_tenant` (`tenant_id`,`status`,`create_time`),
  KEY `idx_apply_status` (`status`,`create_time`),
  KEY `idx_apply_period` (`tenant_id`,`period`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='开票申请';
```

### 2.4 存量表变更

```sql
-- 账户：增加累计与结算字段（balance 仍是缓存，权威为流水）
ALTER TABLE `wh_tenant_account`
  ADD COLUMN `total_recharge` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '累计充值（含赠送）' AFTER `balance`,
  ADD COLUMN `total_consumed` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '累计消费（已出账+未出账）' AFTER `total_recharge`,
  ADD COLUMN `unbilled_amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '未出账消费（当期已发生未出账）' AFTER `total_consumed`,
  ADD COLUMN `last_settle_time` datetime DEFAULT NULL COMMENT '最近结算/出账时间' AFTER `arrears_since`;

-- 账单：补齐「期初/充值/消费/期末/成本毛利/单号/账期边界」
ALTER TABLE `wh_billing_invoice`
  ADD COLUMN `bill_no` varchar(32) DEFAULT NULL COMMENT '账单号 BL+yyyyMM+序号' AFTER `org_name`,
  ADD COLUMN `period_start` date DEFAULT NULL COMMENT '账期起（含）' AFTER `period`,
  ADD COLUMN `period_end` date DEFAULT NULL COMMENT '账期止（含）' AFTER `period_start`,
  ADD COLUMN `period_start_balance` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '期初余额' AFTER `total_amount`,
  ADD COLUMN `recharge_amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '本期充值合计' AFTER `period_start_balance`,
  ADD COLUMN `consume_amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '本期消费合计（=total_amount）' AFTER `recharge_amount`,
  ADD COLUMN `adjust_amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '本期调整（补计/冲抵，可为负）' AFTER `consume_amount`,
  ADD COLUMN `period_end_balance` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '期末余额' AFTER `adjust_amount`,
  ADD COLUMN `invoice_amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '已开票金额' AFTER `period_end_balance`,
  ADD COLUMN `due_date` date DEFAULT NULL COMMENT '应付日期' AFTER `paid_time`,
  ADD COLUMN `total_line_cost` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '线路成本合计（仅平台可见）' AFTER `invoice_amount`,
  ADD COLUMN `gross_profit` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '毛利=total_amount-total_line_cost' AFTER `total_line_cost`,
  ADD COLUMN `late_usage_count` int NOT NULL DEFAULT '0' COMMENT '迟到补单条数' AFTER `gross_profit`,
  ADD UNIQUE KEY `uk_bill_no` (`bill_no`),
  ADD KEY `idx_invoice_period_status` (`tenant_id`,`period`,`status`);
```

> `wh_billing_rule` 的 6 秒切片三列（`bill_step_sec/min_bill_sec/cross_period`）与 `wh_billing_usage` 的 `line_cost` 已在 `03-line-design.md` §2.4 定义，本设计直接复用，不重复声明。

---

## 3. 接口契约

> 统一 `POST + JSON`、分页 `{total,list}`、ID 出参字符串、`BaseResult` 包装；**租户端接口永不返回 `total_line_cost/gross_profit`**（字段级裁剪，不是前端隐藏）。

### 3.1 充值

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| R1 | POST | `/wh/platform/recharge/page` | `menu.platform.recharge` | 充值流水（租户/渠道/状态/时间） |
| R2 | POST | `/wh/platform/recharge/save` | `btn.platform.recharge.add` | 登记充值（默认 `UNPAID`） |
| R3 | POST | `/wh/platform/recharge/confirm` | `btn.platform.recharge.confirm` | 确认到账（核心：幂等 + 上账 + 写流水 + 解冻欠费） |
| R4 | POST | `/wh/platform/recharge/cancel` | `btn.platform.recharge.add` | 撤销未到账单 |
| R5 | POST | `/wh/platform/recharge/refund` | `btn.platform.recharge.confirm` | 退款（生成反向流水，校验余额充足） |
| R6 | POST | `/wh/tenant/recharge/page` | `menu.tenant.invoice` | 租户查看自己的充值记录（只读） |

**R2 入参**：`{ "tenantId":"...", "orgId":"0", "amount":10000.00, "giftAmount":500.00, "channel":"BANK", "orderNo":"BANK20261216001", "payTime":null, "remark":"Q4 预付", "voucherUrl":"..." }`
**R3 入参**：`{ "id":"...", "transactionNo":"...", "payTime":"2026-12-16 10:00:00" }`
**R3 出参**：`{ "rechargeNo":"RC20261216001", "amount":10000.00, "balanceBefore":2340.50, "balanceAfter":12840.50, "flowNo":"AF20261216009", "tenantStatus":1 }`

**R3 服务端必须做的事（顺序）**
1. `SELECT ... FOR UPDATE` 锁 `wh_recharge` 行，校验 `pay_status=UNPAID`（已 PAID 直接返回成功，幂等）。
2. 锁 `wh_tenant_account` 行，`balance += amount + gift`，`total_recharge += amount + gift`。
3. 写 `wh_account_flow`：`RECHARGE`（`amount`）与 `GIFT`（`gift`）两条，`balance_before/after` 精确。
4. 若 `tenant_account.status=2`（欠费停用）且 `balance >= 0` → 置回 `1`，并把可覆盖的 `wh_arrears` 逐笔冲销（写 `ARREARS_PAY` 流水）。
5. 更新 `wh_recharge.pay_status=PAID`，写 `wh_operation_audit`。

**幂等**：`uk_recharge_order(order_no)`；R3 重复调用返回同一结果，不重复上账。

### 3.2 余额与流水

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| A1 | GET | `/wh/tenant/account` | `menu.tenant.overview` | 当前余额/信用/欠费/未出账/预计期末 |
| A2 | POST | `/wh/tenant/account/flow/page` | `menu.tenant.overview` | 资金流水分页（类型/时间/账期） |
| A3 | GET | `/wh/platform/account/{tenantId}` | `menu.platform.tenant` | 运营视角账户详情（含总额、成本、毛利） |

**A1 出参**

```json
{ "data": { "tenantId": "1900...001", "balance": 12840.50, "creditLimit": 5000.00,
            "available": 17840.50, "arrearsAmount": 0.00, "unbilledAmount": 1286.40,
            "status": 1, "statusText": "正常",
            "currentPeriod": "2026-12", "periodStartBalance": 2340.50,
            "periodRecharge": 10000.00, "periodConsume": 1286.40,
            "estimateEndBalance": 11054.10 } }
```

> `available = balance + creditLimit - arrearsAmount`；`estimateEndBalance` 为「按当前消费速率的预测值」，前端需标注「预测」。

### 3.3 账单

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| B1 | POST | `/wh/tenant/invoice/page` | `menu.tenant.invoice` | 账单列表（含账单号/状态/应付/已开票） |
| B2 | GET | `/wh/tenant/invoice/{id}` | `menu.tenant.invoice` | 账单详情（期初/充值/消费/调整/期末/明细入口；**无成本字段**） |
| B3 | POST | `/wh/tenant/invoice/{id}/pay` | `btn.tenant.invoice.pay` | 余额支付（现有能力补齐：从 balance 扣减并写流水） |
| B4 | POST | `/wh/platform/invoice/generate` | `btn.platform.invoice.generate` | 生成账单（参数：period、tenantIds、dryRun） |
| B5 | POST | `/wh/platform/invoice/recalculate/{id}` | `btn.platform.invoice.generate` | 重算**草稿**账单（已出账拒绝） |
| B6 | POST | `/wh/platform/invoice/{id}/void` | `btn.platform.invoice.void` | 作废（生成反向调整，不物理删） |
| B7 | GET | `/wh/platform/invoice/{id}/profit` | `menu.platform.invoice` | 成本与毛利（平台专用） |

**B2 出参（关键结构）**

```json
{ "data": { "id": "2123...701", "billNo": "BL2026120001", "period": "2026-12",
  "periodStart": "2026-12-01", "periodEnd": "2026-12-31",
  "totalCalls": 12860, "totalMinutes": 21433, "seatCount": 24,
  "minuteAmount": 2571.96, "seatAmount": 2400.00, "monthlyAmount": 0.00,
  "totalAmount": 4971.96, "adjustAmount": -12.40, "consumeAmount": 4959.56,
  "rechargeAmount": 10000.00, "periodStartBalance": 2340.50,
  "periodEndBalance": 7380.94, "invoiceAmount": 0.00,
  "status": "UNPAID", "dueDate": "2027-01-15",
  "items": [ { "type": "MINUTE", "desc": "通话费 21,433 分钟", "amount": 2571.96 },
             { "type": "SEAT", "desc": "坐席费 24 个", "amount": 2400.00 } ] } }
```

**账单勾稽（服务端生成时强校验，不通过则拒绝出账）**

```
total_amount   = Σ wh_billing_usage.amount（period 内，delete_flag=0）
total_calls    = Σ 通话数
total_minutes  = Σ ceil(billable_sec/60)（仅展示，计费用切片）
consume_amount = total_amount + adjust_amount
period_end_balance = period_start_balance + recharge_amount - consume_amount
invoice_amount = Σ wh_invoice_apply(ISSUED).amount（关联本期账单）
```

### 3.4 开票

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| I1 | POST | `/wh/tenant/invoice/apply` | `btn.tenant.invoice.apply` | 提交开票申请 |
| I2 | POST | `/wh/tenant/invoice/apply/page` | `menu.tenant.invoice` | 我的开票记录与状态 |
| I3 | POST | `/wh/tenant/invoice/apply/cancel` | `btn.tenant.invoice.apply` | 撤销（仅 `APPLIED`） |
| I4 | POST | `/wh/platform/invoice/apply/page` | `menu.platform.invoice` | 开票申请管理 |
| I5 | POST | `/wh/platform/invoice/apply/audit` | `btn.platform.invoice.audit` | 审核通过/驳回 |
| I6 | POST | `/wh/platform/invoice/apply/issue` | `btn.platform.invoice.issue` | 登记已开票（发票号/代码/文件/快递） |

**I1 入参**

```json
{ "invoiceType": "SPECIAL", "titleType": "COMPANY",
  "title": "上海某某物流有限公司", "taxNo": "91310000MA1K3XXX",
  "bankName": "工商银行上海分行", "bankAccount": "1001...", 
  "regAddress": "上海市...", "regPhone": "021-...",
  "amount": 4959.56, "period": "2026-12",
  "billIds": ["2123...701"] }
```

**I1 校验（缺一不可）**
1. `amount ≤ 可开票金额`，其中 `可开票金额 = Σ已支付账单 total_amount − Σ已开票(ISSUED)金额 − Σ在途(APPLIED/APPROVED)金额`。
2. 赠送金额 `gift_amount` **不可开票**（充值登记时已隔离）。
3. `invoiceType=SPECIAL` 时 `taxNo/bankName/bankAccount/regAddress/regPhone` 必填。
4. `period` 指定时，`billIds` 必须属于该账期且已支付。
5. 同一 `billIds` 不可重复申请（在途或已开票）。

**I6 入参**：`{ "id":"...", "invoiceNo":"...", "invoiceCode":"...", "issuedTime":"...", "fileUrl":"...", "expressNo":"..." }`
→ 置 `ISSUED`，回写 `wh_billing_invoice.invoice_amount`，写 `wh_operation_audit`。

### 3.5 对账

| # | 方法 | 路径 | 权限码 | 说明 |
|---|---|---|---|---|
| C1 | POST | `/wh/platform/reconcile/run` | `btn.platform.reconcile` | 触发日/月对账（参数 `date` 或 `period`） |
| C2 | POST | `/wh/platform/reconcile/page` | `menu.platform.reconcile` | 对账结果列表（差异>阈值标红） |
| C3 | GET | `/wh/platform/reconcile/{id}` | `menu.platform.reconcile` | 差异明细（逐笔） |

**对账口径（四表勾稽）**

| 维度 | 口径 | 差异处理 |
|---|---|---|
| 消费 vs 账单 | `Σ usage.amount(period)` = `invoice.total_amount` | 不平则拒绝出账并列出差异通话 |
| 账单 vs 账户 | `期初 + 充值 − 消费 ± 调整 = 期末`；`Σ account_flow.amount` = `balance` 变动 | 不平则告警（疑似重复入账/漏流水） |
| 客户费 vs 线路成本 | `Σ usage.amount − Σ usage.line_cost = Σ invoice.gross_profit` | 毛利为负的租户/线路单独列 |
| 线路成本 vs 厂商账单 | `Σ usage.line_cost(group by line_id)` vs 厂商月账单 | 差异 > 1% 告警（`03` §4.5.5） |
| 欠费 vs 账单 | `Σ arrears.amount − Σ arrears.paid_amount` = `tenant_account.arrears_amount` | 不平则重建欠费 |

**C1 出参**：`{ "reconcileNo":"RC...", "period":"2026-12", "tenants":128, "diffCount":3, "diffAmount":-42.60, "status":"PARTIAL" }`

### 3.6 权限码汇总

| 权限码 | 端 | 说明 |
|---|---|---|
| `menu.tenant.invoice` / `menu.tenant.overview` | 企业端 | 账单、余额菜单 |
| `btn.tenant.invoice.pay` / `.apply` | 企业端 | 支付、申请开票 |
| `menu.platform.recharge` | 平台端 | 充值管理菜单 |
| `btn.platform.recharge.add` / `.confirm` | 平台端 | 登记、确认到账 |
| `menu.platform.invoice` | 平台端 | 账单与开票管理 |
| `btn.platform.invoice.generate` / `.void` / `.audit` / `.issue` | 平台端 | 出账、作废、审核、开票 |
| `menu.platform.reconcile` / `btn.platform.reconcile` | 平台端 | 对账查看与触发 |

---

## 4. 前端改动

| 位置 | 改动 |
|---|---|
| `views/tenant/invoice/index.vue` | 列表加「账单号/应付/已开票/状态」；行操作加「详情」「去支付」「申请开票」；顶部加余额卡（余额/可用/欠费/本期预测期末） |
| 新增 `views/tenant/invoice/components/BillDetailDrawer.vue` | 期初 → 充值 → 消费 → 调整 → 期末 的账单流水式展示 + 费用项表 + 明细导出；**不出现成本与毛利** |
| 新增 `views/tenant/invoice/components/InvoiceApplyDialog.vue` | 开票表单（类型/抬头/税号/开户行/金额/接收方式），实时校验可开票金额与必填项 |
| `views/tenant/overview/index.vue` | 加「账户余额」「未出账消费」「预计期末余额」三卡，点击跳账单页 |
| 新增 `views/platform/recharge/index.vue` | 充值流水列表 + 登记抽屉 + 确认到账（二次确认 + 凭证预览）+ 撤销/退款 |
| `views/platform/invoice/index.vue` | 加「开票管理」Tab（审核/开票登记）、账单详情加「成本/毛利」区（仅平台） |
| 新增 `views/platform/reconcile/index.vue` | 对账任务列表 + 差异明细（按维度分组，支持导出） |
| `api/wh/billing.js`（新增） | 导出 R/A/B/I/C 系列；**成本字段仅在 platform 模块中定义**，从代码层隔离泄露面 |

交互约束：
- 「确认到账」必须显示「充值前余额 → 充值后余额」，二次确认；
- 开票金额输入框上限为后端返回的 `invoiceableAmount`，超限即时报错；
- 对账差异行支持「下钻到通话」；
- 租户端所有金额保留 2 位、千分位；时间统一 `Asia/Shanghai`。

---

## 5. 兼容、灰度与回滚

| 项 | 策略 |
|---|---|
| 存量账户 | 上线时用 `balance` 现状生成一条 `ADJUST` 期初流水（`remark=初始化期初`），之后只增不改 |
| 存量账单 | 不回填新字段；历史账单 `bill_no` 按 `BL+period+序号` 补号（脚本，幂等） |
| 出账逻辑 | `billing.invoice.v2=true` 开关控制是否走新勾稽与成本汇总；关闭则行为与现在一致 |
| 成本字段 | 仅平台端返回；租户端 DTO 不包含该字段（编译期隔离，避免误加） |
| 回滚 | 新表独立 + 加列可空；关闭 `billing.invoice.v2` 即回旧出账；充值/开票为新增功能，停用不影响既有账单 |
| 资金风险 | 所有余额变更必须走 `wh_account_flow`；上线前用「流水重算余额 = 账户余额」脚本做一次全量校验，差异为 0 才放量 |

---

## 6. 验收要点

| # | 场景 | 预期 |
|---|---|---|
| D1 | 同一 `order_no` 重复确认到账 | 只上账一次，流水 1 条，返回同一结果 |
| D2 | 充值 10000 + 赠送 500 | 余额 +10500；流水两条（RECHARGE/GIFT）；可开票金额只含 10000 |
| D3 | 欠费停用租户充值后余额 ≥ 0 | 状态自动恢复为 1，欠费逐笔冲销并写 `ARREARS_PAY` 流水 |
| D4 | 余额支付账单 | `balance` 扣减、写 CONSUME 流水、账单 `PAID`、`paid_time` 有值 |
| D5 | 账单勾稽不平 | 出账接口返回明确差异（哪几条通话），**不生成账单** |
| D6 | 期初/充值/消费/调整/期末 | 五个数满足 `期初+充值−消费±调整=期末`，且与流水一致 |
| D7 | 开票金额超过可开票额 | 拒绝（`4A01 超出可开票金额`），返回可开票上限 |
| D8 | 专票缺开户行 | 拒绝，字段级错误提示 |
| D9 | 同一账单重复申请开票 | 在途/已开票时拒绝，提示申请单号 |
| D10 | 开票登记后账单 | `invoice_amount` 增加，账单状态不变（仍按支付状态） |
| D11 | 租户端请求账单详情 | 响应体中**不存在** `total_line_cost/gross_profit` 字段（断言 DTO 序列化结果） |
| D12 | 月对账 | 四表勾稽全部为 0 差异；人为改一条 usage 金额后重跑，能定位到该条 |
| D13 | 迟到补单 | 计入 `late_usage_count`，次月账单出现「上期补计」调整项 |
| D14 | 性能 | 1,000 租户月度出账 < 5min；账单详情 P95 < 300ms；流水分页 P95 < 200ms |
| D15 | 并发 | 同一账单并发「确认到账」与「支付」，行锁保证不出现负余额与重复流水 |
