# -*- coding: utf-8 -*-
import pymysql
conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        database="jh-erp-tmp3", charset="utf8mb4", autocommit=True)
cur = conn.cursor()
MENU = 2093000000000000001
cur.execute("UPDATE sys_menu SET request_path='/admin/wh/platform', update_time=NOW() WHERE menu_id=%s" % MENU)
print("更新行数：", cur.rowcount)
cur.execute("SELECT menu_id, menu_name, request_path, permission, delete_flag FROM sys_menu WHERE menu_id=%s" % MENU)
print("更新后：", cur.fetchone())
conn.close()
