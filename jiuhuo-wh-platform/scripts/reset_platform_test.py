# -*- coding: utf-8 -*-
"""清空平台侧测试残留，为 test_platform.py 准备干净数据"""
import pymysql

c = pymysql.connect(host="10.0.0.100", port=3306, user="wh_platform", password="Wh@2025#platform", database="jh-wh", connect_timeout=10, charset="utf8mb4")
cur = c.cursor()
for t in ("wh_billing_invoice", "wh_billing_usage", "wh_platform_app", "wh_platform_account", "wh_billing_rule"):
    cur.execute("SELECT COUNT(*) FROM `%s`" % t)
    before = cur.fetchone()[0]
    cur.execute("DELETE FROM `%s`" % t)
    print("[清理] %-22s 删除 %d 行" % (t, before))
c.commit()
c.close()
