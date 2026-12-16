# -*- coding: utf-8 -*-
"""在 ProxySQL 6033 上尝试更多账号组合"""
import pymysql

combos = [
    ("root", "<erp-db-password>"),
    ("root", ""),
    ("proxysql", "<mysql-root-password>"),
    ("proxysql", "proxysql"),
    ("admin", "<mysql-root-password>"),
    ("mysql", "<mysql-root-password>"),
    ("wh_platform", "<mysql-root-password>"),
    ("jiuhuo", "<mysql-root-password>"),
]
for user, pwd in combos:
    try:
        conn = pymysql.connect(host="<erp-db-host>", port=6033, user=user, password=pwd, connect_timeout=6)
        cur = conn.cursor()
        cur.execute("SELECT CURRENT_USER()")
        print("[OK] 6033 %s / [%s] -> %s" % (user, pwd, cur.fetchone()[0]))
        conn.close()
    except Exception as e:
        print("[FAIL] 6033 %s / [%s] -> %s" % (user, pwd, str(e)[:100]))
