# -*- coding: utf-8 -*-
"""电话授权存量数据回填组织字段（org_id / org_name）

背景：wh_phone_auth 早期只有部门维度，跨租户/组织授权改造后新增 org_id / org_name。
本脚本按 ERP 主数据 sys_user.org_id + sys_organization.org_name 回填存量数据。

用法：
    python db/05_backfill_auth_org.py
依赖：pymysql
"""
import pymysql

WH = dict(host='<db-host>', port=3306, user='wh_platform', password='<db-password>', db='jh-wh', charset='utf8mb4')
ERP = dict(host='<erp-db-host>', port=6033, user='erp-test', password='<erp-db-password>', db='jh-erp-tmp3', charset='utf8mb4')


def main():
    erp = pymysql.connect(**ERP)
    ecur = erp.cursor()
    ecur.execute("SELECT user_id, tenant_id, org_id FROM sys_user WHERE delete_flag = 0")
    users = {r[0]: (r[1], r[2]) for r in ecur.fetchall()}
    ecur.execute("SELECT org_id, org_name FROM sys_organization WHERE delete_flag = 0")
    orgs = {r[0]: r[1] for r in ecur.fetchall()}
    erp.close()

    wh = pymysql.connect(**WH)
    wcur = wh.cursor()
    wcur.execute("SELECT id, user_id, tenant_id FROM wh_phone_auth WHERE delete_flag = 0")
    rows = wcur.fetchall()
    updated = 0
    for rid, user_id, tenant_id in rows:
        hit = users.get(user_id)
        if not hit:
            continue
        u_tenant, u_org = hit
        org_id = u_org or 0
        org_name = orgs.get(org_id, '') if org_id else ''
        # 用户所属租户与授权记录租户一致时才回填，避免历史脏数据串租户
        if u_tenant and tenant_id and int(u_tenant) != int(tenant_id):
            continue
        wcur.execute(
            "UPDATE wh_phone_auth SET org_id = %s, org_name = %s WHERE id = %s AND (org_id = 0 OR org_id IS NULL)",
            (org_id, org_name, rid))
        updated += wcur.rowcount
    wh.commit()
    print('授权记录 %d 条，回填组织 %d 条' % (len(rows), updated))
    wcur.execute("SELECT id, tenant_id, org_id, org_name, user_name FROM wh_phone_auth WHERE delete_flag = 0 ORDER BY id")
    for r in wcur.fetchall():
        print('  ', r)
    wh.close()


if __name__ == '__main__':
    main()
