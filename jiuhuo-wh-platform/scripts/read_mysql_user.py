# -*- coding: utf-8 -*-
"""用 erp-test 读 mysql.user，确认 root 账号的 host 分布"""
import pymysql

conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                       connect_timeout=10)
cur = conn.cursor()
try:
    cur.execute("SELECT user, host, plugin FROM mysql.user ORDER BY user, host")
    rows = cur.fetchall()
    print("mysql.user 共 %d 条：" % len(rows))
    for u, h, p in rows:
        if u in ("root", "erp-test", "wh_platform", "admin"):
            print("  %-14s @ %-22s plugin=%s" % (u, h, p))
except Exception as e:
    print("读 mysql.user 失败：", str(e)[:160])
try:
    cur.execute("SELECT @@hostname, @@port, @@version, @@datadir")
    print("实例信息：", cur.fetchone())
except Exception as e:
    print("实例信息失败：", str(e)[:120])
try:
    cur.execute("SHOW DATABASES")
    print("库数：", len(cur.fetchall()))
except Exception as e:
    print("库列表失败：", str(e)[:120])
conn.close()
