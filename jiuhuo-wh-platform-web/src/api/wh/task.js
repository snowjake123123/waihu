import request from '@/utils/request'

const PREFIX = '/wh'

// ==================== 任务执行闭环 ====================
export function pauseWhTaskAPI(id, data) {
  return request({ url: PREFIX + '/task/pause/' + id, method: 'post', data: data || {} })
}
export function resumeWhTaskAPI(id) {
  return request({ url: PREFIX + '/task/resume/' + id, method: 'post' })
}
export function getWhTaskProgressAPI(id) {
  return request({ url: PREFIX + '/task/' + id + '/progress', method: 'get', silent: true })
}
export function getWhTaskProgressTrendAPI(id, limit) {
  return request({ url: PREFIX + '/task/' + id + '/progress/trend', method: 'get', params: { limit: limit || 24 }, silent: true })
}
export function getWhTaskProgressBatchAPI(taskIds) {
  return request({ url: PREFIX + '/task/progress/batch', method: 'post', data: { taskIds }, silent: true })
}
export function previewWhTaskAssignAPI(data) {
  return request({ url: PREFIX + '/task/assign/preview', method: 'post', data })
}
export function assignWhTaskAPI(data) {
  return request({ url: PREFIX + '/task/assign', method: 'post', data })
}
export function resetWhTaskAssignAPI(id) {
  return request({ url: PREFIX + '/task/' + id + '/assign/reset', method: 'post' })
}
export function pickWhTaskAPI(data) {
  // 坐席领取：4705 无单可拨由页面 toast，不弹全局错误
  return request({ url: PREFIX + '/task/pick', method: 'post', data: data || {}, silent: true })
}
export function retryWhTaskAPI(id, data) {
  return request({ url: PREFIX + '/task/' + id + '/retry', method: 'post', data: data || {} })
}
export function updateWhTaskRetryPolicyAPI(id, data) {
  return request({ url: PREFIX + '/task/' + id + '/retry/policy', method: 'post', data })
}
