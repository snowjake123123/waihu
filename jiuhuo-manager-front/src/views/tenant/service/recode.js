/**
 * 服务订单（GGXM-4753）字典枚举
 * 字典值与接口文档 §1.5 保持一致，接口变更时同步更新
 */

// 租户状态：0 启用 / 1 停用
export const tenantStatusEnum = [
  { name: '启用', value: 0, type: 'success' },
  { name: '停用', value: 1, type: 'danger' },
]

// 订单状态：0 未完成 / 1 已完成（type 只支持 ''/success/info/danger/warning，'' 为默认蓝色）
export const orderStatusEnum = [
  { name: '未完成', value: 0, type: '' },
  { name: '已完成', value: 1, type: 'success' },
]

// 付款状态：0 未付款 / 1 已付款
export const payStatusEnum = [
  { name: '未付款', value: 0, type: '' },
  { name: '已付款', value: 1, type: 'success' },
]

// 服务类型：1 版本套餐 / 2 功能模块 / 3 资源增购
export const serviceTypeOptions = [
  { name: '版本套餐', value: 1 },
  { name: '功能模块', value: 2 },
  { name: '资源增购', value: 3 },
]

// 付款方式：1 对公转账 / 2 微信支付 / 3 支付宝 / 0 无
export const payTypeOptions = [
  { name: '无', value: 0 },
  { name: '对公转账', value: 1 },
  { name: '微信支付', value: 2 },
  { name: '支付宝', value: 3 },
]

// 行订单类型：1 增加 / 2 减少（三类商品行均可选减少）
export const orderTypeOptions = [
  { name: '增加', value: 1 },
  { name: '减少', value: 2 },
]

// 订单状态 -> 名称映射（编辑/详情展示用）
export const orderStatusMap = Object.fromEntries(orderStatusEnum.map(item => [item.value, item.name]))

// 服务类型 -> 名称映射（列表/详情展示用）
export const serviceTypeMap = Object.fromEntries(serviceTypeOptions.map(item => [item.value, item.name]))

// 付款方式 -> 名称映射（列表/详情展示用）
export const payMethodMap = Object.fromEntries(payTypeOptions.map(item => [item.value, item.name]))
