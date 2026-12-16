# -*- coding: utf-8 -*-
import pymysql
conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        database="jh-erp-tmp3", charset="utf8mb4", cursorclass=pymysql.cursors.DictCursor)
cur = conn.cursor()
for t in ("sys_menu", "m_menu"):
    cur.execute("DESC " + t)
    cols = cur.fetchall()
    print("=== %s (%d cols) ===" % (t, len(cols)))
    print("  " + ", ".join(r['Field'] for r in cols))
for t in ("sys_menu", "m_menu"):
    cur.execute("SELECT COUNT(*) c FROM " + t)
    print(t, "rows=", cur.fetchone()['c'])
conn.close()
