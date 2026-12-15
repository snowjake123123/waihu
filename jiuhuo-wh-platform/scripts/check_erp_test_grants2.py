# -*- coding: utf-8 -*-
import pymysql

c = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                    connect_timeout=8, charset="utf8mb4")
cur = c.cursor()
cur.execute("SELECT CURRENT_USER(), VERSION()")
print("[身份]", cur.fetchone())

cur.execute("SHOW GRANTS")
print("[授权]")
for r in cur.fetchall():
    print("   ", r[0])

cur.execute("SHOW DATABASES")
print("[可见库]", sorted(r[0] for r in cur.fetchall()))

# 尝试建库
try:
    cur.execute("CREATE DATABASE IF NOT EXISTS `jiuhuo_wh` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci")
    print("[建库] 成功")
except Exception as e:
    print("[建库] 失败:", str(e)[:200])
c.close()
