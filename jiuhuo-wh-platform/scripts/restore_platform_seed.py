# -*- coding: utf-8 -*-
"""恢复平台侧种子数据（从 ERP 库重新导入 5 张表）"""
import pymysql

SRC = dict(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>", database="jh-erp-tmp3")
DST = dict(host="<db-host>", port=3306, user="wh_platform", password="<db-password>", database="jh-wh")
TABLES = ["wh_platform_account", "wh_platform_app", "wh_billing_rule", "wh_billing_usage", "wh_billing_invoice"]

src = pymysql.connect(connect_timeout=15, charset="utf8mb4", **SRC)
dst = pymysql.connect(connect_timeout=15, charset="utf8mb4", **DST)
scur, dcur = src.cursor(), dst.cursor()
dcur.execute("SET FOREIGN_KEY_CHECKS=0")

for t in TABLES:
    dcur.execute("DELETE FROM `%s`" % t)
    scur.execute("SELECT * FROM `%s`" % t)
    cols = [d[0] for d in scur.description]
    rows = scur.fetchall()
    if not rows:
        print("%-22s 源为空，已清空" % t); continue
    sql = "INSERT INTO `%s` (%s) VALUES (%s)" % (t, ",".join("`%s`" % c for c in cols), ",".join(["%s"]*len(cols)))
    dcur.executemany(sql, rows)
    print("%-22s 恢复 %d 行" % (t, len(rows)))

dst.commit()
dcur.execute("SET FOREIGN_KEY_CHECKS=1")

# 打印关键种子，确认腾讯云应用在
dcur.execute("SELECT id, provider, tenant_id, org_id FROM wh_platform_account")
print("[账号]", dcur.fetchall())
dcur.execute("SELECT id, app_id, provider, tenant_id, org_id FROM wh_platform_app")
print("[应用]", dcur.fetchall())
dcur.execute("SELECT id, billing_mode, unit_price, priority, tenant_id FROM wh_billing_rule")
print("[规则]", dcur.fetchall())
src.close(); dst.close()
