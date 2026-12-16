# -*- coding: utf-8 -*-
import pymysql

CANDS = [
    ("erp-client", "<erp-client-password>"),
    ("jh_root", "<dev-db-password>"),
    ("jh_dev", "<dev-db-password>"),
    ("jh_uat", "<uat-db-password>"),
    ("erp-test", "<erp-db-password>"),
]
for user, pwd in CANDS:
    try:
        c = pymysql.connect(host="<erp-db-host>", port=6033, user=user, password=pwd,
                            connect_timeout=8, charset="utf8mb4")
        cur = c.cursor()
        cur.execute("SELECT CURRENT_USER()")
        who = cur.fetchone()[0]
        cur.execute("SHOW GRANTS")
        g = [r[0] for r in cur.fetchall()]
        # 判断是否有全局 CREATE
        has_create = any(("ON *.*" in x and "CREATE" in x) for x in g)
        print("OK", user, "as", who, "| 全局CREATE:", has_create)
        if not has_create:
            for x in g:
                if "ON *.*" in x:
                    print("     ", x)
        else:
            cur.execute("CREATE DATABASE IF NOT EXISTS `jiuhuo_wh` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci")
            print("     建库成功！")
        c.close()
        break
    except Exception as e:
        print("FAIL", user, "->", str(e)[:100])
