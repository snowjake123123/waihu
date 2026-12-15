# -*- coding: utf-8 -*-
"""用本机 SSH 私钥尝试登录 <erp-db-host>"""
import os
import paramiko

KEY_DIR = r"C:\Users\Administrator\.ssh"
keys = []
for name in ("miaochaofu", "snow"):
    p = os.path.join(KEY_DIR, name)
    if os.path.exists(p):
        keys.append(p)

print("可用私钥：", keys)

attempts = []
for k in keys:
    base = os.path.basename(k)
    for user in ("root", base, "ubuntu"):
        attempts.append((user, k))

for user, key in attempts:
    c = paramiko.SSHClient()
    c.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    try:
        c.connect("<erp-db-host>", port=22, username=user, key_filename=key, timeout=10,
                  allow_agent=False, look_for_keys=False, banner_timeout=15)
        print("[OK] key=%s user=%s" % (os.path.basename(key), user))
        _, out, err = c.exec_command("hostname; whoami; command -v mysql || echo NO_MYSQL", timeout=20)
        print("   " + out.read().decode("utf-8", "ignore").strip().replace("\n", " | "))
        c.close()
        break
    except Exception as e:
        print("[FAIL] key=%s user=%s -> %s: %s" % (os.path.basename(key), user, type(e).__name__, str(e)[:100]))
