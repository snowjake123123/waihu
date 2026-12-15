# -*- coding: utf-8 -*-
import json, urllib.request

# 1) 无 token
req = urllib.request.Request("http://localhost:9997/api/wh/platform/current")
try:
    print("无token:", urllib.request.urlopen(req, timeout=10).read().decode()[:200])
except Exception as e:
    print("无token异常:", e)

# 2) 从 ERP 登录拿 token，再用平台服务校验
import sys
sys.path.insert(0, r"D:\code\huake-erp-mcf-worktrees\mcf-feature-2620-waihuxitong")
from test_ai import login, call
token = login("13572541181")
print("ERP token:", token[:12] + "...")

r = call("GET", "/wh/platform/current", token=token, base="http://localhost:9997/api")
print("平台/current:", json.dumps(r, ensure_ascii=False)[:400])

r2 = call("GET", "/wh/platform/overview", token=token, base="http://localhost:9997/api")
print("平台/overview:", json.dumps(r2, ensure_ascii=False)[:400])
