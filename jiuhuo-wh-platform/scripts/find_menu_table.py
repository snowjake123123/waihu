# -*- coding: utf-8 -*-
import pymysql
conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        database="jh-erp-tmp3", charset="utf8mb4")
cur = conn.cursor()
cur.execute("SHOW TABLES")
tabs = [r[0] for r in cur.fetchall()]
print("含 menu 的表：", [t for t in tabs if 'menu' in t.lower()])
print("总数：", len(tabs))
conn.close()
