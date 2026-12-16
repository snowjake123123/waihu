import request from '@/utils/request'

const TENANT = '/wh/tenant'
const PLATFORM = '/wh/platform'

// ==================== 企业端：账户与流水 ====================
export function getTenantAccountAPI() {
  return request({ url: TENANT + '/account', method: 'get' })
}
export function getTenantFlowPageAPI(data) {
  return request({ url: TENANT + '/account/flow/page', method: 'post', data })
}
export function getTenantRechargePageAPI(data) {
  return request({ url: TENANT + '/recharge/page', method: 'post', data })
}

// ==================== 企业端：账单与开票 ====================
export function getTenantInvoiceDetailAPI(id) {
  return request({ url: TENANT + '/invoice/' + id, method: 'get' })
}
export function payTenantInvoiceAPI(id) {
  return request({ url: TENANT + '/invoice/' + id + '/pay', method: 'post' })
}
export function applyTenantInvoiceAPI(data) {
  return request({ url: TENANT + '/invoice/apply', method: 'post', data })
}
export function getTenantInvoiceApplyPageAPI(data) {
  return request({ url: TENANT + '/invoice/apply/page', method: 'post', data })
}
export function cancelTenantInvoiceApplyAPI(id) {
  return request({ url: TENANT + '/invoice/apply/cancel', method: 'post', data: { id } })
}

// ==================== 平台端：充值 ====================
export function getPlatformRechargePageAPI(data) {
  return request({ url: PLATFORM + '/recharge/page', method: 'post', data })
}
export function savePlatformRechargeAPI(data) {
  return request({ url: PLATFORM + '/recharge/save', method: 'post', data })
}
export function confirmPlatformRechargeAPI(id, data) {
  return request({ url: PLATFORM + '/recharge/confirm', method: 'post', data: Object.assign({ id }, data || {}) })
}
export function cancelPlatformRechargeAPI(id) {
  return request({ url: PLATFORM + '/recharge/cancel', method: 'post', data: { id } })
}
export function refundPlatformRechargeAPI(id, data) {
  return request({ url: PLATFORM + '/recharge/refund', method: 'post', data: Object.assign({ id }, data || {}) })
}

// ==================== 平台端：账单 ====================
export function getPlatformAccountDetailAPI(tenantId) {
  return request({ url: PLATFORM + '/account/' + tenantId, method: 'get' })
}
export function getPlatformInvoiceDetailAPI(id) {
  return request({ url: PLATFORM + '/invoice/' + id, method: 'get' })
}
export function recalculatePlatformInvoiceAPI(id) {
  return request({ url: PLATFORM + '/invoice/recalculate/' + id, method: 'post' })
}
export function voidPlatformInvoiceAPI(id) {
  return request({ url: PLATFORM + '/invoice/' + id + '/void', method: 'post' })
}
export function getPlatformInvoiceProfitAPI(id) {
  return request({ url: PLATFORM + '/invoice/' + id + '/profit', method: 'get' })
}

// ==================== 平台端：开票管理 ====================
export function getPlatformInvoiceApplyPageAPI(data) {
  return request({ url: PLATFORM + '/invoice/apply/page', method: 'post', data })
}
export function auditPlatformInvoiceApplyAPI(data) {
  return request({ url: PLATFORM + '/invoice/apply/audit', method: 'post', data })
}
export function issuePlatformInvoiceApplyAPI(data) {
  return request({ url: PLATFORM + '/invoice/apply/issue', method: 'post', data })
}

// ==================== 平台端：对账 ====================
export function runPlatformReconcileAPI(data) {
  return request({ url: PLATFORM + '/reconcile/run', method: 'post', data })
}
export function getPlatformReconcilePageAPI(data) {
  return request({ url: PLATFORM + '/reconcile/page', method: 'post', data })
}
export function getPlatformReconcileDetailAPI(id) {
  return request({ url: PLATFORM + '/reconcile/' + id, method: 'get' })
}
