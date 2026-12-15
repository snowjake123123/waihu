import request from '@/utils/request'

const PREFIX = '/wh/meta'

/** 租户下拉数据（来自 ERP 主数据） */
export function getTenantOptionsAPI(keyword) {
  return request({ url: PREFIX + '/tenants', method: 'get', params: { keyword: keyword || '' } })
}

/** 组织下拉数据，传 tenantId 只返回该租户下的组织 */
export function getOrgOptionsAPI(tenantId, keyword) {
  return request({ url: PREFIX + '/orgs', method: 'get', params: { tenantId: tenantId || '', keyword: keyword || '' } })
}
