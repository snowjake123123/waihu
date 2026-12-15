# -*- coding: utf-8 -*-
"""定位 invoice/generate 对虚构租户出账失败的原因"""
import json, sys
sys.path.insert(0, "scripts")
import test_ai

TENANT_TEST = "2999999999999999999"
login = test_ai.login("13572541181")
token = login.get("data", {}).get("access_token") or login.get("data", {}).get("token") or login.get("data", {}).get("accessToken")
print("[登录]", login.get("code"), "token=", (token or "")[:16])

r = test_ai.call("POST", "/wh/platform/invoice/generate", token,
                 {"tenantId": TENANT_TEST, "orgId": "0", "period": "2026-11", "orgName": "自测租户"})
print("[出账响应]", json.dumps(r, ensure_ascii=False)[:700])

r2 = test_ai.call("POST", "/wh/platform/rule/page", token, {"pageNum": 1, "pageSize": 50})
page = r2.get("data") or {}
print("[规则总数]", page.get("total"))
for rec in (page.get("records") or []):
    print("   ", rec.get("id"), rec.get("ruleName"), "| tenant=", rec.get("tenantId"), "| mode=", rec.get("billingMode"), "| status=", rec.get("status"), "| from=", rec.get("effectiveFrom"))
