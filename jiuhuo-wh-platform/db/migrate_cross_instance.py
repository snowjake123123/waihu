# -*- coding: utf-8 -*-
"""跨实例迁移：<erp-db-host>:6033/jh-erp-tmp3 -> <db-host>:3306/jh-wh"""
import pymysql

SRC = dict(host="<erp-db-host>", port=6033, user="erp-test", password="<erp-db-password>", database="jh-erp-tmp3")
DST = dict(host="<db-host>", port=3306, user="wh_platform", password="<db-password>", database="jh-wh")

TABLES = ["wh_attention_list","wh_billing_invoice","wh_billing_rule","wh_billing_usage",
          "wh_call_analysis","wh_call_record","wh_call_task","wh_call_task_customer",
          "wh_config","wh_config_audit","wh_customer_problem","wh_daily_summary",
          "wh_followup_log","wh_knowledge_doc","wh_operation_audit","wh_phone_auth",
          "wh_platform_account","wh_platform_app","wh_problem_cluster","wh_record_retention",
          "wh_reply_task","wh_requirement","wh_transcript"]

src = pymysql.connect(connect_timeout=15, charset="utf8mb4", **SRC)
dst = pymysql.connect(connect_timeout=15, charset="utf8mb4", **DST)
scur, dcur = src.cursor(), dst.cursor()

dcur.execute("SET FOREIGN_KEY_CHECKS=0")
dcur.execute("SET UNIQUE_CHECKS=0")
print("%-26s %8s %8s" % ("表名", "源行数", "写入"))

total = 0
for t in TABLES:
    scur.execute("SELECT * FROM `%s`" % t)
    cols = [d[0] for d in scur.description]
    rows = scur.fetchall()
    if not rows:
        print("%-26s %8d %8s" % (t, 0, "-"))
        continue
    placeholders = ",".join(["%s"] * len(cols))
    sql = "INSERT INTO `%s` (%s) VALUES (%s)" % (t, ",".join("`%s`" % c for c in cols), placeholders)
    try:
        dcur.executemany(sql, rows)
        dst.commit()
        total += len(rows)
        print("%-26s %8d %8d" % (t, len(rows), len(rows)))
    except Exception as e:
        dst.rollback()
        print("%-26s %8d  FAIL %s" % (t, len(rows), str(e)[:90]))

dcur.execute("SET FOREIGN_KEY_CHECKS=1")
print("---\n[写入合计] %d 行" % total)

# 校验
print("\n%-26s %8s %8s %6s" % ("表名", "源", "新库", "结果"))
same = diff = 0
for t in TABLES:
    scur.execute("SELECT COUNT(*) FROM `%s`" % t); s = scur.fetchone()[0]
    dcur.execute("SELECT COUNT(*) FROM `%s`" % t); d = dcur.fetchone()[0]
    flag = "OK" if s == d else "DIFF"
    if s == d: same += 1
    else: diff += 1
    print("%-26s %8d %8d %6s" % (t, s, d, flag))
print("---\n[校验] %d/%d 表行数一致，差异 %d 张" % (same, len(TABLES), diff))

src.close(); dst.close()
