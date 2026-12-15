# -*- coding: utf-8 -*-
import json, sys, urllib.request
sys.path.insert(0, "scripts")
from test_ai import login, AUTH_BASE

def fetch(url, token=None):
    h = {"Accept": "application/json"}
    if token:
        h["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, headers=h)
    with urllib.request.urlopen(req, timeout=25) as r:
        return json.loads(r.read().decode("utf-8"))

r = login("13572541181")
tok = r.get("data", {}).get("access_token") if isinstance(r.get("data"), dict) else None
if not tok:
    data = r.get("data") or {}
    for k in ("token", "accessToken"):
        if data.get(k):
            tok = data[k]
print("登录:", r.get("code"), "token:", (tok[:20] + "...") if tok else None)

print("\n=== ERP /wh/selector/tenants ===")
x = fetch(AUTH_BASE + "/wh/selector/tenants", tok)
print("code:", x.get("code"), "count:", len(x.get("data") or []))
for t in (x.get("data") or [])[:8]:
    print("  ", t.get("tenantId"), "|", t.get("tenantName"), "|", t.get("tenantCode"))

print("\n=== ERP /wh/selector/orgs (tenantId=2111983603636174848) ===")
x = fetch(AUTH_BASE + "/wh/selector/orgs?tenantId=2111983603636174848", tok)
print("code:", x.get("code"), "count:", len(x.get("data") or []))
for o in (x.get("data") or [])[:8]:
    print("  ", o.get("orgId"), "|", o.get("orgName"), "| parent=", o.get("parentId"))

print("\n=== 外呼 /wh/meta/tenants ===")
x = fetch("http://localhost:9997/api/wh/meta/tenants", tok)
print("code:", x.get("code"), "count:", len(x.get("data") or []))
for t in (x.get("data") or [])[:8]:
    print("  ", t.get("tenantId"), "|", t.get("tenantName"))

print("\n=== 外呼 /wh/meta/orgs ===")
x = fetch("http://localhost:9997/api/wh/meta/orgs?tenantId=2111983603636174848", tok)
print("code:", x.get("code"), "count:", len(x.get("data") or []))
for o in (x.get("data") or [])[:8]:
    print("  ", o.get("orgId"), "|", o.get("orgName"))
