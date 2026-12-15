# -*- coding: utf-8 -*-
"""在 ProxySQL 6033 上尝试更多账号组合"""
import pymysql

combos = [
    ("root", "QLtest@2025"),
    ("root", ""),
    ("proxysql", "QL@2025#mysql"),
    ("proxysql", "proxysql"),
    ("admin", "QL@2025#mysql"),
    ("mysql", "QL@2025#mysql"),
    ("wh_platform", "QL@2025#mysql"),
    ("jiuhuo", "QL@2025#mysql"),
]
for user, pwd in combos:
    try:
        conn = pymysql.connect(host="10.0.0.10", port=6033, user=user, password=pwd, connect_timeout=6)
        cur = conn.cursor()
        cur.execute("SELECT CURRENT_USER()")
        print("[OK] 6033 %s / [%s] -> %s" % (user, pwd, cur.fetchone()[0]))
        conn.close()
    except Exception as e:
        print("[FAIL] 6033 %s / [%s] -> %s" % (user, pwd, str(e)[:100]))
