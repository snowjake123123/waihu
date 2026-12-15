import pymysql
conn = pymysql.connect(host='10.0.0.100', port=3306, user='wh_platform', password='Wh@2025#platform', database='jh-wh', charset='utf8mb4')
cur = conn.cursor()
cur.execute("SELECT COLUMN_NAME, DATA_TYPE, IS_NULLABLE, COLUMN_DEFAULT FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='jh-wh' AND TABLE_NAME='wh_call_record' ORDER BY ORDINAL_POSITION")
for row in cur.fetchall():
    print(row)
print('---')
cur.execute("SELECT id, call_no, duration_sec, tenant_id, caller_user_id, fee, status FROM wh_call_record WHERE delete_flag=0 ORDER BY id DESC LIMIT 5")
for row in cur.fetchall():
    print(row)
conn.close()
