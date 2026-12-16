# -*- coding: utf-8 -*-
import pymysql

# <db-host> 侧：谁在连 jh-wh
c = pymysql.connect(host="<db-host>", port=3306, user="root", password="<db-root-password>", connect_timeout=10, charset="utf8mb4")
cur = c.cursor()
cur.execute("SELECT id, user, host, db, command, time FROM information_schema.PROCESSLIST WHERE db='jh-wh'")
print("[jh-wh 上的连接]")
for r in cur.fetchall():
    print("   ", r)
cur.execute("SHOW DATABASES LIKE 'jh-wh'")
print("[库]", cur.fetchall())
cur.execute("SELECT COUNT(*) FROM `jh-wh`.wh_config")
print("[jh-wh.wh_config 行数]", cur.fetchone()[0])
c.close()

# <erp-db-host> 侧：外呼后端是否还在连 ERP 库（看 erp-test 连接数量）
c2 = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>", connect_timeout=10, charset="utf8mb4")
cur2 = c2.cursor()
cur2.execute("SELECT id, user, host, db, command FROM information_schema.PROCESSLIST WHERE db='jh-erp-tmp3'")
rows = cur2.fetchall()
print("[jh-erp-tmp3 上的连接] 共 %d 条" % len(rows))
for r in rows[:12]:
    print("   ", r)
c2.close()
