-- =====================================================================
-- 久火外呼平台 · 独立库表结构
-- 目标库：jiuhuo_wh    字符集：utf8mb4
-- 来源：由 ERP 库 jh-erp-tmp3 现有 23 张 wh_ 表结构原样导出
-- 执行：mysql -h<host> -P<port> -u<user> -p jiuhuo_wh < 02_schema.sql
-- =====================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS `wh_attention_list`;
CREATE TABLE `wh_attention_list` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `call_record_id` bigint NOT NULL COMMENT '通话记录id',
  `total_score` int NOT NULL COMMENT '总分',
  `score_json` json DEFAULT NULL COMMENT '评分明细',
  `status` varchar(20) NOT NULL DEFAULT 'OPEN' COMMENT '状态：OPEN待处理/PROCESSED已处理',
  `conclusion` varchar(500) DEFAULT NULL COMMENT '处理结论',
  `processor_id` bigint DEFAULT NULL COMMENT '处理人id',
  `process_time` datetime DEFAULT NULL COMMENT '处理时间',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_call_record` (`call_record_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2124100000000000004 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='主管关注列表';

DROP TABLE IF EXISTS `wh_billing_invoice`;
CREATE TABLE `wh_billing_invoice` (
  `id` bigint NOT NULL COMMENT '主键',
  `tenant_id` bigint NOT NULL,
  `org_id` bigint DEFAULT '0',
  `org_name` varchar(128) DEFAULT NULL,
  `period` varchar(8) NOT NULL COMMENT 'yyyy-MM',
  `total_calls` int DEFAULT '0',
  `total_minutes` int DEFAULT '0',
  `seat_count` int DEFAULT '0',
  `minute_amount` decimal(12,2) DEFAULT '0.00',
  `seat_amount` decimal(12,2) DEFAULT '0.00',
  `monthly_amount` decimal(12,2) DEFAULT '0.00',
  `total_amount` decimal(12,2) DEFAULT '0.00',
  `status` varchar(16) DEFAULT 'UNPAID' COMMENT 'UNPAID / PAID / VOID',
  `rule_id` bigint DEFAULT NULL,
  `rule_snapshot` text COMMENT '出账时的规则快照',
  `paid_time` datetime DEFAULT NULL,
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_invoice_period` (`tenant_id`,`org_id`,`period`,`delete_flag`),
  KEY `idx_invoice_period` (`period`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-账单';

DROP TABLE IF EXISTS `wh_billing_rule`;
CREATE TABLE `wh_billing_rule` (
  `id` bigint NOT NULL COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '计费对象租户',
  `org_id` bigint DEFAULT '0' COMMENT '计费对象组织，0=租户级',
  `org_name` varchar(128) DEFAULT NULL,
  `rule_name` varchar(64) NOT NULL COMMENT '规则名称',
  `billing_mode` varchar(16) NOT NULL COMMENT 'MINUTE 按分钟 / SEAT 按坐席 / MONTHLY 包月 / MINUTE_SEAT 分钟+坐席',
  `unit_price` decimal(12,4) DEFAULT '0.0000' COMMENT '元/分钟',
  `seat_price` decimal(12,2) DEFAULT '0.00' COMMENT '元/坐席/月',
  `monthly_fee` decimal(12,2) DEFAULT '0.00' COMMENT '包月费',
  `free_minutes` int DEFAULT '0' COMMENT '每月赠送分钟',
  `min_charge` decimal(12,2) DEFAULT '0.00' COMMENT '单次最低消费',
  `billing_cycle` varchar(8) DEFAULT 'MONTH' COMMENT '出账周期',
  `priority` int DEFAULT '0' COMMENT '优先级，大者优先',
  `status` tinyint DEFAULT '1' COMMENT '1生效 0停用',
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_rule_tenant_org` (`tenant_id`,`org_id`),
  KEY `idx_rule_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-计费规则';

DROP TABLE IF EXISTS `wh_billing_usage`;
CREATE TABLE `wh_billing_usage` (
  `id` bigint NOT NULL COMMENT '主键',
  `tenant_id` bigint NOT NULL,
  `org_id` bigint DEFAULT '0',
  `rule_id` bigint DEFAULT NULL,
  `call_record_id` bigint DEFAULT NULL COMMENT '通话记录ID',
  `call_no` varchar(64) DEFAULT NULL,
  `caller_user_id` bigint DEFAULT NULL,
  `caller_user_name` varchar(64) DEFAULT NULL,
  `duration_sec` int DEFAULT '0',
  `billable_minutes` int DEFAULT '0',
  `billing_mode` varchar(16) DEFAULT NULL,
  `unit_price` decimal(12,4) DEFAULT '0.0000',
  `seat_price` decimal(12,2) DEFAULT '0.00',
  `amount` decimal(12,2) DEFAULT '0.00' COMMENT '本条用量金额',
  `usage_date` date DEFAULT NULL,
  `period` varchar(8) DEFAULT NULL COMMENT 'yyyy-MM',
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_usage_record` (`call_record_id`,`delete_flag`),
  KEY `idx_usage_tenant_period` (`tenant_id`,`period`),
  KEY `idx_usage_org` (`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-用量流水';

DROP TABLE IF EXISTS `wh_call_analysis`;
CREATE TABLE `wh_call_analysis` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `call_record_id` bigint NOT NULL COMMENT '通话记录id',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/RUNNING/DONE/FAILED',
  `problems_json` json DEFAULT NULL COMMENT 'AI提取问题（待确认）',
  `score_json` json DEFAULT NULL COMMENT '五维评分{dimensions,total,pass}',
  `answer_json` json DEFAULT NULL COMMENT '推荐答案',
  `confirmed_problems` json DEFAULT NULL COMMENT '已确认问题',
  `confirmed_answer` text COMMENT '已确认答案',
  `confirm_user` bigint DEFAULT NULL COMMENT '确认人',
  `confirm_time` datetime DEFAULT NULL COMMENT '确认时间',
  `ai_draft_mark` tinyint NOT NULL DEFAULT '0' COMMENT '是否AI拟稿',
  `retry_count` int NOT NULL DEFAULT '0',
  `last_error` varchar(500) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_call` (`call_record_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2123614140158808066 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='通话分析';

DROP TABLE IF EXISTS `wh_call_record`;
CREATE TABLE `wh_call_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `call_no` varchar(32) NOT NULL COMMENT '通话编号',
  `call_time` datetime NOT NULL COMMENT '通话时间（发起时间）',
  `call_end_time` datetime DEFAULT NULL COMMENT '通话结束时间',
  `answer_time` datetime DEFAULT NULL COMMENT '接通时间（服务端计时基准，空表示未接通）',
  `caller_user_id` bigint NOT NULL COMMENT '主叫人（员工）id',
  `caller_user_name` varchar(50) NOT NULL COMMENT '主叫人姓名',
  `caller_phone` varchar(20) NOT NULL COMMENT '主叫号码（外显号码）',
  `caller_org_id` bigint DEFAULT NULL COMMENT '主叫人组织ID',
  `callee_name` varchar(50) DEFAULT NULL COMMENT '被叫联系人姓名',
  `callee_phone` varchar(20) NOT NULL COMMENT '被叫号码',
  `target_company` varchar(200) DEFAULT NULL COMMENT '对方公司名称',
  `recognized_company` varchar(200) DEFAULT NULL COMMENT '未建档时识别到的公司名称',
  `recognized_identity` varchar(200) DEFAULT NULL COMMENT '未建档时识别到的身份线索',
  `recognize_status` varchar(20) DEFAULT 'NONE' COMMENT '识别状态：NONE未识别/DONE已识别',
  `target_type` varchar(20) NOT NULL DEFAULT 'OTHER' COMMENT '档案归属：CUSTOMER客户/SUPPLIER供货商/LOGISTICS承运商/OTHER其他（历史 CARRIER→LOGISTICS、DEALINGS→OTHER 读取兼容）',
  `claim_status` varchar(20) DEFAULT 'NONE' COMMENT '是否已认领：NONE未认领/CLAIMED已认领/IGNORED暂不建档',
  `target_id` bigint DEFAULT NULL COMMENT '档案id（客户/供应商/物流档案id）',
  `duration_sec` int NOT NULL DEFAULT '0' COMMENT '通话时长（秒）',
  `recording_url` varchar(500) DEFAULT NULL COMMENT '录音文件URL',
  `recording_expire` date DEFAULT NULL COMMENT '录音保存到期日',
  `retention_months` int DEFAULT NULL COMMENT '录音保存期档位（月）：3/6/12',
  `transcript_text` mediumtext COMMENT '转写文本全文',
  `transcript_retention_months` int DEFAULT NULL COMMENT '转写保存期档位（月）：3/6/12/72',
  `platform_type` varchar(32) DEFAULT NULL COMMENT '线路平台类型：MOCK/ALI_CCC/GENERIC_HTTP',
  `platform_call_id` varchar(64) DEFAULT NULL COMMENT '线路平台侧通话ID（用于CDR回调对账）',
  `summary_code` varchar(32) DEFAULT NULL COMMENT '跟进小结编码（如 SM-20261103-0021）',
  `summary_text` text COMMENT '跟进小结内容',
  `fee` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '本通电话费用（元）',
  `status` varchar(20) NOT NULL DEFAULT 'COMPLETED' COMMENT '通话状态：COMPLETED已完成/NO_ANSWER未接通/BUSY占线/INVALID空号',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` bigint DEFAULT NULL COMMENT '创建人',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_call_no` (`call_no`),
  KEY `idx_caller_user` (`caller_user_id`,`call_time`),
  KEY `idx_callee_phone` (`callee_phone`),
  KEY `idx_target` (`target_type`,`target_id`),
  KEY `idx_call_time` (`call_time`),
  KEY `idx_wh_record_caller` (`caller_user_id`),
  KEY `idx_wh_record_target` (`target_type`,`target_id`),
  KEY `idx_wh_record_time` (`call_time`),
  KEY `idx_wh_record_org` (`caller_org_id`),
  KEY `idx_wh_call_platform_call` (`platform_call_id`),
  KEY `idx_wh_record_tenant_time` (`tenant_id`,`call_time`),
  KEY `idx_wh_record_tenant_status_time` (`tenant_id`,`status`,`call_time`),
  KEY `idx_wh_record_tenant_caller_time` (`tenant_id`,`caller_user_id`,`call_time`),
  KEY `idx_wh_record_tenant_org_time` (`tenant_id`,`caller_org_id`,`call_time`),
  KEY `idx_wh_record_tenant_callee` (`tenant_id`,`callee_phone`),
  KEY `idx_wh_record_tenant_platform` (`tenant_id`,`platform_call_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2123645812640145411 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼通话记录表';

DROP TABLE IF EXISTS `wh_call_task`;
CREATE TABLE `wh_call_task` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `task_no` varchar(32) NOT NULL COMMENT '任务编号',
  `task_name` varchar(100) NOT NULL COMMENT '任务名称',
  `source_type` varchar(20) NOT NULL COMMENT '来源：CUSTOMER客户/CLUE线索/MANUAL手工',
  `total_count` int NOT NULL DEFAULT '0' COMMENT '名单总量',
  `called_count` int NOT NULL DEFAULT '0' COMMENT '已拨打数',
  `connected_count` int NOT NULL DEFAULT '0' COMMENT '接通数',
  `owner_user_id` bigint NOT NULL COMMENT '归属坐席id',
  `owner_user_name` varchar(50) NOT NULL COMMENT '归属坐席姓名',
  `owner_org_id` bigint NOT NULL COMMENT '归属组织id',
  `plan_time` datetime DEFAULT NULL COMMENT '计划拨打时间',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING待拨/DIALING已拨/DONE已完成/CLOSED已关闭',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_no` (`task_no`),
  KEY `idx_owner` (`owner_user_id`,`status`),
  KEY `idx_org` (`owner_org_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2123700000000000003 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼任务（批次）';

DROP TABLE IF EXISTS `wh_call_task_customer`;
CREATE TABLE `wh_call_task_customer` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `task_id` bigint NOT NULL COMMENT '外呼任务id',
  `source_type` varchar(20) NOT NULL COMMENT '来源：CUSTOMER/CLUE/MANUAL',
  `source_id` bigint DEFAULT NULL COMMENT '客户id或线索id',
  `customer_name` varchar(100) NOT NULL COMMENT '客户名称',
  `contact_name` varchar(50) DEFAULT NULL COMMENT '联系人',
  `phone` varchar(32) NOT NULL COMMENT '联系电话',
  `dial_status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '拨打状态：PENDING待拨/DIALING回拨中/CONNECTED接通/UNREACHED未接通',
  `call_record_id` bigint DEFAULT NULL COMMENT '关联通话记录id',
  `fail_reason` varchar(100) DEFAULT NULL COMMENT '未接通原因',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_task` (`task_id`,`dial_status`),
  KEY `idx_source` (`source_id`),
  KEY `idx_wh_task_customer_tenant_task` (`tenant_id`,`task_id`,`dial_status`),
  KEY `idx_wh_task_customer_tenant_record` (`tenant_id`,`call_record_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2123800000000000104 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务名单明细';

DROP TABLE IF EXISTS `wh_config`;
CREATE TABLE `wh_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `config_key` varchar(64) NOT NULL COMMENT '配置键',
  `config_value` text NOT NULL COMMENT '配置值',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  `updated_time` datetime DEFAULT NULL COMMENT '更新时间',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_key` (`config_key`,`tenant_id`),
  KEY `idx_wh_config_tenant_key` (`tenant_id`,`config_key`)
) ENGINE=InnoDB AUTO_INCREMENT=2125000000000000003 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼系统配置';

DROP TABLE IF EXISTS `wh_config_audit`;
CREATE TABLE `wh_config_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `config_key` varchar(64) NOT NULL COMMENT '配置键',
  `before_summary` varchar(500) DEFAULT NULL COMMENT '修改前摘要',
  `after_summary` varchar(500) DEFAULT NULL COMMENT '修改后摘要',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人id',
  `operator_name` varchar(50) DEFAULT NULL COMMENT '操作人姓名',
  `operate_time` datetime DEFAULT NULL COMMENT '操作时间',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='配置审计';

DROP TABLE IF EXISTS `wh_customer_problem`;
CREATE TABLE `wh_customer_problem` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `call_record_id` bigint NOT NULL COMMENT '通话记录id',
  `customer_id` bigint DEFAULT NULL COMMENT '客户id',
  `content` varchar(500) NOT NULL COMMENT '问题标准表述',
  `category` varchar(50) DEFAULT NULL COMMENT '问题类别',
  `intent_level` varchar(20) DEFAULT NULL COMMENT '意向等级',
  `priority` varchar(10) NOT NULL DEFAULT 'P2' COMMENT '优先级：P0/P1/P2',
  `first_ask_time` datetime DEFAULT NULL COMMENT '首次提出时间',
  `confirm_status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '确认状态：PENDING待确认/CONFIRMED已确认/REJECTED已拒绝',
  `confirm_user` bigint DEFAULT NULL,
  `confirm_time` datetime DEFAULT NULL,
  `modified` tinyint NOT NULL DEFAULT '0' COMMENT '是否被修改过',
  `cluster_id` bigint DEFAULT NULL COMMENT '聚类id',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_cluster` (`cluster_id`),
  KEY `idx_confirm` (`confirm_status`)
) ENGINE=InnoDB AUTO_INCREMENT=2124000000000000009 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='客户问题';

DROP TABLE IF EXISTS `wh_daily_summary`;
CREATE TABLE `wh_daily_summary` (
  `id` bigint NOT NULL COMMENT '主键',
  `summary_date` date NOT NULL COMMENT '小结日期',
  `caller_user_id` bigint DEFAULT NULL COMMENT '主叫人id',
  `caller_user_name` varchar(50) DEFAULT NULL COMMENT '主叫人姓名',
  `call_count` int DEFAULT '0' COMMENT '当日通话总数',
  `connected_count` int DEFAULT '0' COMMENT '当日接通数',
  `duration_total` int DEFAULT '0' COMMENT '当日总时长（秒）',
  `fee_total` decimal(10,4) DEFAULT '0.0000' COMMENT '当日话费合计',
  `summary_text` text COMMENT '日小结全文（通话对象/事由/关键信息/待办事项）',
  `status` varchar(20) DEFAULT 'DRAFT' COMMENT '状态：DRAFT草稿/CONFIRMED已确认/WRITTEN已写入跟进',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wh_daily_date_user` (`summary_date`,`caller_user_id`),
  KEY `idx_wh_daily_date` (`summary_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼日小结';

DROP TABLE IF EXISTS `wh_followup_log`;
CREATE TABLE `wh_followup_log` (
  `id` bigint NOT NULL COMMENT '主键',
  `call_record_id` bigint DEFAULT NULL COMMENT '来源通话id',
  `summary_code` varchar(32) DEFAULT NULL COMMENT '小结编码',
  `target_type` varchar(20) DEFAULT NULL COMMENT '档案归属',
  `target_id` bigint DEFAULT NULL COMMENT '档案id',
  `followup_content` text COMMENT '写入跟进记录的内容',
  `followup_type` varchar(20) DEFAULT 'PHONE' COMMENT '跟进方式，固定为电话',
  `status` varchar(20) DEFAULT 'SUCCESS' COMMENT '写入状态：SUCCESS成功/FAILED失败',
  `fail_reason` varchar(500) DEFAULT NULL COMMENT '失败原因',
  `operator_id` bigint DEFAULT NULL,
  `operator_name` varchar(50) DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_wh_followup_call` (`call_record_id`),
  KEY `idx_wh_followup_target` (`target_type`,`target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼电话跟进记录写入日志';

DROP TABLE IF EXISTS `wh_knowledge_doc`;
CREATE TABLE `wh_knowledge_doc` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `title` varchar(200) NOT NULL COMMENT '文档标题',
  `content` mediumtext NOT NULL COMMENT '文档内容',
  `category` varchar(50) DEFAULT NULL COMMENT '分类',
  `tags` varchar(200) DEFAULT NULL COMMENT '标签',
  `version` int NOT NULL DEFAULT '1' COMMENT '版本号',
  `source` varchar(20) NOT NULL DEFAULT 'MANUAL' COMMENT '来源：MANUAL手动/REQUIREMENT需求回填',
  `requirement_id` bigint DEFAULT NULL COMMENT '回填来源需求id',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_title` (`title`),
  KEY `idx_req` (`requirement_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2122938963032875011 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='知识文档';

DROP TABLE IF EXISTS `wh_operation_audit`;
CREATE TABLE `wh_operation_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `biz_type` varchar(50) NOT NULL COMMENT '业务类型：RECORDING_DELETE/REPLY_DEGRADE/TASK_TRANSFER等',
  `biz_id` bigint DEFAULT NULL COMMENT '业务id',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人id',
  `operator_name` varchar(50) DEFAULT NULL COMMENT '操作人姓名',
  `action_detail` varchar(500) DEFAULT NULL COMMENT '操作详情',
  `operate_time` datetime DEFAULT NULL COMMENT '操作时间',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2123645811985833987 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作审计';

DROP TABLE IF EXISTS `wh_phone_auth`;
CREATE TABLE `wh_phone_auth` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `user_id` bigint NOT NULL COMMENT '员工用户id',
  `user_name` varchar(50) NOT NULL COMMENT '员工姓名',
  `dept_id` bigint DEFAULT NULL COMMENT '部门id',
  `dept_name` varchar(100) DEFAULT NULL COMMENT '部门名称',
  `display_phone` varchar(20) NOT NULL COMMENT '外显手机号',
  `auth_status` tinyint NOT NULL DEFAULT '1' COMMENT '授权状态：1启用 0停用',
  `auth_time` datetime NOT NULL COMMENT '授权时间',
  `month_call_count` int NOT NULL DEFAULT '0' COMMENT '本月通话次数',
  `month_fee` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '本月话费合计（元）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` bigint DEFAULT NULL COMMENT '创建人',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `org_id` bigint NOT NULL DEFAULT '0' COMMENT '组织ID，0=租户级',
  `org_name` varchar(128) DEFAULT '' COMMENT '组织名称',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`,`delete_flag`,`tenant_id`),
  KEY `idx_dept_id` (`dept_id`),
  KEY `idx_auth_status` (`auth_status`),
  KEY `idx_tenant_org` (`tenant_id`,`org_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2122928034262097923 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼电话授权表';

DROP TABLE IF EXISTS `wh_platform_admin`;
CREATE TABLE `wh_platform_admin` (
  `id` bigint NOT NULL COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '平台运营人员用户id',
  `user_name` varchar(50) DEFAULT NULL COMMENT '姓名',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '所属租户id',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_by` bigint DEFAULT NULL COMMENT '创建人',
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_user` (`user_id`,`delete_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台管理端白名单';

DROP TABLE IF EXISTS `wh_platform_account`;
CREATE TABLE `wh_platform_account` (
  `id` bigint NOT NULL COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '所属平台运营租户',
  `provider` varchar(32) NOT NULL COMMENT '线路商：TENCENT_TCCC / ALI_CCC / GENERIC_HTTP',
  `account_name` varchar(64) NOT NULL COMMENT '账号名称',
  `access_key` varchar(128) DEFAULT NULL COMMENT 'AccessKey / SecretId',
  `access_secret` varchar(512) DEFAULT NULL COMMENT 'AccessSecret / SecretKey',
  `region` varchar(64) DEFAULT NULL COMMENT '地域',
  `endpoint` varchar(128) DEFAULT NULL COMMENT '接口域名',
  `seat_limit` int DEFAULT '0' COMMENT '总坐席上限，0=不限',
  `status` tinyint DEFAULT '1' COMMENT '1启用 0停用',
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_account` (`tenant_id`,`provider`,`account_name`,`delete_flag`),
  KEY `idx_account_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-云账号';

DROP TABLE IF EXISTS `wh_platform_app`;
CREATE TABLE `wh_platform_app` (
  `id` bigint NOT NULL COMMENT '主键',
  `account_id` bigint NOT NULL COMMENT '所属云账号',
  `provider` varchar(32) NOT NULL COMMENT '线路商',
  `app_id` varchar(64) NOT NULL COMMENT '应用标识：腾讯云SdkAppId / 阿里云实例ID / 网关标识',
  `app_name` varchar(64) NOT NULL COMMENT '应用名称',
  `tenant_id` bigint NOT NULL COMMENT '分配给哪个租户',
  `org_id` bigint DEFAULT '0' COMMENT '组织ID，0=租户级',
  `org_name` varchar(128) DEFAULT NULL,
  `seat_quota` int DEFAULT '0' COMMENT '坐席数量上限，0=不限',
  `seat_used` int DEFAULT '0' COMMENT '已用坐席数',
  `caller` varchar(32) DEFAULT NULL COMMENT '默认外显号码',
  `staff_id` varchar(128) DEFAULT NULL COMMENT '默认座席账号',
  `staff_mobile` varchar(32) DEFAULT NULL COMMENT '座席手机号',
  `force_use_mobile` tinyint DEFAULT '1' COMMENT '手机外呼 1开 0关',
  `api_action` varchar(64) DEFAULT NULL COMMENT '接口动作',
  `api_version` varchar(32) DEFAULT NULL COMMENT '接口版本',
  `extra_json` text COMMENT '扩展配置JSON',
  `status` tinyint DEFAULT '1' COMMENT '1启用 0停用',
  `remark` varchar(255) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_app` (`account_id`,`app_id`,`delete_flag`),
  KEY `idx_app_tenant_org` (`tenant_id`,`org_id`),
  KEY `idx_app_account` (`account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='外呼平台-应用与坐席配额';

DROP TABLE IF EXISTS `wh_problem_cluster`;
CREATE TABLE `wh_problem_cluster` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `cluster_no` varchar(32) NOT NULL COMMENT '聚类编号',
  `semantic_key` varchar(64) NOT NULL COMMENT '语义归一键',
  `title` varchar(200) NOT NULL COMMENT '聚类标题',
  `problem_count` int NOT NULL DEFAULT '0' COMMENT '问题数',
  `customer_count` int NOT NULL DEFAULT '0' COMMENT '客户数',
  `priority` varchar(10) NOT NULL DEFAULT 'P2' COMMENT '优先级：P0/P1/P2',
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/MERGED/SPLIT',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_semantic` (`semantic_key`,`delete_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问题聚类';

DROP TABLE IF EXISTS `wh_record_retention`;
CREATE TABLE `wh_record_retention` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `call_record_id` bigint NOT NULL COMMENT '通话记录id',
  `reason` varchar(200) NOT NULL COMMENT '保留原因',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人id',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_by` bigint DEFAULT NULL,
  `create_name` varchar(64) DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_call_record` (`call_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='录音保留标记';

DROP TABLE IF EXISTS `wh_reply_task`;
CREATE TABLE `wh_reply_task` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `call_record_id` bigint DEFAULT NULL COMMENT '通话记录id',
  `problem_id` bigint DEFAULT NULL COMMENT '问题id',
  `customer_id` bigint DEFAULT NULL COMMENT '客户id',
  `external_userid` varchar(64) DEFAULT NULL COMMENT '企微外部联系人id',
  `answer_text` text NOT NULL COMMENT '回复内容',
  `channel` varchar(20) NOT NULL DEFAULT 'SEAT_CONFIRM' COMMENT '通道：SEAT_CONFIRM坐席确认/ROBOT机器人',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING待发送/SENT已发送/FAILED失败/DEGRADED已降级/COPIED已复制',
  `degrade_reason` varchar(200) DEFAULT NULL COMMENT '降级原因',
  `msg_id` varchar(64) DEFAULT NULL COMMENT '企微消息id',
  `retry_count` int NOT NULL DEFAULT '0',
  `last_error` varchar(500) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_customer` (`customer_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='回复任务';

DROP TABLE IF EXISTS `wh_requirement`;
CREATE TABLE `wh_requirement` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `req_no` varchar(32) NOT NULL COMMENT '需求编号',
  `title` varchar(200) NOT NULL COMMENT '需求标题',
  `source_type` varchar(20) NOT NULL DEFAULT 'CLUSTER' COMMENT '来源：CLUSTER聚类/MANUAL手动',
  `cluster_id` bigint DEFAULT NULL COMMENT '聚类id',
  `problem_count` int DEFAULT NULL COMMENT '关联问题数',
  `customer_count` int DEFAULT NULL COMMENT '关联客户数',
  `priority` varchar(10) DEFAULT NULL COMMENT '优先级：P0/P1/P2',
  `assignee_user_id` bigint DEFAULT NULL COMMENT '指派研发id',
  `assignee_user_name` varchar(50) DEFAULT NULL COMMENT '指派研发姓名',
  `assignee_org_id` bigint DEFAULT NULL COMMENT '研发组织id',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING待评估/SCHEDULED已排期/IN_PROGRESS研发中/DONE已完成/CLOSED已关闭',
  `close_reason` varchar(200) DEFAULT NULL COMMENT '关闭原因',
  `knowledge_doc_id` bigint DEFAULT NULL COMMENT '回填知识文档id',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_req_no` (`req_no`),
  KEY `idx_status` (`status`),
  KEY `idx_assignee` (`assignee_user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2123900000000000005 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='研发需求条目';

DROP TABLE IF EXISTS `wh_transcript`;
CREATE TABLE `wh_transcript` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `call_record_id` bigint NOT NULL COMMENT '通话记录id',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING待处理/RUNNING转写中/DONE完成/FAILED失败',
  `full_text` mediumtext COMMENT '转写全文',
  `speaker_label` json DEFAULT NULL COMMENT '分角色句子[{start,end,role,text}]',
  `asr_provider` varchar(50) DEFAULT NULL COMMENT 'ASR提供商',
  `task_ref` varchar(64) DEFAULT NULL COMMENT '外部任务id',
  `retry_count` int NOT NULL DEFAULT '0' COMMENT '重试次数',
  `last_error` varchar(500) DEFAULT NULL COMMENT '最后错误信息',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `delete_flag` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标志 0未删除 1已删除',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户ID',
  `create_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_call` (`call_record_id`),
  UNIQUE KEY `uk_wh_transcript_tenant_call` (`tenant_id`,`call_record_id`,`delete_flag`)
) ENGINE=InnoDB AUTO_INCREMENT=2121986148827475971 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='转写稿';

SET FOREIGN_KEY_CHECKS = 1;