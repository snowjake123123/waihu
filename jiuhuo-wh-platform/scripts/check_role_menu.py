# -*- coding: utf-8 -*-
import pymysql
conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        database="jh-erp-tmp3", charset="utf8mb4", cursorclass=pymysql.cursors.DictCursor)
cur = conn.cursor()
MENU = 2093000000000000001
UID = 2111994211322032130
cur.execute("SELECT COUNT(*) c FROM sys_role_menu WHERE menu_id=%s" % MENU)
print("父菜单 role_menu 行数：", cur.fetchone()['c'])
cur.execute("SHOW TABLES LIKE '%%user_role%%'")
print("用户角色表：", [r for r in cur.fetchall()])
cur.execute("DESC sys_user_role")
print("sys_user_role 列：", [r['Field'] for r in cur.fetchall()])
cur.execute("SELECT * FROM sys_user_role WHERE user_id=%s" % UID)
print("用户角色：", cur.fetchall())
conn.close()
