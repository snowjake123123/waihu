# -*- coding: utf-8 -*-
"""独立服务冒烟：ERP 登录 -> 平台服务接口"""
import json, sys, urllib.parse, urllib.request

sys.path.insert(0, r"D:\code\huake-erp-mcf-worktrees\mcf-feature-2620-waihuxitong")
from test_ai import login

WH_BASE = "http://localhost:9997/api"

def wh_call(method, path, token=None, body=None):
    data = None
    headers = {"X-Language": "zh_CN"}
    if token:
        headers["Authorization"] = "Bearer " + token
    if body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json;charset=utf-8"
    req = urllib.request.Request(WH_BASE + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=60) as resp:
            return json.loads(resp.read().decode())
    except urllib.error.HTTPError as e:
        return {"code": e.code, "msg": e.read().decode()[:300]}

res = login("13572541181")
token = res["data"]["token"]
print("登录成功, userId =", res["data"].get("userId"), "token =", token[:10] + "...")

for path in ["/wh/platform/current", "/wh/platform/overview", "/wh/platform/options"]:
    r = wh_call("GET", path, token)
    body = json.dumps(r, ensure_ascii=False)
    print(path, "->", body[:320].replace("\n", " "))

# 工作台端接口
r = wh_call("POST", "/wh/record/page", token, {"pageNum": 1, "pageSize": 3})
print("/wh/record/page ->", json.dumps(r, ensure_ascii=False)[:260])
r = wh_call("POST", "/wh/task/page", token, {"pageNum": 1, "pageSize": 3})
print("/wh/task/page ->", json.dumps(r, ensure_ascii=False)[:260])
r = wh_call("GET", "/wh/dashboard/summary", token)
print("/wh/dashboard/summary ->", json.dumps(r, ensure_ascii=False)[:200])
