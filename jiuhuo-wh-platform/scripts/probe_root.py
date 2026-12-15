# -*- coding: utf-8 -*-
import pymysql

for port in (6033, 3306):
    try:
        conn = pymysql.connect(host="10.0.0.10", port=port, user="root",
                               password="QL@2025#mysql", connect_timeout=8)
        cur = conn.cursor()
        cur.execute("SELECT CURRENT_USER(), VERSION()")
        u, v = cur.fetchone()
        print("[OK] port=%s user=%s version=%s" % (port, u, v))
        cur.execute("SHOW DATABASES")
        dbs = [r[0] for r in cur.fetchall()]
        print("    databases(%d): %s" % (len(dbs), ", ".join(dbs[:30])))
        try:
            cur.execute("SHOW GRANTS")
            for g in cur.fetchall():
                print("    grant:", str(g[0])[:140])
        except Exception as e:
            print("    grants err:", str(e)[:100])
        conn.close()
    except Exception as e:
        print("[FAIL] port=%s -> %s" % (port, str(e)[:160]))
