import request from '@/utils/request'

// 邮件营销分页列表
export function tenantQuotaPageApi(data) {
  return request({
    url: '/resource/tenantEmailMarketingQuota/page',
    method: 'post',
    data,
  })
}

// 邮件营销余量明细
export function logsTenantQuotaApi(data) {
  return request({
    url: '/resource/tenantEmailMarketingQuota/logs',
    method: 'post',
    data,
  })
}

// 邮件营销余量变更
export function quantityChangeApi(data) {
  return request({
    url: '/resource/tenantEmailMarketingQuota/quantityChange',
    method: 'post',
    data,
  })
}

