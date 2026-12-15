import request from '@/utils/request'

const PREFIX = '/wh/platform'

/** 下拉选项：线路商 / 计费模式 / 账单状态 */
export function getPlatformOptionsAPI() {
  return request({ url: PREFIX + '/options', method: 'get' })
}

/** 当前登录租户/组织生效的线路绑定 */
export function getPlatformCurrentAPI() {
  return request({ url: PREFIX + '/current', method: 'get' })
}

/** 平台概览（可传 startDate / endDate 按日期范围统计，不传则统计本月） */
export function getPlatformOverviewAPI(params) {
  return request({ url: PREFIX + '/overview', method: 'get', params })
}

/** 云账号分页 */
export function getPlatformAccountPageAPI(data) {
  return request({ url: PREFIX + '/account/page', method: 'post', data })
}
export function savePlatformAccountAPI(data) {
  return request({ url: PREFIX + '/account/save', method: 'post', data })
}
export function deletePlatformAccountAPI(id) {
  return request({ url: PREFIX + '/account/delete/' + id, method: 'post' })
}

/** 应用与坐席 */
export function getPlatformAppPageAPI(data) {
  return request({ url: PREFIX + '/app/page', method: 'post', data })
}
export function savePlatformAppAPI(data) {
  return request({ url: PREFIX + '/app/save', method: 'post', data })
}
export function deletePlatformAppAPI(id) {
  return request({ url: PREFIX + '/app/delete/' + id, method: 'post' })
}

/** 计费规则 */
export function getPlatformRulePageAPI(data) {
  return request({ url: PREFIX + '/rule/page', method: 'post', data })
}
export function savePlatformRuleAPI(data) {
  return request({ url: PREFIX + '/rule/save', method: 'post', data })
}
export function deletePlatformRuleAPI(id) {
  return request({ url: PREFIX + '/rule/delete/' + id, method: 'post' })
}

/** 用量流水 */
export function getPlatformUsagePageAPI(data) {
  return request({ url: PREFIX + '/usage/page', method: 'post', data })
}
export function backfillPlatformUsageAPI(data) {
  return request({ url: PREFIX + '/usage/backfill', method: 'post', data })
}

/** 账单 */
export function getPlatformInvoicePageAPI(data) {
  return request({ url: PREFIX + '/invoice/page', method: 'post', data })
}
export function generatePlatformInvoiceAPI(data) {
  return request({ url: PREFIX + '/invoice/generate', method: 'post', data })
}
export function payPlatformInvoiceAPI(id) {
  return request({ url: PREFIX + '/invoice/pay/' + id, method: 'post' })
}

/** 租户资金账户与欠费（余额 / 信用额度 / 欠费流水） */
export function getTenantAccountPageAPI(data) {
  return request({ url: PREFIX + '/tenant-account/page', method: 'post', data })
}
export function saveTenantAccountAPI(data) {
  return request({ url: PREFIX + '/tenant-account/save', method: 'post', data })
}
export function getArrearsPageAPI(data) {
  return request({ url: PREFIX + '/arrears/page', method: 'post', data })
}
