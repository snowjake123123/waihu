import request from '@/utils/request'
import mode from '@/utils/module'

// 流程类型---------------------------------------
// 流程模型
// page列表
export function getPageFlowAPI(params) {
  return request({
    url: mode.module9 + '/v2/re/model',
    method: 'get',
    params
  })
}
// 保存
export function saveFlowAPI(data) {
  return request({
    url: mode.module9 + '/v2/re/model/save',
    method: 'post',
    data
  })
}
// 保存并部署
export function saveDeployFlowAPI(data) {
  return request({
    url: mode.module9 + '/v2/re/model/save_deploy',
    method: 'post',
    data
  })
}
// 部署
export function deployFlowAPI(id) {
  return request({
    url: mode.module9 + '/v2/re/model/deploy/' + id,
    method: 'post',
  })
}
// 取消部署
export function cancelDeployFlowAPI(id) {
  return request({
    url: mode.module9 + '/v2/re/model/cancel/' + id,
    method: 'post',
  })
}

// 删除
export function deleteFlowAPI(data) {
  return request({
    url: mode.module9 + '/v2/re/model',
    method: 'delete',
    data
  })
}
// 修改
export function updateFlowAPI(data) {
  return request({
    url: mode.module9 + '/v2/re/model',
    method: 'put',
    data
  })
}
// 详情
export function detailFlowAPI(id) {
  return request({
    url: mode.module9 + '/v2/re/model/' + id,
    method: 'get',
  })
}
// 获取拦截器
export function getInterceptorAPI(id) {
  return request({
    url: mode.module9 + '/v2/re/biz_event/interceptor/' + id,
    method: 'get',
  })
}
// 获取触发器
export function getTriggerAPI(id) {
  return request({
    url: mode.module9 + '/v2/re/biz_event/trigger/' + id,
    method: 'get',
  })
}
// 启用 禁用
export function enableOrDisableFlowAPI(data) {
  return request({
    url: mode.module9 + '/v2/re/model/switch',
    method: 'put',
    data
  })
}

// 流程预览
export function getBpmnPreviewAPI(id) {
  return request({
    url: mode.module9 + '/v1/execution/bpmn/' + id,
    method: 'post',
  })
}

// 获取单据id
export function getBpmnBillIdAPI(menuId) {
  return request({
    url: mode.module9 + '/v2/re/model/byBill/' + menuId,
    method: 'get',
  })
}


// 审核--------------------------------------------------------------------------------
// 审核通过
export function setApproveAgreeAPI(params) {
  return request({
    url: mode.module9 + '/v1/execution/agree',
    method: 'post',
    params
  })
}
// 审核驳回
export function setApproveRejectAPI(params) {
  return request({
    url: mode.module9 + '/v1/execution/reject',
    method: 'post',
    params
  })
}
// 反审核
export function setApproveRevokeAPI(params) {
  return request({
    url: mode.module9 + '/v1/execution/revoke',
    method: 'post',
    params
  })
}
// 获取当前用户审核权限
export function getUserApproveAuthAPI(params) {
  return request({
    url: mode.module9 + '/v1/execution/operation',
    method: 'post',
    params
  })
}
// 审核记录
export function getAuditRecordList(formId) {
  return request({
    url: mode.module9 + '/v1/execution/app_record/' + formId,
    method: 'post',
  })
}
// 已审核列表
export function getApprovedListAPI(data) {
  return request({
    url: mode.module9 + '/v1/execution/list/done',
    method: 'post',
    data
  })
}
// 未审核列表
export function getUnapprovedListAPI(data) {
  return request({
    url: mode.module9 + '/v1/execution/list/todo',
    method: 'post',
    data
  })
}
// 我的申请
export function getMyApplyListAPI(data) {
  return request({
    url: mode.module9 + '/v1/execution/list/my_apply',
    method: 'post',
    data
  })
}
// 催办
export function remindAPI(id) {
  return request({
    url: mode.module9 + '/v1/execution/remind/' + id,
    method: 'post',
  })
}

// 流程开关---------------------------------------

// 查询所有可配置审核流的单据
export function queryFlowSetList(moduleId) {
  return request({
    url: mode.module9 + `/re/config/list/${moduleId}`,
    method: 'post',
  })
}

// 流程设置开关
export function flowSetSwitchApi(params) {
  return request({
    url: mode.module9 + '/re/config/switch',
    method: 'post',
    params,
  })
}
// 单据树结构(用于审核流)
export function queryBillTreeToFlow() {
  return request({
    url: 'metadata/sys_bill/listForApprove',
    method: 'post',
  })
}
// 查询一级所有单据列表
export function getAllBillList(params) {
  return request({
    url: 'metadata/sys_bill/listAll',
    method: 'post',
    params
  })
}

// 分类变量设置--------------------------------------
// 新增
export function addValAPI(data) {
  return request({
    url: mode.module9 + '/v2/re/variable',
    method: 'post',
    data
  })
}
// 修改
export function updateValAPI(data) {
  return request({
    url: mode.module9 + '/v2/re/variable',
    method: 'put',
    data
  })
}
// 删除
export function deleteValAPI(data) {
  return request({
    url: mode.module9 + '/v2/re/variable',
    method: 'delete',
    data
  })
}
// 详情
export function detailValAPI(id) {
  return request({
    url: mode.module9 + '/v2/re/variable/detail/' + id,
    method: 'get',
  })
}
// 查询变量
export function getValListAPI(id, params) {
  return request({
    url: mode.module9 + '/v2/re/variable/' + id,
    method: 'get',
    params
  })
}
// 获取所有变量list
export function getAllValListAPI(id) {
  return request({
    url: mode.module9 + '/v2/re/variable/list/' + id,
    method: 'get',
  })
}
