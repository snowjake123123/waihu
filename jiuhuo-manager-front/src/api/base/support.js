import http from '@/utils/request'
import mode from '@/utils/module'

// 单据list
export function codeBillList(data) {
  return http({
    url: mode.module1 + `/codeRuleModuleBill/list`,
    method: 'post',
    data
  })
}

// ---------------------------------------------------------api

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
    url: mode.module1 + '/auxiliary/page',
    method: 'post',
    data
  })
}

// 获取辅助资料详情
export function getDeatil(id) {
  return http({
    url: mode.module1 + `/auxiliary/${id}`,
    method: 'get',
  })
}

// 删除辅助资料
export function deleteApi(data) {
  return http({
    url: mode.module1 + '/auxiliary/delete',
    method: 'post',
    data
  })
}

// 启用  禁用
export function enableOrDisableCode(data) {
  return http({
    url: mode.module1 + `/auxiliary/enableOrDisable`,
    method: 'post',
    data
  })
}

// 币别-新增
export function insertCurrency(data) {
  return http({
    url: mode.module1 + `/auxiliary/insert/currency`,
    method: 'post',
    data
  })
}
// 币别-编辑
export function updateCurrency(data) {
  return http({
    url: mode.module1 + `/auxiliary/update/currency`,
    method: 'post',
    data
  })
}

// 港口-新增
export function insertPort(data) {
  return http({
    url: mode.module1 + `/auxiliary/insert/port`,
    method: 'post',
    data
  })
}
// 港口-编辑
export function updatePort(data) {
  return http({
    url: mode.module1 + `/auxiliary/update/port`,
    method: 'post',
    data
  })
}

// 客户来源-新增
export function insertSource(data) {
  return http({
    url: mode.module1 + `/auxiliary/insert/source`,
    method: 'post',
    data
  })
}
// 客户来源-编辑
export function updateSource(data) {
  return http({
    url: mode.module1 + `/auxiliary/update/source`,
    method: 'post',
    data
  })
}

// 附件类型-新增
export function insertSttachment(data) {
  return http({
    url: mode.module1 + `/auxiliary/insert/attachmentType`,
    method: 'post',
    data
  })
}
// 附件类型-编辑
export function updateAttachment(data) {
  return http({
    url: mode.module1 + `/auxiliary/update/attachmentType`,
    method: 'post',
    data
  })
}

// 税率-新增
export function insertTaxRate(data) {
  return http({
    url: mode.module1 + `/auxiliary/insert/taxRate`,
    method: 'post',
    data
  })
}
// 税率-编辑
export function updateTaxRate(data) {
  return http({
    url: mode.module1 + `/auxiliary/update/taxRate`,
    method: 'post',
    data
  })
}

// 通用-新增
export function insertcommon(data) {
  return http({
    url: mode.module1 + `/auxiliary/insert/common`,
    method: 'post',
    data
  })
}
// 通用-编辑
export function updatecommon(data) {
  return http({
    url: mode.module1 + `/auxiliary/update/common`,
    method: 'post',
    data
  })
}

// 通用-根据基础资料类型查询数据列表
export function getBaseDataListAPI(type) {
  const obj = {
    baseDataType: type,
    status: 0
  }
  return http({
    url: mode.module1 + `/baseData/list`,
    method: 'post',
    data: obj
  })
}
// 通用-根据辅助资料类型查询数据
export function getAssistListAPI(type, useGroup, followUp) {
  const obj = {
    auxiliaryType: type,
    useGroup,
    followUp,
    status: 0
  }
  return http({
    url: mode.module1 + `/auxiliary/list`,
    method: 'post',
    data: obj
  })
}
// 获取辅助资料详情
export function getDetailApi(id) {
  return http({
    url: mode.module1 + `/auxiliary/detail/${id}`,
    method: 'get',
  })
}

// 多参数-根据基础资料类型查询数据列表
export function getBaseDataListExtendAPI(type, collect) {
  const obj = {
    baseDataType: type,
    status: 0,
    ...collect,
  }
  return http({
    url: mode.module1 + `/baseData/list`,
    method: 'post',
    data: obj
  })
}

// 获取单据类型枚举
export function billTypeApi() {
  return http({
    url: mode.module1 + `/auxiliary/get/bill/type`,
    method: 'post',
  })
}
