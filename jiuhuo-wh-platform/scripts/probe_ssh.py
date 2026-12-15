# -*- coding: utf-8 -*-
"""尝试 SSH 登录数据库服务器本机"""
import paramiko

HOST = "<erp-db-host>"
USER = "root"
PWD = "<mysql-root-password>"

client = paramiko.SSHClient()
client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
try:
    client.connect(HOST, port=22, username=USER, password=PWD, timeout=12,
                   allow_agent=False, look_for_keys=False)
    print("[OK] SSH 登录成功")
    for cmd in ("hostname", "whoami", "mysql -V 2>&1 | head -2", "command -v mysql", "ls /usr/bin/mysql* 2>/dev/null | head -5"):
        stdin, stdout, stderr = client.exec_command(cmd, timeout=20)
        out = stdout.read().decode("utf-8", "ignore").strip()
        err = stderr.read().decode("utf-8", "ignore").strip()
        print("$ %s\n  out=%s\n  err=%s" % (cmd, out or "-", err or "-"))
    client.close()
except Exception as e:
    print("[FAIL] SSH -> %s: %s" % (type(e).__name__, str(e)[:200]))
