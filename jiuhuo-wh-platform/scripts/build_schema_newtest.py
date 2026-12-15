# -*- coding: utf-8 -*-
"""在 10.0.0.100:3306 修正 wh_platform 账号并执行建表"""
import re, pymysql

HOST, PORT = "10.0.0.100", 3306
ROOT_U, ROOT_P = "root", "QL@2025#biz_uat"
DB = "jh-wh"
APP_U, APP_P = "wh_platform", "Wh@2025#platform"

root = pymysql.connect(host=HOST, port=PORT, user=ROOT_U, password=ROOT_P, connect_timeout=10, charset="utf8mb4")
cur = root.cursor()
# 注意：无 args 时 pymysql 不做 % 格式化，SQL 内 '%' 即字面值
try:
    cur.execute("CREATE USER IF NOT EXISTS 'wh_platform'@'%' IDENTIFIED BY 'Wh@2025#platform'")
    print("[账号] wh_platform@'%' 就绪")
except Exception as e:
    print("[账号] 失败:", str(e)[:150])
try:
    cur.execute("GRANT ALL PRIVILEGES ON `jh-wh`.* TO 'wh_platform'@'%'")
    cur.execute("FLUSH PRIVILEGES")
    print("[授权] jh-wh.* -> wh_platform@'%' 完成")
except Exception as e:
    print("[授权] 失败:", str(e)[:150])
cur.execute("SELECT user, host FROM mysql.user WHERE user='wh_platform'")
print("[用户确认]", cur.fetchall())
root.close()

# 建表
schema = open("db/02_schema.sql", encoding="utf-8").read()
stmts = []
for raw in schema.split(";"):
    s = "\n".join(l for l in raw.splitlines() if not l.strip().startswith("--")).strip()
    if not s: continue
    if re.match(r"(?i)^(CREATE\s+DATABASE|USE\s|GRANT|CREATE\s+USER|FLUSH)", s): continue
    stmts.append(s)

c = pymysql.connect(host=HOST, port=PORT, user=APP_U, password=APP_P, database=DB, connect_timeout=10, charset="utf8mb4")
cc = c.cursor()
ok = fail = 0
for i, s in enumerate(stmts, 1):
    try:
        cc.execute(s); ok += 1
    except Exception as e:
        fail += 1; print("    #%d %s -> %s" % (i, s.split("\n")[0][:60], str(e)[:110]))
c.commit()
cc.execute("SHOW TABLES")
tabs = [r[0] for r in cc.fetchall()]
print("[建表] 成功 %d / 失败 %d / 共 %d 张表" % (ok, fail, len(tabs)))
print("[表清单]", ", ".join(sorted(tabs)))
c.close()
