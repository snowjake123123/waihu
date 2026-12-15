import http from '@/utils/request'
import mode from '@/utils/module'

// 银行账号分页列表
export function listCode(data) {
  return http({
    url: mode.module1 + '/codeRule/page',
    method: 'post',
    data,
  })
}
// 系统单据-编码规则-查询模块下的一级单据列表
export function getCodeRuleWithUseFlag(params) {
  return http({
    url: mode.module1 + '/codeRule/listForCodeRuleWithUseFlag',
    method: 'post',
    params
  })
}
// 单据树结构(用于编码规则)
export function queryBillTreeToCode() {
  return http({
    url: mode.module1 + '/codeRule/listForCodeRule',
    method: 'post',
  })
}
// 新增编码规则
export function addCode(data) {
  return http({
    url: mode.module1 + '/codeRule/insert',
    method: 'post',
    data
  })
}

// 修改编码规则
export function updateCode(data) {
  return http({
    url: mode.module1 + '/codeRule/update',
    method: 'post',
    data
  })
}

// 删除编码规则
export function delCode(data) {
  return http({
    url: mode.module1 + '/codeRule/delete',
    method: 'post',
    data
  })
}

// 编码规则详情
export function getCodeDeatil(codeId) {
  return http({
    url: mode.module1 + `/codeRule/${codeId}`,
    method: 'get',
  })
}

// 启用  禁用
export function enableOrDisableCode(data) {
  return http({
    url: mode.module1 + `/codeRule/enableOrDisable`,
    method: 'post',
    data
  })
}

// 单据list
export function codeBillList(data) {
  return http({
    url: mode.module1 + `/codeRuleModuleBill/list`,
    method: 'post',
    data
  })
}
