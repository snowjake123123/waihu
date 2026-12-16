# 外呼二期缺陷修复回归报告

> 版本：v1.0（回归验证）
> 执行人：测试工程师（团队代理）｜执行日期：2026-12-16
> 被测代码：`dev/task-seat` HEAD `994654b`（用户告知）。取码方式：在上一轮基线（`main` 快照 + `line-capability.patch` + `task-seat.patch`，等价 `edf2651`）上应用 `feature-task-seat-fix/task-seat-fix-only.patch`（406 行、7 个文件：`db/18`、`WhCallTaskCustomerMapper`、`WhCallTaskServiceImpl`、`WhSeatServiceImpl` + 3 个测试类）。
> 对上一轮报告：[phase2-execution-report.md](./phase2-execution-report.md)（D1–D4）
> 约束：**未修改业务代码**；测试工程在 `/tmp/waihu-it4`，临时脚本在工作区外。

---

## 1. 回归结论

| 项 | 结果 |
|---|---|
| 后端单测 `mvn test` | **79/79 全绿**（较上轮 74 增加 5：新增 `WhMapperMappingParseTest` 1 条 + 任务/坐席服务用例 4 条） |
| 后端 `mvn -DskipTests package` | **成功**，`jiuhuo-wh-platform.jar` 64,005,355 bytes |
| 前端 `npm ci && npm run build` | **成功**（80 个包，`dist/` 正常） |
| 服务层集成（H2 MySQL 模式 + 真实 Mapper/Service） | **27/27 全绿**（上轮 25/27） |
| D1 启动阻断 | **关闭**：Tomcat 18097 + `Started WhPlatformApplication in 4.826s`，日志无 `SAXParseException`；本次 H2 集成上下文也未做任何转义即启动成功 |
| D2 暂停越权 | **关闭**：非归属人 4703，归属人正常暂停/继续 |
| D3 补建幂等 | **关闭**：连续两次执行不新增；新增授权后再执行生成 `C0003`，无唯一键冲突 |
| D4 多主技能组 | **关闭**：返回 4801，且关联与主技能组均未落库 |
| 回归（回调幂等 / 6 秒计费 / 线路选路） | **3/3 通过** |
| 准入结论 | **4 条缺陷全部关闭，可进入下一阶段**；遗留 3 项环境类验证（真实 MySQL 执行 18 号脚本、真实 Redis/线路商、UI/性能）不阻塞本期准入 |

---

## 2. 逐项回归证据

### 2.1 D1（S1）MyBatis 解析导致启动失败 —— 已修复

| 断言 | 实际 |
|---|---|
| 官方启动冒烟日志 | `Tomcat started on port(s): 18097 (http) with context path '/api'`；`Started WhPlatformApplication in 4.826 seconds`；全文 `SAXParseException / whCallTaskCustomerMapper` 命中 **0 次** |
| 本任务独立验证 | 使用修复后的 `WhCallTaskCustomerMapper`（**未加任何转义垫片**）启动 H2 集成上下文，27 条用例全部执行，无 Bean 创建失败 |
| 代码 | `WhCallTaskCustomerMapper.java:85` 已改为 `&lt;= NOW()`；新增 `WhMapperMappingParseTest` 对所有 `@Select("<script>")` 做解析守护（单测第 79 条） |
| 日志中的 `Unexpected error occurred in scheduled task` | 为**空库环境**导致（`Table "WH_CONFIG"/"WH_CALL_TASK" not found (this database is empty)`），非 D1 复发；真实库不存在该问题 |

### 2.2 D2（S2）暂停/继续越权 —— 已修复

| 断言 | 实际 | 结果 |
|---|---|---|
| 坐席 102 暂停坐席 101 的任务 | 返回 **4703「无权操作该任务」**，状态与日志不变 | PASS |
| 坐席 102 继续该任务 | 返回 **4703** | PASS |
| 归属人 101 暂停/继续 | 正常 `PAUSED`/`PENDING`，`PAUSE`/`RESUME` 日志齐全 | PASS |
| 无登录上下文（定时任务/内部调用） | `canManage` 放行，扫描重试用例正常 | PASS |

用例：`TaskLoopIT.tk09PauseOwnership`、`TaskLoopIT.pauseAndResume`、`TaskLoopIT.scanRetryDueAndTerminal`。
代码：`WhCallTaskServiceImpl.java:359-364、396-401、470-480`。

### 2.3 D3（S2）18 号脚本补建坐席号冲突 —— 已修复（H2 等价验证）

修复方式：补建序号改为「该租户已有最大序号 + ROW_NUMBER」，避免增量执行从 1 重排。

| 步骤 | 实际 | 结果 |
|---|---|---|
| 首次执行（2 条启用授权 + 1 条停用） | 生成 `C0001`、`C0002`；停用授权不补；`seat_id` 回填；`max_concurrent=1`；`OFFLINE` 状态行 2 条 | PASS |
| 第二次执行（无新增） | 坐席总数仍 2，坐席号不变 | PASS |
| 新增第 3 条授权后再执行 | 新增 `C0003`，无唯一键冲突 | PASS |

