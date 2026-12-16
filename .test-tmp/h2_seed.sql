-- 临时测试数据（H2 MySQL 模式），仅用于回调链路验证
INSERT INTO wh_config (config_key, config_value, tenant_id, updated_time, delete_flag) VALUES
 ('callback.sign.secret', 'test-secret-123', 0, now(), 0),
 ('callback.sign.required', 'true', 0, now(), 0),
 ('recording.retention.months', '6', 0, now(), 0),
 ('call.fee.per.minute', '0.15', 0, now(), 0),
 ('ai.apiKey', 'AI-SECRET-ABCD1234', 0, now(), 0),
 ('platform.accessKeySecret', 'ALI-SECRET-5678', 0, now(), 0),
 ('platform.tencent.secretKey', 'TX-SECRET-9999', 0, now(), 0),
 ('platform.generic.token', 'GENERIC-TOKEN-0001', 0, now(), 0),
 ('platform.accessKeyId', 'ALI-KEYID-0001', 0, now(), 0),
 ('callback.sign.secret', 'poison-secret-tenant99', 99, now(), 0);

INSERT INTO wh_call_record (id, call_no, call_time, caller_user_id, caller_user_name, caller_phone,
  caller_org_id, callee_name, callee_phone, target_type, duration_sec, fee, status,
  recording_url, recording_expire, tenant_id, delete_flag, platform_call_id, platform_type)
VALUES
 (1001, 'WH20261215120000123ABCDEF', now(), 501, '张三', '13800000001', 9, '李四', '13900000002',
  'OTHER', 0, 0.0000, 'DIALING', 'http://rec/old.mp3', DATEADD('MONTH', 6, now()), 88, 0, 'P-1001', 'MOCK'),
 (1003, 'WH20261215120000456UVWXYZ', now(), 502, '王五', '13800000003', 9, '赵六', '13900000004',
  'OTHER', 0, 0.0000, 'DIALING', NULL, NULL, 88, 0, 'P-1003', 'MOCK'),
 (1005, 'WH20261215120000789TENANT77', now(), 601, '孙七', '13800000005', 3, '周八', '13900000006',
  'OTHER', 0, 0.0000, 'DIALING', NULL, NULL, 77, 0, 'P-1005', 'MOCK');

INSERT INTO wh_phone_auth (id, user_id, user_name, display_phone, auth_status, auth_time,
  month_call_count, month_fee, tenant_id, org_id, delete_flag)
VALUES (501, 501, '张三', '13800000001', 1, now(), 0, 0.00, 88, 9, 0),
       (502, 502, '王五', '13800000003', 1, now(), 0, 0.00, 88, 9, 0),
       (601, 601, '孙七', '13800000005', 1, now(), 0, 0.00, 77, 3, 0);
