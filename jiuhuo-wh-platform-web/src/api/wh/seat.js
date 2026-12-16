import request from '@/utils/request'

const PREFIX = '/wh'

// ==================== 企业端坐席档案 ====================
export function getWhSeatPageAPI(data) {
  return request({ url: PREFIX + '/tenant/seat/page', method: 'post', data })
}
export function getWhSeatDetailAPI(id) {
  return request({ url: PREFIX + '/tenant/seat/' + id, method: 'get' })
}
export function saveWhSeatAPI(data) {
  return request({ url: PREFIX + '/tenant/seat/save', method: 'post', data })
}
export function updateWhSeatAPI(data) {
  return request({ url: PREFIX + '/tenant/seat/update', method: 'post', data })
}
export function changeWhSeatStatusAPI(id, status) {
  return request({ url: PREFIX + '/tenant/seat/status', method: 'post', data: { id, status } })
}
export function deleteWhSeatAPI(id) {
  return request({ url: PREFIX + '/tenant/seat/delete', method: 'post', data: { id } })
}
export function changeWhSeatNoAPI(id, seatNo) {
  return request({ url: PREFIX + '/tenant/seat/changeNo', method: 'post', data: { id, seatNo } })
}

// ==================== 技能组 ====================
export function getWhSeatSkillPageAPI(data) {
  return request({ url: PREFIX + '/tenant/seat/skill/page', method: 'post', data })
}
export function saveWhSeatSkillAPI(data) {
  return request({ url: PREFIX + '/tenant/seat/skill/save', method: 'post', data })
}
export function deleteWhSeatSkillAPI(id) {
  return request({ url: PREFIX + '/tenant/seat/skill/delete', method: 'post', data: { id } })
}
export function bindWhSeatSkillAPI(data) {
  return request({ url: PREFIX + '/tenant/seat/skill/bind', method: 'post', data })
}

// ==================== 状态看板 / 工时 ====================
export function getWhSeatStatePageAPI(data) {
  return request({ url: PREFIX + '/tenant/seat/state/page', method: 'post', data })
}
export function forceWhSeatStateAPI(data) {
  return request({ url: PREFIX + '/tenant/seat/state/force', method: 'post', data })
}
export function getWhSeatStatisticsAPI() {
  return request({ url: PREFIX + '/tenant/seat/statistics', method: 'get' })
}
export function getWhSeatWorktimeAPI(data) {
  return request({ url: PREFIX + '/tenant/seat/worktime', method: 'post', data })
}

// ==================== 平台端坐席总览 ====================
export function getWhPlatformSeatPageAPI(data) {
  return request({ url: PREFIX + '/platform/seat/page', method: 'post', data })
}
export function getWhPlatformSeatStatisticsAPI() {
  return request({ url: PREFIX + '/platform/seat/statistics', method: 'get' })
}

// ==================== 坐席本人状态 ====================
export function getWhSelfSeatStateAPI() {
  return request({ url: PREFIX + '/seat/self/state', method: 'get', silent: true })
}
export function changeWhSelfSeatStateAPI(data) {
  return request({ url: PREFIX + '/seat/self/state', method: 'post', data })
}
export function heartbeatWhSeatAPI(data) {
  return request({ url: PREFIX + '/seat/self/heartbeat', method: 'post', data: data || {}, silent: true })
}
