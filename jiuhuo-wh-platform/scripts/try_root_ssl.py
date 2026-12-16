# -*- coding: utf-8 -*-
"""尝试 SSL / 不同认证方式连接 root"""
import pymysql

attempts = [
    ("SSL 空字典", dict(ssl={})),
    ("SSL ca=None", dict(ssl={"ca": None})),
    ("SSL 禁用校验+utf8", dict(ssl={"check_hostname": False}, charset="utf8mb4")),
]
for label, kwargs in attempts:
    try:
        c = pymysql.connect(host="<erp-db-host>", port=6033, user="root", password="<mysql-root-password>",
                            connect_timeout=8, **kwargs)
        cur = c.cursor()
        cur.execute("SELECT CURRENT_USER()")
        print("[OK] %s -> %s" % (label, cur.fetchone()[0]))
        c.close()
    except Exception as e:
        print("[FAIL] %s -> %s" % (label, str(e)[:150]))
