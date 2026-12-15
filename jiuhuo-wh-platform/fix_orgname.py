import pymysql
conn = pymysql.connect(host='10.0.0.100', port=3306, user='wh_platform', password='Wh@2025#platform', database='jh-wh', charset='utf8mb4', autocommit=True)
cur = conn.cursor()
sql = """UPDATE wh_phone_auth a
JOIN (SELECT org_id, MAX(org_name) n FROM wh_phone_auth WHERE org_name<>'' AND org_id>0 AND delete_flag=0 GROUP BY org_id) t
  ON a.org_id=t.org_id
SET a.org_name=t.n
WHERE a.delete_flag=0 AND (a.org_name IS NULL OR a.org_name='') AND a.org_id>0"""
cur.execute(sql); print('orgname backfill', cur.rowcount)
cur.execute("SELECT user_name, org_id, org_name, app_name FROM wh_phone_auth WHERE delete_flag=0 ORDER BY id")
for r in cur.fetchall():
    print(r)
conn.close()
