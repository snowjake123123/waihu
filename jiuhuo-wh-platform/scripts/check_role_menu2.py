# -*- coding: utf-8 -*-
import pymysql
conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        database="jh-erp-tmp3", charset="utf8mb4", cursorclass=pymysql.cursors.DictCursor)
cur = conn.cursor()
RID = 2111983609113935872
MENU = 2093000000000000001
cur.execute("SELECT * FROM sys_role_menu WHERE role_id=%s" % RID)
rows = cur.fetchall()
print("角色 %s 的菜单授权总数：%s" % (RID, len(rows)))
for r in rows:
    if r['menu_id'] in (MENU, 2093000000000000010, 2093000000000000013, 2093000000000000018):
        print("  命中 wh：", r)
cur.execute("SELECT COUNT(*) c FROM sys_role_menu WHERE role_id=%s AND menu_id=%s" % (RID, MENU))
print("角色下『外呼平台』授权数：", cur.fetchone()['c'])
conn.close()
