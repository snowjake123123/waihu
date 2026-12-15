# -*- coding: utf-8 -*-
import pymysql

HOST, PORT = "10.0.0.100", 3306
USER, PWD = "root", "QL@2025#biz_uat"

try:
    c = pymysql.connect(host=HOST, port=PORT, user=USER, password=PWD, connect_timeout=10, charset="utf8mb4")
except Exception as e:
    print("[连接] 失败:", str(e)[:200]); raise SystemExit(0)

cur = c.cursor()
cur.execute("SELECT CURRENT_USER(), VERSION(), @@port, @@hostname")
print("[连接] 成功:", cur.fetchone())
cur.execute("SHOW DATABASES")
print("[现有库]", sorted(r[0] for r in cur.fetchall()))

# 建库
for name in ("jh-wh",):
    try:
        cur.execute("CREATE DATABASE IF NOT EXISTS `%s` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci" % name)
        print("[建库] %s -> 成功" % name)
    except Exception as e:
        print("[建库] %s -> 失败: %s" % (name, str(e)[:160]))

# 建应用账号并授权
try:
    cur.execute("CREATE USER IF NOT EXISTS 'wh_platform'@'%%' IDENTIFIED BY 'Wh@2025#platform'")
    print("[账号] wh_platform 已就绪")
except Exception as e:
    print("[账号] 失败:", str(e)[:160])
try:
    cur.execute("GRANT ALL PRIVILEGES ON `jh-wh`.* TO 'wh_platform'@'%%'")
    cur.execute("GRANT ALL PRIVILEGES ON `jh-wh`.* TO 'erp-test'@'%%'")
    cur.execute("FLUSH PRIVILEGES")
    print("[授权] 完成")
except Exception as e:
    print("[授权] 失败:", str(e)[:160])

cur.execute("SHOW DATABASES LIKE 'jh-wh'")
print("[确认库存在]", cur.fetchall())
c.close()
