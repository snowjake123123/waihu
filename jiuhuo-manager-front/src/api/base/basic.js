import http from '@/utils/request'
import mode from '@/utils/module'

// 模块 侧边栏
export function codeModuleList(data) {
  return http({
    url: mode.module1 + `/auxiliaryType/list`,
    method: 'post',
    data
  })
}

// 分页列表
export function listCode(data) {
  return http({
    url: mode.module1 + '/baseData/page',
    method: 'post',
    data
  })
}

// 获取基础资料详情
export function getDetailApi(id) {
  return http({
    url: mode.module1 + `/baseData/detail/${id}`,
    method: 'get',
  })
}

// 删除基础资料
export function deleteApi(data) {
  return http({
    url: mode.module1 + '/baseData/delete',
    method: 'post',
    data
  })
}

// 启用  禁用
export function enableOrDisableCode(data) {
  return http({
    url: mode.module1 + `/baseData/enableOrDisable`,
    method: 'post',
    data
  })
}

// ----------------------------------------------------------------------------------------

// 币别-新增
export function insertCurrency(data) {
  return http({
    url: mode.module1 + `/baseData/insert/currency`,
    method: 'post',
    data
  })
}
// 币别-编辑
export function updateCurrency(data) {
  return http({
    url: mode.module1 + `/baseData/update/currency`,
    method: 'post',
    data
  })
}

// 港口-新增
export function insertPort(data) {
  return http({
    url: mode.module1 + `/baseData/insert/port`,
    method: 'post',
    data
  })
}
// 港口-编辑
export function updatePort(data) {
  return http({
    url: mode.module1 + `/baseData/update/port`,
    method: 'post',
    data
  })
}

// 税率-新增
export function insertTaxRate(data) {
  return http({
    url: mode.module1 + `/baseData/insert/taxRate`,
    method: 'post',
    data
  })
}
// 税率-编辑
export function updateTaxRate(data) {
  return http({
    url: mode.module1 + `/baseData/update/taxRate`,
    method: 'post',
    data
  })
}

// 通用-新增
export function insertcommon(data) {
  return http({
    url: mode.module1 + `/baseData/insert/common`,
    method: 'post',
    data
  })
}
// 通用-编辑
export function updatecommon(data) {
  return http({
    url: mode.module1 + `/baseData/update/common`,
    method: 'post',
    data
  })
}
// 数据排序
export function setSortApi(data) {
  return http({
    url: mode.module1 + `/common/sort`,
    method: 'post',
    data
  })
}

