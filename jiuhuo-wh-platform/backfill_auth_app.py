import pymysql
conn = pymysql.connect(host='10.0.0.100', port=3306, user='wh_platform', password='Wh@2025#platform', database='jh-wh', charset='utf8mb4', autocommit=True)
cur = conn.cursor()

sql1 = """UPDATE wh_phone_auth a
JOIN (SELECT tenant_id, MIN(id) aid, COUNT(*) c FROM wh_platform_app WHERE delete_flag=0 GROUP BY tenant_id HAVING c=1) t
  ON a.tenant_id=t.tenant_id
SET a.app_id=t.aid
WHERE a.delete_flag=0 AND (a.app_id IS NULL OR a.app_id=0)"""
cur.execute(sql1); print('single-app backfill', cur.rowcount)

sql2 = """UPDATE wh_phone_auth a
JOIN wh_platform_app p ON p.tenant_id=a.tenant_id AND p.org_id=a.org_id AND p.delete_flag=0 AND p.org_id>0
SET a.app_id=p.id
WHERE a.delete_flag=0 AND (a.app_id IS NULL OR a.app_id=0)"""
cur.execute(sql2); print('org-match backfill', cur.rowcount)

sql3 = """UPDATE wh_phone_auth a
JOIN (SELECT tenant_id, MIN(id) aid FROM wh_platform_app WHERE delete_flag=0 GROUP BY tenant_id) t
  ON a.tenant_id=t.tenant_id
SET a.app_id=t.aid
WHERE a.delete_flag=0 AND (a.app_id IS NULL OR a.app_id=0)"""
cur.execute(sql3); print('fallback backfill', cur.rowcount)

sql4 = """UPDATE wh_phone_auth a JOIN wh_platform_app p ON a.app_id=p.id
SET a.app_name=p.app_name
WHERE a.delete_flag=0 AND (a.app_name IS NULL OR a.app_name='')"""
cur.execute(sql4); print('sync app_name', cur.rowcount)

cur.execute("SELECT user_name, tenant_id, org_id, app_id, app_name, auth_status FROM wh_phone_auth WHERE delete_flag=0 ORDER BY id")
for r in cur.fetchall():
    print(r)
conn.close()
