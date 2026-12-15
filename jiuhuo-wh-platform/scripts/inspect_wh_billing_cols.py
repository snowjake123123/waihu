# -*- coding: utf-8 -*-
import pymysql

c = pymysql.connect(host="<db-host>", port=3306, user="wh_platform", password="<db-password>", database="jh-wh", connect_timeout=10, charset="utf8mb4")
cur = c.cursor()

for t in ("wh_billing_usage", "wh_billing_invoice", "wh_billing_rule", "wh_platform_app", "wh_platform_account"):
    cur.execute("SHOW COLUMNS FROM `%s`" % t)
    cols = [x[0] for x in cur.fetchall()]
    print("=== %s ===" % t)
    print("   ", ", ".join(cols))
c.close()
