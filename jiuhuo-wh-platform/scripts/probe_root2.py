# -*- coding: utf-8 -*-
import pymysql

CANDS = [("root", "QLwangkai@2025"), ("root", "QLwangkai@2025 ")]
for user, pwd in CANDS:
    try:
        c = pymysql.connect(host="<erp-db-host>", port=6033, user=user, password=pwd,
                            connect_timeout=8, charset="utf8mb4")
        cur = c.cursor()
        cur.execute("SELECT CURRENT_USER(), VERSION(), @@port")
        print("OK", user, "->", cur.fetchall())
        cur.execute("SHOW DATABASES")
        dbs = sorted({r[0] for r in cur.fetchall() if r[0].startswith(("jiuhuo", "jh-erp"))})
        print("相关库：", dbs)
        c.close()
        break
    except Exception as e:
        print("FAIL", user, "->", str(e)[:160])
