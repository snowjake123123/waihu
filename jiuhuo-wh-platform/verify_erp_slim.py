# -*- coding: utf-8 -*-
"""ERP 摘除后验证：selector 保留、wh 业务接口下线"""
import json, urllib.request

ERP = 'http://localhost:9999/api'

def request(url, token=None, body=None, method='GET'):
    data = None
    headers = {'X-Language': 'zh_CN'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    if body is not None:
        data = json.dumps(body).encode()
        headers['Content-Type'] = 'application/json;charset=utf-8'
    req = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=60) as resp:
            return resp.status, resp.read().decode()[:200]
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode()[:120]
    except Exception as e:
        return -1, str(e)[:120]

# 用独立服务登录脚本取 ERP 令牌（登录接口仍在 ERP）
import sys
sys.path.insert(0, r"D:\code\jiuhuo-wh-platform\scripts")
from test_ai import login
res = login('13572541181')
token = (res.get('data') or {}).get('token')
print("ERP 登录 ->", res.get('code'), "token =", (token or '')[:10] + "...")

cases = [
    ("GET", "/wh/selector/users", "主数据开放接口（保留）"),
    ("GET", "/wh/selector/depts", "主数据开放接口（保留）"),
    ("GET", "/wh/selector/archives?type=CUSTOMER", "主数据开放接口（保留）"),
    ("POST", "/wh/record/page", "旧业务接口（应 404）"),
    ("GET", "/wh/platform/overview", "旧平台接口（应 404）"),
    ("GET", "/wh/dashboard/summary", "旧看板接口（应 404）"),
]
for method, path, note in cases:
    body = {'pageNum': 1, 'pageSize': 2} if method == 'POST' else None
    st, txt = request(ERP + path, token, body, method)
    print("%-4s %-38s -> http=%-3s %-22s %s" % (method, path, st, note, txt[:110].replace("\n", " ")))
