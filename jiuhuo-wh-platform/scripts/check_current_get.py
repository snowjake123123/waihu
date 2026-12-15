# -*- coding: utf-8 -*-
import json, sys, urllib.request
sys.path.insert(0, r"D:\code\jiuhuo-wh-platform\scripts")
from test_ai import login

token = login('13572541181')['data']['token']
for path in ("/user/current/get", "/current/get"):
    try:
        req = urllib.request.Request("http://localhost:9999/api" + path, data=b"{}", method="POST",
                                     headers={"Authorization": "Bearer " + token, "Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=40) as resp:
            body = json.loads(resp.read().decode("utf-8"))
        print("\n=== POST %s code=%s msg=%s ===" % (path, body.get('code'), body.get('message')))
        data = body.get('data') or {}
        print("data keys:", list(data.keys())[:20])
        ml = data.get('menuList') or []
        print("menuList 长度：", len(ml))
        hit = [i for i in ml if 'wh' in str(i.get('permission')) or '外呼' in str(i.get('menuName'))]
        print("含 wh 的项：", len(hit))
        for i in hit:
            print("  " + json.dumps({k: i.get(k) for k in ('menuId','menuName','menuType','permission','requestPath','deleteFlag')}, ensure_ascii=False))
    except Exception as e:
        print("\n=== POST %s ERR: %s" % (path, e))
