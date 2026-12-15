-- 外呼任务增加名单处理策略：开关在「新建/编辑任务」时确定，导入名单按任务策略执行
-- 编号：10
ALTER TABLE wh_call_task
    ADD COLUMN remove_restricted TINYINT(1) NOT NULL DEFAULT 1 COMMENT '导入名单时自动剔除命中受限电话的号码：1 是 / 0 否' AFTER remark,
    ADD COLUMN dedupe_by_phone TINYINT(1) NOT NULL DEFAULT 1 COMMENT '导入名单时按号码去重、保留最新联系人：1 是 / 0 否' AFTER remove_restricted;
