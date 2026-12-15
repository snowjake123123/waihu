# -*- coding: utf-8 -*-
"""外呼系统后端接口联调测试脚本"""
import base64
import json
import urllib.error
import urllib.parse
import urllib.request

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import padding

PUBLIC_KEY_B64 = (
    'MIICeAIBADANBgkqhkiG9w0BAQEFAASCAmIwggJeAgEAAoGBAJmPovcOU1HA59WHbC0TLHug2ZEqnafQAprk/4RSOt4'
    '8iIgV5QpbCQtX7OQ2VR+2BARF7NnxIT6vSsRxnt6jum+UhBuqAjMWpSigKtlhiGKR7qBMhd/LYBJ5Fd98FLuDpC4zv'
    '4VovvZJB5UbvNYUJiSWbmIP8kogDtGs+xQTg2P9AgMBAAECgYEAgVCBJtWsensdgCaDhU3RNubUcLfXfdrgZroTJsXsh'
    'vuo6hiuAVN6QVAw0Fmkw4iOx15vP3UczuHk75rS86AjPbzALDP2MG74ZE9TlrMAII2v0tOtql6GAjBom2WutfhVvKtXtG'
    'MtvhJIvEWSmSOXNDXo0ygYVpQoicl202yi6EECQQD/WpZa3XidXPIcQSI1sWhvR5MzF4BOJVSjPJ82BILrxZBNQRJIrshj'
    'nwJu6Jub2v8TSrV49ePGV5w0E3KW9UbxAkEAmfMcMD5wOQ1X1fAZHggL3D78ftVavjW+Eeo18THnUezoh9BKNWoCZSlFny'
    '7Oywavr7+oAKkM2wQosWLiOuTlzQJBALEKn4A0WTHRhVMtnYhYji3JFDeyLZUAsOPUXhZXnmXVPi0x1nlqJSlcz5UR1QGE'
    'HqHDhHpvERMtHvHEIgij2iECQGAG26tgFwIPR52jwRcRb8x24Wp/zLVesmtcSz9ioGZivvyQOOmucUYGg23ydX0Ac6/NfY'
    '7D48fthTB4fKK9ynUCQQCbdpjaQLbjRWHYT7aaOqsa0xe0Q5JrIFexX/eiOdNrUIrUNTRjQFVn0ZFw+asRcEBA9AIQeQ18q'
    'QB0nZF9kbFG'
)
BASE = 'http://localhost:9997/api'
AUTH_BASE = 'http://localhost:9999/api'

results = []


def encrypt_password(plain):
    raw = base64.b64decode(PUBLIC_KEY_B64)
    try:
        pub = serialization.load_der_private_key(raw, password=None).public_key()
    except Exception:
        pub = serialization.load_der_public_key(raw)
    return base64.b64encode(pub.encrypt(plain.encode(), padding.PKCS1v15())).decode()


def login(username='13636735322', pwd='123456'):
    data = urllib.parse.urlencode({'username': username, 'password': encrypt_password(pwd)}).encode()
    req = urllib.request.Request(AUTH_BASE + '/login', data=data, method='POST')
    req.add_header('Content-Type', 'application/x-www-form-urlencoded')
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read().decode())


