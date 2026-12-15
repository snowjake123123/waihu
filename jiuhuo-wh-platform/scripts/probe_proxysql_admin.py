# -*- coding: utf-8 -*-
"""探测 ProxySQL 管理端与其它可能的 MySQL 端口"""
import pymysql

targets = [
    (6032, "admin", "<mysql-root-password>"),
    (6032, "admin", "admin"),
    (6032, "proxysql", "<mysql-root-password>"),
    (6033, "admin", "<mysql-root-password>"),
    (6034, "root", "<mysql-root-password>"),
    (3307, "root", "<mysql-root-password>"),
    (13306, "root", "<mysql-root-password>"),
    (3308, "root", "<mysql-root-password>"),
]
for port, user, pwd in targets:
    try:
        conn = pymysql.connect(host="<erp-db-host>", port=port, user=user, password=pwd, connect_timeout=6)
        cur = conn.cursor()
        cur.execute("SELECT 1")
        print("[OK] port=%s user=%s pwd=%s" % (port, user, pwd))
        try:
            cur.execute("SELECT @@version, @@hostname")
            print("   ver:", cur.fetchone())
        except Exception as e:
            print("   ver err:", str(e)[:90])
        conn.close()
    except Exception as e:
        print("[FAIL] port=%s user=%s -> %s" % (port, user, str(e)[:110]))