> 说明：H2 不支持 `CAST(... AS UNSIGNED)`，测试用 `CAST(... AS BIGINT)` 等价执行；`REGEXP_SUBSTR` H2 原生支持。**MySQL 8.0 上尚未实际执行**（见 §4）。
> 用例：`SeatAuthIT.backfillExistingAuths`；脚本：`db/18_task_seat.sql:346-371`。

### 2.4 D4（S3）多主技能组错误码 —— 已修复

| 断言 | 实际 | 结果 |
|---|---|---|
| 同一坐席绑定 2 个 `isPrimary=true` | 返回 **4801「主技能组最多只能设置 1 个」**（不再抛 `IllegalArgumentException`） | PASS |
| 失败后不落库 | 关联仍 2 条、`skill_group_id` 仍指向 VIP 组 | PASS |
| 正常绑定/主技能组回写 | `VIP` 组回写、2 条关联 | PASS |

用例：`SeatAuthIT.skillGroupBinding`；代码：`WhSeatServiceImpl.java:940-966`（`validateSkillGroups`），`save/update/bindSkills` 三处入口均校验。

### 2.5 关键 TK/ST 与 P0 回归（27/27）

| 类 | 条数 | 结果 |
|---|---|---|
| SchemaSmokeIT（启动 + 库表） | 1 | PASS |
| TaskLoopIT（TK-01/02/03/04/05/06/09/11/13） | 14 | PASS |
| SeatAuthIT（ST-01/02/04/05/06/07/10） | 9 | PASS |
| RegressionP0IT（6 秒计费、CDR 幂等、线路选路） | 3 | PASS |

上轮失败的 2 条（`tk09PauseOwnership`、`backfillExistingAuths`）均转为通过；正向能力（三策略分配、T7 原子领取与锁超时、重试、进度恒等式、状态机/90 秒心跳、通话中禁小休下线、并发上限、班长强切、配额、61s=0.132、重复回调不重复计费、选路）无回退。

---

## 3. 遗留问题（不阻塞准入）

| # | 问题 | 影响 | 建议 |
|---|---|---|---|
| R1 | 18 号脚本序号取「租户内所有坐席号数字后缀的最大值」，多应用前缀混用时新前缀会从全局最大值续号（如已有 `B0009`，新应用 `C` 首个为 `C0010`） | 不冲突、不影响功能，但各前缀序号不连续，可能与产品「每前缀从 0001 开始」预期不一致 | 产品确认口径；如需按前缀续号，`MAX` 子查询增加前缀分组 |
| R2 | `max_seq` 依赖坐席号末尾数字；若存在无数字的自定义坐席号（如 `VIP`），该行被 `MAX` 忽略 | 不影响编号冲突（唯一键仍在），仅少一个参考值 | 保持「自定义号不与自动号混用」的约束即可 |
| R3 | 18 号脚本仍未在真实 MySQL 8.0 执行 | `REGEXP_SUBSTR`、`CAST AS UNSIGNED`、生成列唯一键、`ALTER` 锁窗口未实测 | 预发库按「空库→重复执行→新增授权再执行」三步验证 |
| R4 | 真实 Redis（回调 nonce 防重放）、真实线路商拨测/计费、前端 UI（本次新增任务/坐席页面）、性能 P95 未验证 | 沿用上轮结论 | 联调环境补齐；UI 至少走查任务暂停/分配/重试与坐席看板 |
| R5 | 技能组校验在 `save/update/bindSkills` 中按组逐个 `selectById` | 批量绑定 N 个组时 N 次查询（N≤10，可接受） | 后续可合并为一次 `in` 查询 |

---

## 4. 结论与建议

- **D1–D4 全部修复并回归通过**，且 D1 已有独立单测守护（`WhMapperMappingParseTest`），D2/D3/D4 均有集成用例固化，可防回退。
- 构建链路（79 单测 / 打包 / 前端构建）与服务层 27 条集成用例全绿。
- **建议准入下一阶段**；上线前补：① 预发 MySQL 执行 18 号脚本三步验证；② 真实 Redis/线路商联调；③ 新增页面的 UI 走查与关键路径压测。
- 提醒：`db/18_task_seat.sql` 请在**扩容前**执行，避免与运行期应用生成坐席号并发（应用侧生成用租户前缀+序号，脚本用最大序号续号，两者并发仍可能撞号）。

---

## 5. 附：本次测试资产

- 集成工程（工作区外）：`/tmp/waihu-it4`（复制上轮 IT 工程，替换为修复后 `src/main` 与 `db`；仅保留 H2 方言垫片 `DATE_SUB → DATEADD`，**无任何业务代码转义**）
- 用例：`BaseIT`、`SchemaSmokeIT`、`TaskLoopIT`(14)、`SeatAuthIT`(9)、`RegressionP0IT`(3)
- 命令：`mvn test -Dtest='*IT'` → `Tests run: 27, Failures: 0, Errors: 0`
