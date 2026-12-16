# -*- coding: utf-8 -*-
import pymysql
WH = dict(host='<db-host>', port=3306, user='wh_platform', password='<db-password>', db='jh-wh', charset='utf8mb4')
ERP = dict(host='<erp-db-host>', port=6033, user='erp-test', password='<erp-db-password>', db='jh-erp-tmp3', charset='utf8mb4')

erp = pymysql.connect(**ERP)
ecur = erp.cursor()
ecur.execute("SELECT org_id, org_name FROM sys_organization WHERE delete_flag = 0")
orgs = {r[0]: r[1] for r in ecur.fetchall()}
erp.close()

wh = pymysql.connect(**WH)
wcur = wh.cursor()
wcur.execute("SELECT id, org_id, org_name FROM wh_platform_app WHERE delete_flag = 0")
rows = wcur.fetchall()
updated = 0
for rid, org_id, org_name in rows:
    if org_name:
        continue
    if not org_id:
        continue
    name = orgs.get(org_id, '')
    if not name:
        print('org not found:', org_id)
        continue
    wcur.execute("UPDATE wh_platform_app SET org_name = %s WHERE id = %s", (name, rid))
    updated += wcur.rowcount
wh.commit()
print('apps=%d updated=%d' % (len(rows), updated))
wcur.execute("SELECT id, app_name, org_id, org_name FROM wh_platform_app WHERE delete_flag = 0")
for r in wcur.fetchall():
    print(' ', r)
wh.close()
