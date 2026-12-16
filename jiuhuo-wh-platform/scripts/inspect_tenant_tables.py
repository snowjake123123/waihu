# -*- coding: utf-8 -*-
import pymysql

c = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>", database="jh-erp-tmp3", connect_timeout=10, charset="utf8mb4")
cur = c.cursor()

for t in ("sys_tenant", "sys_org", "sys_organization", "sys_tenant_org"):
    try:
        cur.execute("SHOW COLUMNS FROM `%s`" % t)
        cols = cur.fetchall()
        print("[表] %s" % t)
        for x in cols:
            print("     ", x[0], x[1])
    except Exception as e:
        print("[表] %s 不存在: %s" % (t, str(e)[:60]))

# 租户与组织的实际数据
try:
    cur.execute("SELECT * FROM sys_tenant LIMIT 5")
    print("[sys_tenant 样本]", cur.fetchall())
except Exception as e:
    print("[sys_tenant 查询失败]", str(e)[:80])
c.close()
