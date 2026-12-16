# -*- coding: utf-8 -*-
import pymysql
conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        database="jh-erp-tmp3", charset="utf8mb4", cursorclass=pymysql.cursors.DictCursor)
cur = conn.cursor()
cur.execute("SELECT menu_id, menu_name, parent_id, request_path, permission, delete_flag, menu_type, is_hidden, order_num FROM sys_menu WHERE menu_id=2092794962201399296")
print("父节点：", cur.fetchone())
cur.execute("SELECT menu_id, menu_name, parent_id, request_path, permission, delete_flag, menu_type, is_hidden, order_num FROM sys_menu WHERE parent_id=2092794962201399296 AND delete_flag=0 ORDER BY order_num")
print("父节点下未删子菜单：")
for r in cur.fetchall():
    print("  %s | %s | %s | del=%s hidden=%s" % (r['menu_id'], r['menu_name'], r['request_path'], r['delete_flag'], r['is_hidden']))
conn.close()
