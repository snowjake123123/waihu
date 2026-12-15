# -*- coding: utf-8 -*-
"""清理虚构测试租户的账单/用量，使 invoice/generate 可重新出账"""
import pymysql

c = pymysql.connect(host="10.0.0.100", port=3306, user="wh_platform", password="Wh@2025#platform", database="jh-wh", connect_timeout=10, charset="utf8mb4")
cur = c.cursor()
for t in ("wh_billing_invoice", "wh_billing_usage"):
    cur.execute("DELETE FROM `%s` WHERE tenant_id='2999999999999999999'" % t)
    print("[清理] %-22s 删除 %d 行" % (t, cur.rowcount))
# 同时清掉上一轮测试新建的规则（TENANT_TEST 的）
cur.execute("DELETE FROM wh_billing_rule WHERE tenant_id='2999999999999999999'")
print("[清理] %-22s 删除 %d 行" % ("wh_billing_rule", cur.rowcount))
c.commit()
c.close()
