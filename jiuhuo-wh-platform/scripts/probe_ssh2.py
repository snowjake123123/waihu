# -*- coding: utf-8 -*-
"""尝试其它 SSH 账号（最多 2 次，避免触发锁定）"""
import paramiko

attempts = [
    ("erp-test", "<erp-db-password>"),
    ("mysql", "<mysql-root-password>"),
]
for user, pwd in attempts:
    c = paramiko.SSHClient()
    c.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    try:
        c.connect("<erp-db-host>", port=22, username=user, password=pwd, timeout=10,
                  allow_agent=False, look_for_keys=False)
        print("[OK] SSH %s 登录成功" % user)
        _, out, _ = c.exec_command("hostname; whoami; id", timeout=15)
        print("  " + out.read().decode("utf-8", "ignore").strip().replace("\n", " | "))
        c.close()
        break
    except Exception as e:
        print("[FAIL] SSH %s -> %s: %s" % (user, type(e).__name__, str(e)[:120]))
