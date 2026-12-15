# -*- coding: utf-8 -*-
"""AI 分析接入测试：ai-status / generate / summary 回退链路"""
import base64
import json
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


def encrypt_password(plain):
    raw = base64.b64decode(PUBLIC_KEY_B64)
    try:
        pub = serialization.load_der_private_key(raw, password=None).public_key()
    except Exception:
        pub = serialization.load_der_public_key(raw)
    return base64.b64encode(pub.encrypt(plain.encode(), padding.PKCS1v15())).decode()


def login(username, pwd='123456'):
    data = urllib.parse.urlencode({'username': username, 'password': encrypt_password(pwd)}).encode()
    req = urllib.request.Request(AUTH_BASE + '/login', data=data, method='POST')
    req.add_header('Content-Type', 'application/x-www-form-urlencoded')
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read().decode())


def call(method, path, token=None, body=None, timeout=120):
    url = BASE + path
    data = None
    headers = {'X-Language': 'zh_CN'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    if body is not None:
        data = json.dumps(body).encode()
        headers['Content-Type'] = 'application/json;charset=utf-8'
    req = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            return json.loads(resp.read().decode())
    except urllib.error.HTTPError as e:
        return {'code': e.code, 'msg': e.read().decode()[:500]}


def main():
    res = login('13572541181')
    token = res['data']['token']
    print('登录 code=%s userId=%s' % (res['code'], res['data'].get('userId')))

    status = call('GET', '/wh/analysis/ai-status', token)
    print('ai-status:', json.dumps(status.get('data'), ensure_ascii=False))

    page = call('POST', '/wh/record/page', token, {'pageNum': 1, 'pageSize': 5})
    records = (page.get('data') or {}).get('records') or []
    print('通话记录条数=%d' % len(records))
    if not records:
        print('没有通话记录，无法测试 generate')
        return
    record = records[0]
    record_id = record['id']
    print('测试记录 id=%s 号码=%s 时长=%s' % (record_id, record.get('calleePhone'), record.get('durationSec')))

    gen = call('POST', '/wh/analysis/generate/%s' % record_id, token, timeout=180)
    print('generate code=%s msg=%s' % (gen.get('code'), gen.get('msg')))
    data = gen.get('data') or {}
    if data:
        print('model=%s' % data.get('model'))
        print('summary=%s' % data.get('summary'))
        print('score=%s total=%s' % (json.dumps(data.get('score'), ensure_ascii=False), data.get('totalScore')))
        print('problems=%s' % json.dumps(data.get('problems'), ensure_ascii=False))
        print('attention=%s reason=%s' % (data.get('attention'), data.get('attentionReason')))
        print('followups=%s' % json.dumps(data.get('followups'), ensure_ascii=False))

    apage = call('POST', '/wh/analysis/page', token, {'pageNum': 1, 'pageSize': 10})
    rows = (apage.get('data') or {}).get('records') or []
    print('分析记录条数=%d' % len(rows))
    if rows:
        print('最新分析: status=%s scoreJson=%s' % (rows[0].get('status'), rows[0].get('scoreJson')))

    ppage = call('POST', '/wh/analysis/problem/page', token, {'pageNum': 1, 'pageSize': 10})
    prows = (ppage.get('data') or {}).get('records') or []
    print('问题库条数=%d' % len(prows))
    for r in prows[:3]:
        print('  问题: %s / %s / %s' % (r.get('content'), r.get('category'), r.get('priority')))

    tpage = call('POST', '/wh/analysis/attention/page', token, {'pageNum': 1, 'pageSize': 10})
    trows = (tpage.get('data') or {}).get('records') or []
    print('关注单条数=%d' % len(trows))
    for r in trows[:3]:
        print('  关注: total=%s status=%s conclusion=%s' % (r.get('totalScore'), r.get('status'), r.get('conclusion')))

    summ = call('POST', '/wh/record/%s/summary/generate' % record_id, token, timeout=180)
    print('summary/generate code=%s aiGenerated=%s' % (summ.get('code'), (summ.get('data') or {}).get('aiGenerated')))
    print('summaryText=%s' % ((summ.get('data') or {}).get('summaryText') or '')[:200])


if __name__ == '__main__':
    main()
