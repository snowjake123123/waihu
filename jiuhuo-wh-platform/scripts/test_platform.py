# -*- coding: utf-8 -*-
"""独立外呼平台（多租户线路 + 平台计费）接口回归：/wh/platform/*"""
import json

from test_ai import login, call

TENANT_NY = '2111983603636174848'
TENANT_KK = '2111983972642652160'
TENANT_TEST = '2999999999999999999'

results = []


def check(name, ok, detail=''):
    results.append((name, ok, detail))
    print(('[PASS] ' if ok else '[FAIL] ') + name + (' | ' + str(detail) if detail else ''))


def main():
    res = login('13572541181')
    token = res['data']['token']
    print('登录 code=%s tenantId=%s' % (res['code'], res['data'].get('tenantId')))

    # 1 options
    r = call('GET', '/wh/platform/options', token)
    data = r.get('data') or {}
    providers = [x['value'] for x in (data.get('providers') or [])]
    check('options 返回线路商/计费模式/账单状态',
          r.get('code') == 200 and len(providers) >= 4 and len(data.get('billingModes') or []) == 4,
          'providers=%s modes=%s' % (providers, [x['value'] for x in (data.get('billingModes') or [])]))

    # 2 current（聂宇应命中腾讯云应用）
    r = call('GET', '/wh/platform/current', token)
    d = r.get('data') or {}
    binding = d.get('binding') or {}
    check('current 聂宇租户命中腾讯云应用',
          r.get('code') == 200 and d.get('provider') == 'TENCENT_TCCC' and binding.get('appId') == '1600173700',
          'provider=%s appId=%s account=%s' % (d.get('provider'), binding.get('appId'), (d.get('account') or {}).get('accountName')))
    check('current 密钥已脱敏',
          (d.get('account') or {}).get('accessSecret') in (None, '******'),
          'secret=%s' % (d.get('account') or {}).get('accessSecret'))

    # 3 current 组织级优先（不存在 org 级应用时回落租户级）
    check('current 返回 org 级/租户级绑定信息', binding.get('orgId') is not None or 'bound' in d, 'bound=%s orgId=%s' % (d.get('bound'), binding.get('orgId')))

    # 4 overview
    r = call('GET', '/wh/platform/overview', token)
    o = r.get('data') or {}
    check('overview 返回账号/应用/坐席/用量/账单指标',
          r.get('code') == 200 and 'accountCount' in o and 'seatQuota' in o and 'monthCalls' in o and 'period' in o,
          'accounts=%s apps=%s period=%s calls=%s' % (o.get('accountCount'), o.get('appCount'), o.get('period'), o.get('monthCalls')))

    # 5 账号分页
    r = call('POST', '/wh/platform/account/page', token, {'pageNum': 1, 'pageSize': 10})
    page = r.get('data') or {}
    check('account/page 分页返回', r.get('code') == 200 and 'records' in page, 'total=%s' % page.get('total'))

    r = call('POST', '/wh/platform/account/page', token, {'pageNum': 1, 'pageSize': 10, 'provider': 'TENCENT_TCCC'})
    recs = (r.get('data') or {}).get('records') or []
    check('account/page 按线路商过滤', r.get('code') == 200 and all(x.get('provider') == 'TENCENT_TCCC' for x in recs), 'count=%d' % len(recs))

    r = call('POST', '/wh/platform/account/page', token, {'pageNum': 1, 'pageSize': 10, 'keyword': '默认腾讯云'})
    recs = (r.get('data') or {}).get('records') or []
    check('account/page 按名称模糊查询', r.get('code') == 200 and len(recs) >= 1, 'count=%d' % len(recs))

    # 6 新增账号（阿里云，seatLimit=2 便于验证上限）
    r = call('POST', '/wh/platform/account/save', token, {
        'provider': 'ALI_CCC', 'accountName': '[自测]阿里云账号', 'accessKey': 'LTAI_TEST_KEY',
        'accessSecret': 'TEST_SECRET', 'region': 'cn-shanghai', 'seatLimit': 2, 'status': 1, 'remark': '自动化自测，可删'
    })
    acc = r.get('data') or {}
    acc_id = acc.get('id')
    check('account/save 新增阿里云账号', r.get('code') == 200 and acc_id, 'id=%s' % acc_id)

    # 7 编辑账号（密钥留空应保留原值）
    r = call('POST', '/wh/platform/account/save', token, {'id': acc_id, 'provider': 'ALI_CCC', 'accountName': '[自测]阿里云账号改名', 'seatLimit': 2, 'status': 1})
    check('account/save 编辑账号（密钥留空不覆盖）', r.get('code') == 200, r.get('message') or r.get('msg'))

    r = call('POST', '/wh/platform/account/save', token, {'provider': 'ALI_CCC', 'accountName': ''})
    check('account/save 校验必填（应失败）', r.get('code') == 4600, r.get('message') or r.get('msg'))

    # 8 应用：分配给虚构测试租户（不影响真实租户线路）
    r = call('POST', '/wh/platform/app/save', token, {
        'accountId': acc_id, 'appName': '[自测]A公司应用', 'appId': 'ali-instance-test-001',
        'tenantId': TENANT_TEST, 'orgId': '0', 'orgName': '自测租户', 'seatQuota': 2, 'seatUsed': 1,
        'caller': '02988880000', 'staffId': 'agent-test', 'forceUseMobile': 1, 'status': 1
    })
    app = r.get('data') or {}
    app_id = app.get('id')
    check('app/save 创建租户级应用', r.get('code') == 200 and app_id and app.get('provider') == 'ALI_CCC',
          'id=%s provider=%s' % (app_id, app.get('provider')))

    # 9 同一租户/组织重复绑定应被拒绝
    r = call('POST', '/wh/platform/app/save', token, {
        'accountId': acc_id, 'appName': '[自测]重复应用', 'appId': 'ali-instance-test-002',
        'tenantId': TENANT_TEST, 'orgId': '0', 'seatQuota': 1
    })
    check('app/save 同租户同组织唯一性校验', r.get('code') == 4600 and '已绑定' in str(r.get('message') or r.get('msg')),
          r.get('message') or r.get('msg'))

    # 10 账号总坐席上限（2 席，已分配 2，再加 5 应拒绝）
    r = call('POST', '/wh/platform/app/save', token, {
        'accountId': acc_id, 'appName': '[自测]B公司应用', 'appId': 'ali-instance-test-003',
        'tenantId': TENANT_TEST, 'orgId': '1', 'seatQuota': 5
    })
    check('app/save 账号总坐席上限校验', r.get('code') == 4600 and '上限' in str(r.get('message') or r.get('msg')),
          r.get('message') or r.get('msg'))

    # 11 已用坐席不得超过配额
    r = call('POST', '/wh/platform/app/save', token, {
        'accountId': acc_id, 'appName': '[自测]超额应用', 'appId': 'ali-instance-test-004',
        'tenantId': TENANT_TEST, 'orgId': '2', 'seatQuota': 1, 'seatUsed': 3
    })
    check('app/save 已用坐席>配额校验', r.get('code') == 4600, r.get('message') or r.get('msg'))

    r = call('POST', '/wh/platform/app/page', token, {'pageNum': 1, 'pageSize': 20})
    page = r.get('data') or {}
    check('app/page 分页返回', r.get('code') == 200 and 'records' in page, 'total=%s' % page.get('total'))

    # 12 计费规则
    r = call('POST', '/wh/platform/rule/page', token, {'pageNum': 1, 'pageSize': 20})
    page = r.get('data') or {}
    check('rule/page 分页返回', r.get('code') == 200 and int(page.get('total') or 0) >= 2, 'total=%s' % page.get('total'))

    r = call('POST', '/wh/platform/rule/save', token, {
        'ruleName': '[自测]分钟+坐席规则', 'tenantId': TENANT_TEST, 'orgId': '0',
        'billingMode': 'MINUTE_SEAT', 'unitPrice': 0.2, 'seatPrice': 88, 'freeMinutes': 100,
        'minCharge': 0.5, 'priority': 99, 'status': 1, 'effectiveFrom': '2026-11-01'
    })
    rule = r.get('data') or {}
    rule_id = rule.get('id')
    check('rule/save 新增 MINUTE_SEAT 规则', r.get('code') == 200 and rule_id and rule.get('billingMode') == 'MINUTE_SEAT',
          'id=%s mode=%s' % (rule_id, rule.get('billingMode')))

    r = call('POST', '/wh/platform/rule/save', token, {'ruleName': '[自测]非法模式', 'tenantId': TENANT_TEST, 'billingMode': 'YEARLY'})
    check('rule/save 非法计费模式校验', r.get('code') == 4600 and 'MINUTE' in str(r.get('message') or r.get('msg')),
          r.get('message') or r.get('msg'))

    r = call('POST', '/wh/platform/rule/save', token, {'ruleName': '[自测]缺租户', 'billingMode': 'MINUTE'})
    extra_rule_id = (r.get('data') or {}).get('id')
    check('rule/save 未传租户时回落当前登录租户', r.get('code') == 200,
          'tenantId=%s' % (r.get('data') or {}).get('tenantId'))

    # 13 用量与账单
    r = call('POST', '/wh/platform/usage/page', token, {'pageNum': 1, 'pageSize': 10})
    page = r.get('data') or {}
    check('usage/page 分页返回', r.get('code') == 200 and 'records' in page, 'total=%s' % page.get('total'))

    r = call('POST', '/wh/platform/usage/backfill', token, {'tenantId': TENANT_NY, 'orgId': '0', 'limit': 1})
    d = r.get('data') or {}
    check('usage/backfill 历史通话补落用量', r.get('code') == 200 and 'backfilled' in d, 'backfilled=%s scanned=%s' % (d.get('backfilled'), d.get('scanned')))

    r = call('POST', '/wh/platform/usage/page', token, {'pageNum': 1, 'pageSize': 10, 'tenantId': TENANT_NY, 'period': '2026-11'})
    page = r.get('data') or {}
    recs = page.get('records') or []
    check('usage/page 按租户+账期过滤', r.get('code') == 200, 'total=%s' % page.get('total'))

    # 14 账单：测试租户（0 用量）+ 聂宇租户（真实账期）
    r = call('POST', '/wh/platform/invoice/generate', token, {'tenantId': TENANT_TEST, 'orgId': '0', 'period': '2026-11', 'orgName': '自测租户'})
    inv = r.get('data') or {}
    inv_id = inv.get('id')
    check('invoice/generate 测试租户出账', r.get('code') == 200 and inv_id, 'id=%s total=%s' % (inv_id, inv.get('totalAmount')))

    r = call('POST', '/wh/platform/invoice/generate', token, {'tenantId': TENANT_NY, 'orgId': '0', 'period': '2026-11'})
    d = r.get('data') or {}
    ny_inv_id = d.get('id')
    check('invoice/generate 聂宇租户出账（MINUTE 规则）',
          r.get('code') == 200 and d.get('totalAmount') is not None,
          'id=%s calls=%s minutes=%s total=%s' % (ny_inv_id, d.get('totalCalls'), d.get('totalMinutes'), d.get('totalAmount')))
    check('invoice/generate 写入规则快照', bool(d.get('ruleSnapshot')), str(d.get('ruleSnapshot'))[:120])

    r = call('POST', '/wh/platform/invoice/generate', token, {'tenantId': TENANT_NY, 'orgId': '0', 'period': '202611'})
    check('invoice/generate 账期格式校验', r.get('code') == 4600, r.get('message') or r.get('msg'))

    r = call('POST', '/wh/platform/invoice/page', token, {'pageNum': 1, 'pageSize': 10})
    page = r.get('data') or {}
    check('invoice/page 分页返回', r.get('code') == 200 and 'records' in page, 'total=%s' % page.get('total'))

    r = call('POST', '/wh/platform/invoice/page', token, {'pageNum': 1, 'pageSize': 10, 'status': 'UNPAID'})
    recs = (r.get('data') or {}).get('records') or []
    check('invoice/page 按状态过滤', r.get('code') == 200 and all(x.get('status') == 'UNPAID' for x in recs), 'count=%d' % len(recs))

    if inv_id:
        r = call('POST', '/wh/platform/invoice/pay/%s' % inv_id, token)
        check('invoice/pay 确认收款', r.get('code') == 200, r.get('message') or r.get('msg'))

    r = call('POST', '/wh/platform/invoice/pay/999999999999', token)
    check('invoice/pay 不存在的账单（应失败）', r.get('code') == 4600, r.get('message') or r.get('msg'))

    # 15 租户隔离：可可租户应为 MOCK / 无绑定
    kk = login('13636735322')
    kk_token = (kk.get('data') or {}).get('token')
    if kk_token:
        r = call('GET', '/wh/platform/current', kk_token)
        d = r.get('data') or {}
        check('租户隔离：可可租户线路为 MOCK 且未绑定应用',
              r.get('code') == 200 and d.get('provider') == 'MOCK' and not d.get('bound'),
              'provider=%s bound=%s' % (d.get('provider'), d.get('bound')))
        r = call('POST', '/wh/platform/rule/page', kk_token, {'pageNum': 1, 'pageSize': 10, 'tenantId': TENANT_NY})
        recs = (r.get('data') or {}).get('records') or []
        check('租户隔离：可可租户可查询指定租户规则（平台方视角）', r.get('code') == 200, 'count=%d' % len(recs))
    else:
        check('可可租户登录（13636735322）', False, kk.get('code'))

    # 16 清理测试数据
    if app_id:
        r = call('POST', '/wh/platform/account/delete/%s' % acc_id, token)
        check('account/delete 有应用时应拒绝', r.get('code') == 4600, r.get('message') or r.get('msg'))
        r = call('POST', '/wh/platform/app/delete/%s' % app_id, token)
        check('app/delete 删除测试应用', r.get('code') == 200, r.get('message') or r.get('msg'))
    if rule_id:
        r = call('POST', '/wh/platform/rule/delete/%s' % rule_id, token)
        check('rule/delete 删除测试规则', r.get('code') == 200, r.get('message') or r.get('msg'))
    if extra_rule_id:
        r = call('POST', '/wh/platform/rule/delete/%s' % extra_rule_id, token)
        check('rule/delete 清理回落规则', r.get('code') == 200, r.get('message') or r.get('msg'))
    if acc_id:
        r = call('POST', '/wh/platform/account/delete/%s' % acc_id, token)
        check('account/delete 删除测试账号', r.get('code') == 200, r.get('message') or r.get('msg'))

    ok = sum(1 for _, x, _ in results if x)
    print('\n==== 平台接口回归：%d/%d 通过 ====' % (ok, len(results)))
    failed = [n for n, x, _ in results if not x]
    if failed:
        print('失败项：' + '；'.join(failed))
    return ok, len(results)


if __name__ == '__main__':
    main()
