import pymysql
conn = pymysql.connect(host='10.0.0.100', port=3306, user='wh_platform', password='Wh@2025#platform', database='jh-wh', charset='utf8mb4', autocommit=True)
cur = conn.cursor()
cur.execute("UPDATE wh_platform_app SET seat_quota=1 WHERE id=2130508965760028673")
print('updated', cur.rowcount)
cur.execute("SELECT id, app_name, seat_quota FROM wh_platform_app WHERE id=2130508965760028673")
print(cur.fetchone())
conn.close()
