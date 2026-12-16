# -*- coding: utf-8 -*-
"""确认 jiuhuo_wh 是否存在、是否有表、字符集"""
import pymysql

conn = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>",
                       connect_timeout=10, charset="utf8mb4")
cur = conn.cursor()

# 1) SCHEMATA 里是否有 jiuhuo_wh
try:
    cur.execute("""SELECT SCHEMA_NAME, DEFAULT_CHARACTER_SET_NAME, DEFAULT_COLLATION_NAME
                   FROM information_schema.SCHEMATA WHERE SCHEMA_NAME IN ('jiuhuo_wh','jh-erp-tmp3')""")
    print("SCHEMATA：", cur.fetchall())
except Exception as e:
    print("SCHEMATA 失败：", str(e)[:120])

# 2) information_schema.TABLES 里 jiuhuo_wh 的表数（如果有权限元数据应可见）
try:
    cur.execute("""SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='jiuhuo_wh'""")
    print("jiuhuo_wh 表数（元数据）：", cur.fetchone()[0])
except Exception as e:
    print("TABLES 失败：", str(e)[:120])

# 3) 直接 USE 试
try:
    cur.execute("USE `jiuhuo_wh`")
    print("USE jiuhuo_wh 成功")
    cur.execute("SHOW TABLES")
    tabs = [r[0] for r in cur.fetchall()]
    print("表数：", len(tabs), "|", ", ".join(tabs[:10]))
except Exception as e:
    print("USE/SHOW 失败：", str(e)[:150])

conn.close()
