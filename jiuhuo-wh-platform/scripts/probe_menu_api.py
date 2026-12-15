# -*- coding: utf-8 -*-
import json, sys, urllib.request
sys.path.insert(0, r"D:\code\jiuhuo-wh-platform\scripts")
from test_ai import login

token = login('13572541181')['data']['token']
for path in ("/user/menu/userMenuList", "/user/menu/list", "/user/menu/getRouters"):
    try:
        req = urllib.request.Request("http://localhost:9999/api" + path, headers={"Authorization": "Bearer " + token})
        with urllib.request.urlopen(req, timeout=30) as resp:
            body = json.loads(resp.read().decode("utf-8"))
        data = body.get('data')
        print("\n=== %s code=%s ===" % (path, body.get('code')))
        if isinstance(data, list):
            print("顶层项数：", len(data))
            def count(items):
                n = len(items or [])
                for it in (items or []):
                    n += count(it.get('children') if isinstance(it, dict) else None)
                return n
            print("含子总节点数：", count(data))
            for it in data[:3]:
                if isinstance(it, dict):
                    print("  " + json.dumps({k: it.get(k) for k in ('id','menuId','menuName','name','title','path','requestPath','parentId') if k in it}, ensure_ascii=False))
                    print("     keys:", list(it.keys())[:14])
        else:
            print("data 类型：", type(data).__name__, str(data)[:200])
    except Exception as e:
        print("\n=== %s ERR: %s" % (path, e))
