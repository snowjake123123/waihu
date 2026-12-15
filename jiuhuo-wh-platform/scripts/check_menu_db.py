# -*- coding: utf-8 -*-
import pymysql
conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        database="jh-erp-tmp3", charset="utf8mb4", cursorclass=pymysql.cursors.DictCursor)
cur = conn.cursor()
cur.execute("""SELECT menu_id, menu_name, parent_id, request_path, permission, delete_flag, menu_type, is_hidden
               FROM sys_menu
               WHERE request_path LIKE '%%wh%%' OR menu_name LIKE '%%外呼%%'
               ORDER BY parent_id, order_num, menu_id""")
rows = cur.fetchall()
print("外呼相关行数：", len(rows))
for r in rows:
    print("  menu_id=%s name=%s parent=%s path=%s perm=%s del=%s type=%s hidden=%s" % (
        r['menu_id'], r['menu_name'], r['parent_id'], r['request_path'], r['permission'],
        r['delete_flag'], r['menu_type'], r['is_hidden']))
cur.execute("""SELECT COUNT(*) c FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE request_path LIKE '%%wh%%' OR menu_name LIKE '%%外呼%%')""")
print("关联 sys_role_menu：", cur.fetchone()['c'])
conn.close()
