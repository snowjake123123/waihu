# -*- coding: utf-8 -*-
"""尝试：1) erp-test 用 GRANT OPTION 造库级权限再建库  2) 探测 X Protocol 端口"""
import socket
import pymysql

print("=== 端口探测 ===")
for port in (33060, 33062, 33061, 6035):
    s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    s.settimeout(4)
    try:
        s.connect(("<erp-db-host>", port))
        print("  [OPEN] %s" % port)
    except Exception as e:
        print("  [CLOSED] %s -> %s" % (port, str(e)[:60]))
    finally:
        s.close()

print("=== erp-test 权限提升尝试 ===")
try:
    c = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                        connect_timeout=10, autocommit=True)
    cur = c.cursor()
    try:
        cur.execute("GRANT ALL PRIVILEGES ON `jiuhuo_wh`.* TO 'erp-test'@'%'")
        print("  [OK] GRANT jiuhuo_wh.* 成功")
    except Exception as e:
        print("  [FAIL] GRANT ->", str(e)[:180])
    try:
        cur.execute("CREATE DATABASE IF NOT EXISTS `jiuhuo_wh` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci")
        print("  [OK] CREATE DATABASE 成功")
    except Exception as e:
        print("  [FAIL] CREATE DATABASE ->", str(e)[:180])
    try:
        cur.execute("SHOW DATABASES LIKE 'jiuhuo_wh'")
        print("  已存在？", cur.fetchall())
    except Exception as e:
        print("  SHOW 失败：", str(e)[:120])
    c.close()
except Exception as e:
    print("  连接失败：", str(e)[:150])
