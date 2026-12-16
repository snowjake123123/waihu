# -*- coding: utf-8 -*-
import pymysql
conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        database="jh-erp-tmp3", charset="utf8mb4", cursorclass=pymysql.cursors.DictCursor)
cur = conn.cursor()
cur.execute("""SELECT menu_id, menu_name, parent_id, request_path, permission FROM sys_menu
               WHERE menu_name IN ('资产档案','考勤管理','通知公告','外呼平台') AND delete_flag=0""")
for r in cur.fetchall():
    print("%s | %s | parent=%s | path=%s | perm=%s" % (r['menu_id'], r['menu_name'], r['parent_id'], r['request_path'], r['permission']))
conn.close()
