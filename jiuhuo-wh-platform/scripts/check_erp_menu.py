# -*- coding: utf-8 -*-
"""检查 ERP 用户菜单接口返回是否还有外呼子菜单（urllib 版）"""
import json, sys, urllib.request
sys.path.insert(0, r"D:\code\jiuhuo-wh-platform\scripts")
from test_ai import login

token = login('13572541181')['data']['token']
url = "http://localhost:9999/api/user/menu/userMenuList"
req = urllib.request.Request(url, headers={"Authorization": "Bearer " + token})
with urllib.request.urlopen(req, timeout=30) as resp:
    body = json.loads(resp.read().decode("utf-8"))
print("code:", body.get('code'), "msg:", body.get('message'))
data = body.get('data')

def walk(items, depth=0, hits=None):
    if hits is None: hits = []
    for it in (items or []):
        name = it.get('menuName') or it.get('name') or it.get('title') or ''
        path = it.get('path') or it.get('url') or ''
        if '外呼' in str(name) or str(path).lower().startswith('/wh'):
            hits.append({"d": depth, "name": name, "path": path,
                         "perm": it.get('permissionCode') or it.get('permission') or it.get('perms'),
                         "id": it.get('id') or it.get('menuId')})
        walk(it.get('children'), depth + 1, hits)
    return hits

hits = walk(data)
print("外呼相关节点数：", len(hits))
for h in hits:
    print("  " + json.dumps(h, ensure_ascii=False))
