import pymysql, time
conn = pymysql.connect(host='10.0.0.100', port=3306, user='wh_platform', password='Wh@2025#platform', database='jh-wh', charset='utf8mb4', autocommit=True)
cur = conn.cursor()
rid = int(time.time() * 1000)
call_no = 'WHTEST' + str(rid)
cur.execute("""INSERT INTO wh_call_record
 (id, call_no, call_time, caller_user_id, caller_user_name, caller_phone, caller_org_id, callee_phone, target_type,
  duration_sec, fee, status, remark, create_time, delete_flag, tenant_id)
 VALUES (%s,%s,NOW(),%s,%s,%s,%s,%s,%s,%s,0,'COMPLETED','欠费容错自测记录',NOW(),0,%s)""",
 (rid, call_no, 2111994211322032130, '聂宇', '13500000000', 2111983604097548288, '13800000001', 'OTHER', 180, 2111983603636174848))
print(rid)
print(call_no)
conn.close()
