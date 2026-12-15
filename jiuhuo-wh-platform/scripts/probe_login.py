# -*- coding: utf-8 -*-
import json, sys
sys.path.insert(0, r"D:\code\jiuhuo-wh-platform\scripts")
from test_ai import login

d = login('13572541181')
data = d.get('data') or {}
print("login data keys:", list(data.keys()))
for k in data:
    v = data[k]
    if isinstance(v, list):
        print("  %s: list len=%d" % (k, len(v)))
        if k.lower() in ('permission','permissions','perms','auth'):
            hit = [x for x in v if 'wh' in str(x)]
            print("    含 wh 的权限：", hit)
    elif isinstance(v, str) and len(v) > 300:
        print("  %s: str len=%d" % (k, len(v)))
    else:
        print("  %s: %r" % (k, v))
