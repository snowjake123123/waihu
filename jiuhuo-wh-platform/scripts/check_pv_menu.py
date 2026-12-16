# -*- coding: utf-8 -*-
import pymysql
conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        database="jh-erp-tmp3", charset="utf8mb4", cursorclass=pymysql.cursors.DictCursor)
cur = conn.cursor()
cur.execute("SELECT pv_id, menu_id FROM sys_pv_menu WHERE menu_id IN (2093000000000000001, 2109562682453073920, 2097935296187973632, 2092795171945959000)")
print("pv 映射：")
for r in cur.fetchall():
    print("  pv_id=%s menu_id=%s" % (r['pv_id'], r['menu_id']))
cur.execute("SELECT DISTINCT pv_id FROM sys_pv_menu")
print("所有 pv_id：", [r['pv_id'] for r in cur.fetchall()])
cur.execute("SELECT COUNT(*) c FROM sys_pv_menu WHERE menu_id=2093000000000000001")
print("外呼平台 pv 映射数：", cur.fetchone()['c'])
conn.close()
