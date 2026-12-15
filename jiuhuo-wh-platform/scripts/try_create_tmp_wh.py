# -*- coding: utf-8 -*-
import pymysql

c = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                    connect_timeout=8, charset="utf8mb4")
cur = c.cursor()
cur.execute("SHOW DATABASES")
vis = sorted(r[0] for r in cur.fetchall())
print("[可见库]", vis)

for name in ("jh-erp-tmp-wh", "jiuhuo_wh", "jh-erp-tmp5"):
    try:
        cur.execute("CREATE DATABASE IF NOT EXISTS `%s` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci" % name)
        print("[建库] %s -> 成功" % name)
    except Exception as e:
        print("[建库] %s -> %s" % (name, str(e)[:120]))

cur.execute("SHOW DATABASES")
print("[建后可见库]", sorted(r[0] for r in cur.fetchall()))
c.close()
