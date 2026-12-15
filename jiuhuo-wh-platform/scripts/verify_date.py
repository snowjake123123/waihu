# -*- coding: utf-8 -*-
"""验证 ISO8601 日期入参被正确解析"""
import json, sys, urllib.request
sys.path.insert(0, r"D:\code\huake-erp-mcf-worktrees\mcf-feature-2620-waihuxitong")
from test_ai import login
WH_BASE = "http://localhost:9997/api"

def call(method, path, token, body=None):
    data = None
    headers = {"X-Language": "zh_CN", "Authorization": "Bearer " + token}
    if body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json;charset=utf-8"
    req = urllib.request.Request(WH_BASE + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=60) as resp:
            return json.loads(resp.read().decode())
    except urllib.error.HTTPError as e:
        return {"code": e.code, "msg": e.read().decode()[:200]}

token = login("13572541181")["data"]["token"]
iso = {"startTime": "2026-11-19T16:00:00.000Z", "endTime": "2026-11-20T15:59:59.000Z"}

r = call("POST", "/wh/record/page", token, dict(iso, pageNum=1, pageSize=3))
print("[1] record/page 带 ISO 时间 ->", r.get("code"), "total =", (r.get("data") or {}).get("total"), "| 首条时间 =", (((r.get("data") or {}).get("records") or [{}])[0]).get("createTime"))

r = call("POST", "/wh/task/page", token, dict(iso, pageNum=1, pageSize=3))
print("[2] task/page 带 ISO 时间 ->", r.get("code"), "total =", (r.get("data") or {}).get("total"))

r = call("POST", "/wh/record/page", token, {"pageNum":1,"pageSize":2,"startTime":"2026-11-19 16:00:00"})
print("[3] record/page 带普通格式 ->", r.get("code"), "total =", (r.get("data") or {}).get("total"))

r = call("POST", "/wh/record/page", token, {"pageNum":1,"pageSize":2})
print("[4] record/page 无时间 ->", r.get("code"), "total =", (r.get("data") or {}).get("total"))
