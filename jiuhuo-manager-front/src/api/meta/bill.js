import request from '@/utils/request'

// 分页查询单据列表
export function queryBillPage(data) {
  return request({
    url: '/metadata/sys_bill/page',
    method: 'post',
    data
  })
}

// 模块-单据树结构(用于打印模板数据源)
export function queryBillPrintTree() {
  return request({
    url: '/metadata/sys_bill/print',
    method: 'get',
  })
}

// 新增/修改单据
export function addUpdateBill(data) {
  return request({
    url: '/metadata/sys_bill/save',
    method: 'post',
    data
  })
}

// 删除单据
export function deleteBill(data) {
  return request({
    url: '/metadata/sys_bill/delete',
    method: 'post',
    data
  })
}

// 查询模块配置列表
export function queryModuleConfigList(billId) {
  return request({
    url: `/metadata/sys_bill/module/list/${billId}`,
    method: 'post'
  })
}

// 保存模块配置
export function saveModuleConfig(data) {
  return request({
    url: '/metadata/sys_bill/module/save',
    method: 'post',
    data
  })
}

// 查询字段配置列表
export function queryFieldConfigList(billId) {
  return request({
    url: `/metadata/sys_bill/field/list/${billId}`,
    method: 'post'
  })
}

// 保存字段配置
export function saveFieldConfig(data) {
  return request({
    url: '/metadata/sys_bill/field/save',
    method: 'post',
    data
  })
}

// 查询一级单据列表
export function getFirstBillList(params) {
  return request({
    url: '/metadata/sys_bill/list',
    method: 'post',
    params
  })
}
