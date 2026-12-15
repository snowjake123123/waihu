#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
久火外呼平台 · 独立库建表 / 迁移 / 校验 一键执行

前置：已在 MySQL 主机本机执行 db/00_bootstrap_root.sql（建库 + 授权）
用法：
    python db/run_migration.py            # 建表 → 迁移 → 校验
    python db/run_migration.py --schema   # 只建表
    python db/run_migration.py --verify   # 只校验

说明：
- 目标库 jiuhuo_wh，源库 jh-erp-tmp3，两库在同一 MySQL 实例，INSERT ... SELECT 可直连
- 02 建表前会 DROP TABLE（首次执行安全）；若目标表已有数据，默认跳过迁移以免重复插入
- 校验逐表比对行数，全部一致才算通过
"""

import os
import sys

import pymysql

HOST = "<erp-db-host>"
PORT = 6033
TARGET_DB = "jiuhuo_wh"
SOURCE_DB = "jh-erp-tmp3"

# ProxySQL 只转发已登记账号：wh_platform 需运维登记后可用，erp-test 已登记
CANDIDATES = [
    ("wh_platform", "<db-password>"),
    ("erp-test", "<erp-db-password>"),
]

HERE = os.path.dirname(os.path.abspath(__file__))
TABLES = [
    "wh_attention_list", "wh_billing_invoice", "wh_billing_rule", "wh_billing_usage",
    "wh_call_analysis", "wh_call_record", "wh_call_task", "wh_call_task_customer",
    "wh_config", "wh_config_audit", "wh_customer_problem", "wh_daily_summary",
    "wh_followup_log", "wh_knowledge_doc", "wh_operation_audit", "wh_phone_auth",
    "wh_platform_account", "wh_platform_app", "wh_problem_cluster", "wh_record_retention",
    "wh_reply_task", "wh_requirement", "wh_transcript",
]


def connect():
    """按候选账号依次尝试连接，返回 (conn, user)"""
    last_err = None
    for user, pwd in CANDIDATES:
        try:
            conn = pymysql.connect(host=HOST, port=PORT, user=user, password=pwd,
                                   database=TARGET_DB, charset="utf8mb4",
                                   connect_timeout=10, autocommit=True)
            return conn, user
        except Exception as exc:
            last_err = exc
    raise SystemExit(
        "[失败] 无法连接 %s:%s/%s，最后错误：%s\n"
        "       若提示库不存在或 1044，请先在 MySQL 主机执行 db/00_bootstrap_root.sql"
        % (HOST, PORT, TARGET_DB, str(last_err)[:200])
    )


def split_sql(path):
    """按分号切分 SQL 文件，跳过 -- 注释行与空行"""
    with open(path, "r", encoding="utf-8") as fp:
        raw = fp.read()
    lines = []
    for line in raw.splitlines():
        stripped = line.strip()
        if not stripped or stripped.startswith("--"):
            continue
        lines.append(line)
    text = "\n".join(lines)
    statements = [s.strip() for s in text.split(";") if s.strip()]
    return statements


def run_sql_file(conn, path, label):
    statements = split_sql(path)
    ok = 0
    failed = []
    cur = conn.cursor()
    for idx, stmt in enumerate(statements, 1):
        try:
            cur.execute(stmt)
            ok += 1
        except Exception as exc:
            failed.append((idx, stmt.splitlines()[0][:90], str(exc)[:160]))
    print("[%s] 执行 %d 条，成功 %d 条，失败 %d 条" % (label, len(statements), ok, len(failed)))
    for item in failed:
        print("    #%d %s -> %s" % (item[0], item[1], item[2]))
    return len(failed) == 0


def table_rows(conn, db, table):
    cur = conn.cursor()
    cur.execute("SELECT COUNT(*) FROM `%s`.`%s`" % (db, table))
    return cur.fetchone()[0]


def main():
    mode = sys.argv[1] if len(sys.argv) > 1 else "--all"
    conn, user = connect()
    print("[连接] %s@%s:%s -> %s" % (user, HOST, PORT, TARGET_DB))

    # 目标表是否已有数据（用于避免重复迁移）
    has_data = False
    try:
        has_data = table_rows(conn, TARGET_DB, "wh_call_record") > 0
    except Exception:
        has_data = False

    if mode in ("--all", "--schema"):
        if has_data and mode == "--all":
            print("[跳过] 目标库已有数据，不重复建表/迁移（如需重建请手动清空）")
        else:
            schema_ok = run_sql_file(conn, os.path.join(HERE, "02_schema.sql"), "建表")
            if not schema_ok:
                print("[中止] 建表存在失败项，请检查上表")
                return 1

    if mode in ("--all", "--migrate"):
        if has_data:
            print("[跳过] 迁移：目标库 wh_call_record 已有数据")
        else:
            migrate_ok = run_sql_file(conn, os.path.join(HERE, "03_migrate_from_erp.sql"), "迁移")
            if not migrate_ok:
                print("[中止] 迁移存在失败项，请检查上表")
                return 1

    # 校验：逐表比对行数
    print("\n[校验] 逐表行数比对（新库 vs ERP 库）")
    print("    %-26s %10s %10s %s" % ("表名", "新库", "ERP库", "结果"))
    passed = 0
    mismatched = []
    for table in TABLES:
        try:
            new_cnt = table_rows(conn, TARGET_DB, table)
            old_cnt = table_rows(conn, SOURCE_DB, table)
            same = new_cnt == old_cnt
            passed += 1 if same else 0
            if not same:
                mismatched.append(table)
            print("    %-26s %10d %10d %s" % (table, new_cnt, old_cnt, "OK" if same else "DIFF"))
        except Exception as exc:
            mismatched.append(table)
            print("    %-26s %10s %10s ERR:%s" % (table, "-", "-", str(exc)[:60]))

    print("\n[结果] %d/%d 表行数一致" % (passed, len(TABLES)))
    if mismatched:
        print("        不一致：%s" % ", ".join(mismatched))
        return 1
    print("        独立库 jiuhuo_wh 迁移校验通过")
    return 0


if __name__ == "__main__":
    sys.exit(main())
