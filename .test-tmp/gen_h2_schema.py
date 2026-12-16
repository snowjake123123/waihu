#!/usr/bin/env python3
"""从 02_schema.sql 抽取回调链路所需表，转成 H2(MySQL 模式) 可执行 DDL（临时测试脚手架）"""
import re

src = "/workspace/waihu-z4nuvzor/jiuhuo-wh-platform/db/02_schema.sql"
tables = ["wh_call_record", "wh_transcript", "wh_call_task_customer", "wh_config",
          "wh_billing_rule", "wh_billing_usage", "wh_phone_auth",
          "wh_tenant_account", "wh_arrears", "wh_platform_app", "wh_platform_account"]
import glob

sql = "\n".join(open(p, encoding="utf-8", errors="ignore").read()
                for p in sorted(glob.glob("/workspace/waihu-z4nuvzor/jiuhuo-wh-platform/db/*.sql")))

blocks = []
for t in tables:
    m = re.search(r"CREATE TABLE (?:IF NOT EXISTS )?`" + t + r"` \(.*?\n\)[^;]*;", sql, re.S)
    if not m:
        raise SystemExit("missing table " + t)
    ddl = m.group(0)
    # 去掉 MySQL 专有表选项，保留列定义与索引
    ddl = re.sub(r"\) ENGINE=.*?;", ");", ddl, flags=re.S)
    ddl = re.sub(r"AUTO_INCREMENT=\d+ ", "", ddl)
    ddl = ddl.replace("utf8mb4_0900_ai_ci", "utf8mb4_general_ci")
    # H2 不认 json 默认值场景，改 text（测试不写 json 字段）
    ddl = ddl.replace("`speaker_label` json DEFAULT NULL", "`speaker_label` text DEFAULT NULL")
    blocks.append(ddl)

open("/tmp/h2_schema.sql", "w", encoding="utf-8").write("\n\n".join(blocks) + "\n")
print("tables:", len(blocks))
