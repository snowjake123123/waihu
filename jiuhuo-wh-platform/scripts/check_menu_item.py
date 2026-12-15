# -*- coding: utf-8 -*-
import json, sys, urllib.request
sys.path.insert(0, r"D:\code\jiuhuo-wh-platform\scripts")
from test_ai import login

token = login('13572541181')['data']['token']
req = urllib.request.Request("http://localhost:9999/api/user/menu/userMenuList", headers={"Authorization": "Bearer " + token})
with urllib.request.urlopen(req, timeout=30) as resp:
    body = json.loads(resp.read().decode("utf-8"))
items = body.get('data') or []
exact = [i for i in items if i.get('permission') == 'wh:platform:list']
print("permission == wh:platform:list 的项数：", len(exact))
for i in exact:
    print(json.dumps({k: i.get(k) for k in ('menuId','menuName','menuType','permission','requestPath','deleteFlag','parentId','btnFlag')}, ensure_ascii=False))
    print("  menuType 类型：", type(i.get('menuType')).__name__, "| deleteFlag 类型：", type(i.get('deleteFlag')).__name__, "值：", i.get('deleteFlag'))
print("menuType 为 1 的项数：", len([i for i in items if i.get('menuType') == 1]))
print("menuType 为 1 且无 permission 的项数：", len([i for i in items if i.get('menuType') == 1 and not i.get('permission')]))
print("含『外呼』的项：")
for i in items:
    if '外呼' in str(i.get('menuName')):
        print("  " + json.dumps({k: i.get(k) for k in ('menuId','menuName','menuType','permission','deleteFlag')}, ensure_ascii=False))
