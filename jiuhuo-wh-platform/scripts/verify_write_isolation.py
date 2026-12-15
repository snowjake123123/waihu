# -*- coding: utf-8 -*-
"""写隔离验证：回归跑完后，审计表应只在新库增长"""
import pymysql

src = pymysql.connect(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>", database="jh-erp-tmp3", connect_timeout=10, charset="utf8mb4")
dst = pymysql.connect(host="<db-host>", port=3306, user="wh_platform", password="<db-password>", database="jh-wh", connect_timeout=10, charset="utf8mb4")
sc, dc = src.cursor(), dst.cursor()

print("%-24s %10s %10s" % ("表", "ERP库(旧)", "jh-wh(新)"))
for t in ("wh_operation_audit", "wh_config", "wh_call_record", "wh_followup_log", "wh_transcript"):
    sc.execute("SELECT COUNT(*) FROM `%s`" % t); s = sc.fetchone()[0]
    dc.execute("SELECT COUNT(*) FROM `%s`" % t); d = dc.fetchone()[0]
    print("%-24s %10d %10d  %s" % (t, s, d, "OK 新库承接写入" if d >= s else "注意 新库少"))

# 迁移基线：audit 源 172 / 新 172；回归后新库应 > 172，旧库应仍 172
sc.execute("SELECT MAX(created_at) FROM wh_operation_audit")
print("[ERP库 audit 最新时间]", sc.fetchone()[0])
dc.execute("SELECT MAX(created_at) FROM wh_operation_audit")
print("[jh-wh audit 最新时间]", dc.fetchone()[0])
src.close(); dst.close()
