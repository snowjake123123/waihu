# -*- coding: utf-8 -*-
import pymysql
conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        database="jh-erp-tmp3", charset="utf8mb4", cursorclass=pymysql.cursors.DictCursor)
cur = conn.cursor()
UID = 2111994211322032130
TID = 2111983603636174848
sub = "(SELECT menu_id FROM sys_menu WHERE request_path LIKE '%%/wh/%%' OR menu_name IN ('电话授权','通话记录','外呼任务','坐席工作台','AI分析与问题库','企微回复','研发需求池','管理看板','系统配置','外呼日小结','CLI分析通道'))"
for t, where in [
    ("sys_user_menu", "user_id=%s" % UID),
    ("sys_tenant_menu", "tenant_id=%s" % TID),
    ("sys_role_menu", "menu_id IN " + sub),
]:
    cur.execute("SELECT COUNT(*) c FROM %s WHERE %s" % (t, where))
    print(t, "命中：", cur.fetchone()['c'])
cur.execute("SELECT role_id, COUNT(*) c FROM sys_role_menu WHERE menu_id IN " + sub + " GROUP BY role_id")
for r in cur.fetchall():
    print("  role_id=%s 关联数=%s" % (r['role_id'], r['c']))
conn.close()
