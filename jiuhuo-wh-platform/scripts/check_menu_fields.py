# -*- coding: utf-8 -*-
import json, sys, urllib.request
sys.path.insert(0, r"D:\code\jiuhuo-wh-platform\scripts")
from test_ai import login

token = login('13572541181')['data']['token']
req = urllib.request.Request("http://localhost:9999/api/user/current/get", data=b"{}", method="POST",
                             headers={"Authorization": "Bearer " + token, "Content-Type": "application/json"})
with urllib.request.urlopen(req, timeout=40) as resp:
    body = json.loads(resp.read().decode("utf-8"))
ml = (body.get('data') or {}).get('menuList') or []
print("总数：", len(ml))
print("=== 字段全集（第一条） ===")
print(list(ml[0].keys()))
for name in ('通知公告', '资产档案', '外呼平台', '考勤管理'):
    for i in ml:
        if i.get('menuName') == name:
            print(json.dumps(i, ensure_ascii=False))
            break
print("=== 无 requestPath 的项数 ===", len([i for i in ml if not i.get('requestPath')]))
print("=== menuType 分布 ===")
from collections import Counter
print(Counter([i.get('menuType') for i in ml]))
