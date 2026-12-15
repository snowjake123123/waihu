import request from '@/utils/request'

// ===================== 服务订单（GGXM-4753） =====================
// 基础路径：/resource/serviceOrder（管理端，不走网关）

// 分页查询服务订单（一单多商品按多条明细行返回）
export function pageServiceOrder(data) {
  return request({
    url: '/resource/serviceOrder/page',
    method: 'post',
    data
  })
}

// 订单详情
export function getServiceOrderDetail(orderId) {
  return request({
    url: `/resource/serviceOrder/detail/${orderId}`,
    method: 'get'
  })
}

// 保存草稿（orderId 由服务端生成，返回新订单ID）
export function saveServiceOrderDraft(data) {
  return request({
    url: '/resource/serviceOrder/saveDraft',
    method: 'post',
    data
  })
}

// 修改草稿（orderId 必传，仅未完成可改，明细行整体重写）
export function updateServiceOrderDraft(data) {
  return request({
    url: '/resource/serviceOrder/updateDraft',
    method: 'post',
    data
  })
}

// 批量删除草稿（含任一已完成整批拦截）
export function deleteServiceOrderDrafts(data) {
  return request({
    url: '/resource/serviceOrder/deleteDrafts',
    method: 'post',
    data
  })
}

// 提交订单：草稿提交只传 { orderId }；直接提交传完整表单（不传 orderId）
export function submitServiceOrder(data) {
  return request({
    url: '/resource/serviceOrder/submit',
    method: 'post',
    data
  })
}

// 确认收款（已完成且未付款；0元单提交时即已付款）
export function serviceOrderPayConfirm(data) {
  return request({
    url: '/resource/serviceOrder/payConfirm',
    method: 'post',
    data
  })
}

// 商品下拉（body 可空=查全部启用商品；传 { serviceType } 按类型过滤）
export function getServiceProductList(data) {
  return request({
    url: '/resource/serviceOrder/product/list',
    method: 'post',
    data
  })
}

// 创建人筛选下拉（列表"创建人"动态筛选：订单实际创建人去重，按最近下单倒序）
export function listServiceOrderCreators() {
  return request({
    url: '/resource/serviceOrder/createUser/list',
    method: 'get'
  })
}

// 选择租户分页（含停用租户，前端置灰停用行）
export function pageServiceTenant(data) {
  return request({
    url: '/resource/serviceOrder/tenant/page',
    method: 'post',
    data
  })
}

// ===================== 我的订单（GGXM-4753 业务端，走网关 → system 服务） =====================
// 网关地址与管理端不同源，通过 VITE_APP_ERP_BASE_API 配置，未配置时回落到管理端地址
const ERP_BASE_URL = import.meta.env.VITE_APP_ERP_BASE_API

// 我的订单分页（仅本租户、仅已完成订单，按明细行展示）
export function pageMyOrder(data) {
  return request({
    url: '/system/myOrder/page',
    method: 'post',
    baseURL: ERP_BASE_URL || undefined,
    data
  })
}
