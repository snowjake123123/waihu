import pymysql
conn = pymysql.connect(host='10.0.0.100', port=3306, user='wh_platform', password='Wh@2025#platform', database='jh-wh', charset='utf8mb4', autocommit=True)
cur = conn.cursor()
cur.execute("UPDATE wh_phone_auth SET app_id=NULL, app_name='' WHERE user_name='一诺销售' AND delete_flag=0")
print('reset auth', cur.rowcount)
cur.execute("UPDATE wh_platform_app SET seat_quota=10 WHERE id=2130508965760028673")
print('reset quota', cur.rowcount)
cur.execute("SELECT user_name, app_id, app_name FROM wh_phone_auth WHERE delete_flag=0")
for r in cur.fetchall():
    print(r)
conn.close()
