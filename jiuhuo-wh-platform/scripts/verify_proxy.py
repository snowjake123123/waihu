# -*- coding: utf-8 -*-
"""ERP 重启后：外呼平台经 9997 转发取主数据"""
import json, sys
sys.path.insert(0, r"D:\code\jiuhuo-wh-platform\scripts")
from test_ai import login, call

token = login('13572541181')['data']['token']
for path in ['/wh/selector/users', '/wh/selector/depts', '/wh/selector/archives?type=CUSTOMER']:
    r = call('GET', path, token)
    data = r.get('data')
    print("%-40s -> code=%s 条数=%s" % (path, r.get('code'), len(data) if isinstance(data, list) else data))
