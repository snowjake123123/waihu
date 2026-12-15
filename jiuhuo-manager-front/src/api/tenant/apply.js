import http from '@/utils/request'

// 查询分页列表
export function queryApplyPageApi(data) {
  return http({
    url: '/trial/apply/page',
    method: 'post',
    data
  })
}

// 审核
export function applyAuditApi(data) {
  return http({
    url: '/trial/apply/audit',
    method: 'post',
    data
  })
}
