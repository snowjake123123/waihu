# -*- coding: utf-8 -*-
"""独立服务第二轮验证：用户信息透出 + ERP 主数据转发"""
import json, sys, urllib.request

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
print("ERP 登录成功 userId =", res["data"].get("userId"))

# 1) 当前用户信息（前端 Layout 顶栏依赖）
r = wh_call("GET", "/wh/auth/userinfo", token)
print("\n[1] /wh/auth/userinfo ->", json.dumps(r, ensure_ascii=False)[:400])

# 2) 员工下拉（转发 ERP）
r = wh_call("GET", "/wh/selector/users", token)
if isinstance(r.get("data"), list):
    print("[2] /wh/selector/users -> code", r["code"], "共", len(r["data"]), "条, 首条:", json.dumps(r["data"][0], ensure_ascii=False)[:200] if r["data"] else "空")
else:
    print("[2] /wh/selector/users ->", json.dumps(r, ensure_ascii=False)[:300])

# 3) 部门下拉
r = wh_call("GET", "/wh/selector/depts", token)
if isinstance(r.get("data"), list):
    print("[3] /wh/selector/depts -> code", r["code"], "共", len(r["data"]), "条")
else:
    print("[3] /wh/selector/depts ->", json.dumps(r, ensure_ascii=False)[:300])

# 4) 客户档案下拉
r = wh_call("GET", "/wh/selector/archives?type=CUSTOMER", token)
if isinstance(r.get("data"), list):
    print("[4] /wh/selector/archives -> code", r["code"], "共", len(r["data"]), "条, 首条:", json.dumps(r["data"][0], ensure_ascii=False)[:200] if r["data"] else "空")
else:
    print("[4] /wh/selector/archives ->", json.dumps(r, ensure_ascii=False)[:300])

# 5) 平台概览
r = wh_call("GET", "/wh/platform/overview", token)
print("[5] /wh/platform/overview ->", json.dumps(r, ensure_ascii=False)[:300])
