import request from '@/utils/request'

const PREFIX = '/wh'

/** 单通话后处理状态（三阶段 + 时间线） */
export function getWhPostcallStatusAPI(recordId) {
  return request({ url: PREFIX + '/record/' + recordId + '/postcall', method: 'get', silent: true })
}

/** 批量后处理状态（列表页防 N+1） */
export function getWhPostcallBatchAPI(recordIds) {
  return request({ url: PREFIX + '/record/postcall/batch', method: 'post', data: { recordIds } })
}

/** 手动重试指定阶段 */
export function retryWhPostcallAPI(recordId, stage) {
  return request({ url: PREFIX + '/record/' + recordId + '/postcall/retry', method: 'post', data: { stage } })
}

/** 手动跳过指定阶段（原因必填） */
export function skipWhPostcallAPI(recordId, stage, reason) {
  return request({ url: PREFIX + '/record/' + recordId + '/postcall/skip', method: 'post', data: { stage, reason } })
}

/** 运维队列 */
export function getPlatformPostcallPageAPI(data) {
  return request({ url: PREFIX + '/platform/postcall/page', method: 'post', data })
}

/** 成功率/平均耗时/失败 TOP */
export function getPlatformPostcallStatisticsAPI() {
  return request({ url: PREFIX + '/platform/postcall/statistics', method: 'get' })
}

/** 批量重试 */
export function batchRetryPostcallAPI(data) {
  return request({ url: PREFIX + '/platform/postcall/retry/batch', method: 'post', data })
}

/** 读取后处理配置 */
export function getPlatformPostcallConfigAPI() {
  return request({ url: PREFIX + '/platform/postcall/config', method: 'get' })
}

/** 保存后处理配置 */
export function savePlatformPostcallConfigAPI(data) {
  return request({ url: PREFIX + '/platform/postcall/config', method: 'post', data })
}