def call(method, path, token=None, body=None, form=None, raw=False):
    url = BASE + path
    data = None
    headers = {'X-Language': 'zh_CN'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    if body is not None:
        data = json.dumps(body).encode()
        headers['Content-Type'] = 'application/json;charset=utf-8'
    if form is not None:
        data = urllib.parse.urlencode(form).encode()
        headers['Content-Type'] = 'application/x-www-form-urlencoded'
    req = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            content = resp.read()
            status = resp.status
    except urllib.error.HTTPError as e:
        content = e.read()
        status = e.code
    text = content.decode('utf-8', 'ignore') if not raw else content
    if raw:
        return {'status': status, 'bytes': len(content), 'preview': text[:300] if isinstance(text, str) else ''}
    try:
        return {'status': status, 'json': json.loads(text)}
    except Exception:
        return {'status': status, 'text': text[:500]}


def record(name, res, ok_expr=None):
    ok = res.get('status') == 200
    detail = ''
    if 'json' in res:
        j = res['json']
        code = j.get('code')
        ok = ok and code == 200
        detail = f"code={code} msg={j.get('msg')}"
        if j.get('data') is None:
            detail += ' data=null'
    results.append((name, 'PASS' if ok else 'FAIL', detail, res.get('status'), str(res)[:400]))
    print(f"[{'PASS' if ok else 'FAIL'}] {name} -> {detail} | http={res.get('status')}")
    if not ok:
        print('    ' + str(res)[:400])
    return ok


def main():
    r = login()
    token = r['data']['token']
    print('登录成功 token=', token[:12], 'userId=', r['data'].get('userId'), 'accountId=', r['data'].get('accountId'))
    print('=' * 90)

    # 1. 通话记录
    record('1.通话记录分页 /wh/record/page', call('POST', '/wh/record/page', token, {'pageNum': 1, 'pageSize': 10}))
    record('2.通话记录详情 /wh/record/detail/2001', call('GET', '/wh/record/detail/2001', token))
    record('3.录音播放 /wh/record/2001/recording', call('GET', '/wh/record/2001/recording', token))
    record('4.转写全文 /wh/record/2001/transcript', call('GET', '/wh/record/2001/transcript', token))
    record('5.保存期 /wh/record/2001/retention', call('GET', '/wh/record/2001/retention', token))
    record('6.生成小结 /wh/record/2001/summary/generate', call('POST', '/wh/record/2001/summary/generate', token, {}))
    record('7.写入跟进 /wh/record/2001/summary/writeFollowUp', call('POST', '/wh/record/2001/summary/writeFollowUp', token, {}))
    record('8.未建档识别 /wh/record/2003/recognize', call('POST', '/wh/record/2003/recognize', token, {}))
    record('9.认领 /wh/record/2003/claim', call('POST', '/wh/record/2003/claim', token, {'targetType': 'CUSTOMER', 'targetId': 3001}))
    record('10.忽略认领 /wh/record/2002/ignoreClaim', call('POST', '/wh/record/2002/ignoreClaim', token, {}))
    record('11.过期清理 /wh/record/purgeExpired', call('POST', '/wh/record/purgeExpired', token, {}))
    record('12.导出CSV /wh/record/export', call('POST', '/wh/record/export', token, {'pageNum': 1, 'pageSize': 100}, raw=True))
    record('12.1保存期档位设置 /wh/record/2001/retention/set',
           call('POST', '/wh/record/2001/retention/set', token, {'recordingMonths': 12, 'transcriptMonths': 72}))
    record('12.2按档案回溯 /wh/record/byArchive',
           call('POST', '/wh/record/byArchive', token, {'targetType': 'CUSTOMER', 'targetId': 3001}))
    record('12.3跟进草稿 /wh/record/2001/followupDraft',
           call('GET', '/wh/record/2001/followupDraft', token))
    record('12.4待建档清单 /wh/record/pendingArchive', call('GET', '/wh/record/pendingArchive', token))

    # 2. 呼叫控制
    record('13.发起外呼 /wh/call/start', call('POST', '/wh/call/start', token,
                                        {'calleePhone': '13900001234', 'calleeName': '接口测试客户',
                                         'targetCompany': '测试科技有限公司', 'targetType': 'OTHER'}))

    # 3. 电话授权
    record('14.授权统计 /wh/auth/statistics', call('GET', '/wh/auth/statistics', token))
    record('15.按部门统计 /wh/auth/statistics/byDept', call('GET', '/wh/auth/statistics/byDept', token))
    record('16.授权分页 /wh/auth/page', call('POST', '/wh/auth/page', token, {'pageNum': 1, 'pageSize': 10}))
    record('16.1当前人授权 /wh/auth/current', call('GET', '/wh/auth/current', token))

    # 4. 日小结
    record('17.日小结生成 /wh/summary/daily/generate', call('POST', '/wh/summary/daily/generate', token,
                                                    {'summaryDate': '2026-11-14'}))
    record('18.日小结分页 /wh/summary/daily/page', call('POST', '/wh/summary/daily/page', token, {'pageNum': 1, 'pageSize': 10}))

    # 5. CLI
    record('19.CLI元信息 /wh/cli/meta', call('GET', '/wh/cli/meta', token))
    record('20.CLI通话 /wh/cli/calls', call('GET', '/wh/cli/calls?limit=10', token))
    record('21.CLI转写 /wh/cli/transcripts', call('GET', '/wh/cli/transcripts?limit=10', token))
    record('22.CLI日小结 /wh/cli/daily-summaries', call('GET', '/wh/cli/daily-summaries?limit=10', token))

    # 6. 看板
    record('23.看板汇总 /wh/dashboard/summary', call('GET', '/wh/dashboard/summary', token))
    record('24.看板趋势 /wh/dashboard/trend', call('GET', '/wh/dashboard/trend', token))
    record('25.问题分类 /wh/dashboard/problem-category', call('GET', '/wh/dashboard/problem-category', token))
    record('25.1周报 /wh/dashboard/periodReport?period=WEEK',
           call('GET', '/wh/dashboard/periodReport?period=WEEK', token))
    record('25.2月报 /wh/dashboard/periodReport?period=MONTH',
           call('GET', '/wh/dashboard/periodReport?period=MONTH', token))

    # 7. 配置
    record('26.配置列表 /wh/config/list', call('GET', '/wh/config/list', token))
    record('27.配置保存 /wh/config/save', call('POST', '/wh/config/save', token,
                                        {'configKey': 'call.fee.per.minute', 'configValue': '0.15'}))

    # 8. 任务
    record('28.任务分页 /wh/task/page', call('POST', '/wh/task/page', token, {'pageNum': 1, 'pageSize': 10}))
    record('29.任务详情 /wh/task/detail/1001', call('GET', '/wh/task/detail/1001', token))
    record('30.任务名单 /wh/task/1001/customers', call('GET', '/wh/task/1001/customers', token))

    # 9. 分析
    record('31.分析分页 /wh/analysis/page', call('POST', '/wh/analysis/page', token, {'pageNum': 1, 'pageSize': 10}))
    record('32.问题分页 /wh/analysis/problem/page', call('POST', '/wh/analysis/problem/page', token, {'pageNum': 1, 'pageSize': 10}))
    record('33.关注单分页 /wh/analysis/attention/page', call('POST', '/wh/analysis/attention/page', token, {'pageNum': 1, 'pageSize': 10}))

    # 10. 回复/需求
    record('34.回复任务分页 /wh/reply/page', call('POST', '/wh/reply/page', token, {'pageNum': 1, 'pageSize': 10}))
    record('35.需求分页 /wh/requirement/page', call('POST', '/wh/requirement/page', token, {'pageNum': 1, 'pageSize': 10}))
    record('36.知识库分页 /wh/requirement/knowledge/page', call('POST', '/wh/requirement/knowledge/page', token, {'pageNum': 1, 'pageSize': 10}))

    # 11. 菜单/用户
    record('37.当前用户 /user/current/get', call('POST', '/user/current/get', token))
    record('38.我的菜单 /user/menu/userMenuList', call('GET', '/user/menu/userMenuList', token))
    record('39.按人统计 /wh/auth/statistics/byUser', call('GET', '/wh/auth/statistics/byUser', token))
    record('40.结束外呼 /wh/call/end', call('POST', '/wh/call/end/2121588360235040769', token, {'duration': 60}))
    record('41.外呼上下文 /wh/call/context', call('GET', '/wh/call/context/2121588360235040769', token))

    print('=' * 90)
    total = len(results)
    passed = sum(1 for x in results if x[1] == 'PASS')
    print(f'合计 {total} 项，通过 {passed} 项，失败 {total - passed} 项')
    with open('api_test_result.json', 'w', encoding='utf-8') as f:
        json.dump([{'name': n, 'result': r_, 'detail': d, 'http': h, 'raw': rw}
                   for n, r_, d, h, rw in results], f, ensure_ascii=False, indent=2)


if __name__ == '__main__':
    main()
