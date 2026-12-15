# -*- coding: utf-8 -*-
import pymysql

HOST, PORT = "10.0.0.100", 3306
root = pymysql.connect(host=HOST, port=PORT, user="root", password="QL@2025#biz_uat", connect_timeout=10, charset="utf8mb4")
cur = root.cursor()
cur.execute("SHOW GRANTS FOR 'root'@'%'")
print("[root 授权]")
for r in cur.fetchall():
    print("   ", r[0])

cur.execute("SELECT user, host, plugin FROM mysql.user")
print("[用户列表]")
for r in cur.fetchall():
    print("   ", r)

cur.execute("SHOW DATABASES LIKE 'jh-wh'")
print("[jh-wh]", cur.fetchall())
root.close()

# 验证 wh_platform 能否登录并访问 jh-wh
try:
    c2 = pymysql.connect(host=HOST, port=PORT, user="wh_platform", password="Wh@2025#platform", database="jh-wh", connect_timeout=10, charset="utf8mb4")
    cur2 = c2.cursor()
    cur2.execute("SELECT CURRENT_USER(), DATABASE()")
    print("[wh_platform 登录] 成功:", cur2.fetchone())
    cur2.execute("CREATE TABLE IF NOT EXISTS _probe (id INT PRIMARY KEY)")
    cur2.execute("DROP TABLE _probe")
    print("[wh_platform 建表权限] 可用")
    c2.close()
except Exception as e:
    print("[wh_platform 登录] 失败:", str(e)[:180])
