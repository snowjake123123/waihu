import request from '@/utils/request'

const PREFIX = '/wh/platform/line'

/** 线路管理下拉与开关状态 */
export function getLineOptionsAPI() {
  return request({ url: PREFIX + '/options', method: 'get' })
}

/** 线路分页 */
export function getLinePageAPI(data) {
  return request({ url: PREFIX + '/page', method: 'post', data })
}

/** 线路详情 */
export function getLineDetailAPI(id) {
  return request({ url: PREFIX + '/' + id, method: 'get' })
}

/** 新增/修改线路 */
export function saveLineAPI(data) {
  return request({ url: PREFIX + '/save', method: 'post', data })
}
export function updateLineAPI(data) {
  return request({ url: PREFIX + '/update', method: 'post', data })
}

/** 启用/停用、删除 */
export function toggleLineStatusAPI(data) {
  return request({ url: PREFIX + '/status', method: 'post', data })
}
export function deleteLineAPI(data) {
  return request({ url: PREFIX + '/delete', method: 'post', data })
}

/** 号码池 */
export function getLineNumberPageAPI(data) {
  return request({ url: PREFIX + '/number/page', method: 'post', data })
}
export function saveLineNumberAPI(data) {
  return request({ url: PREFIX + '/number/save', method: 'post', data })
}
export function deleteLineNumberAPI(data) {
  return request({ url: PREFIX + '/number/delete', method: 'post', data })
}

/** 主备组 */
export function getLineGroupPageAPI(data) {
  return request({ url: PREFIX + '/group/page', method: 'post', data })
}
export function saveLineGroupAPI(data) {
  return request({ url: PREFIX + '/group/save', method: 'post', data })
}
export function deleteLineGroupAPI(data) {
  return request({ url: PREFIX + '/group/delete', method: 'post', data })
}
export function updateLineGroupModeAPI(data) {
  return request({ url: PREFIX + '/group/mode', method: 'post', data })
}

/** 拨测 */
export function probeLineAPI(data) {
  return request({ url: PREFIX + '/probe', method: 'post', data })
}
export function getLineProbePageAPI(data) {
  return request({ url: PREFIX + '/probe/page', method: 'post', data })
}
export function getLineProbeConfigAPI() {
  return request({ url: PREFIX + '/probe/config', method: 'get' })
}

/** 健康 */
export function getLineHealthAPI(lineId) {
  return request({ url: PREFIX + '/health', method: 'get', params: { lineId } })
}
export function getLineHealthPageAPI(data) {
  return request({ url: PREFIX + '/health/page', method: 'post', data })
}

/** 主备切换与回切 */
export function switchLineAPI(data) {
  return request({ url: PREFIX + '/switch', method: 'post', data })
}
export function failbackLineAPI(data) {
  return request({ url: PREFIX + '/failback', method: 'post', data })
}

/** 绑定 */
export function getLineBindPageAPI(data) {
  return request({ url: PREFIX + '/bind/page', method: 'post', data })
}
export function saveLineBindAPI(data) {
  return request({ url: PREFIX + '/bind', method: 'post', data })
}
export function deleteLineBindAPI(data) {
  return request({ url: PREFIX + '/bind/delete', method: 'post', data })
}

/** 线路成本费率 */
export function getLineRatePageAPI(data) {
  return request({ url: PREFIX + '/rate/page', method: 'post', data })
}
export function saveLineRateAPI(data) {
  return request({ url: PREFIX + '/rate/save', method: 'post', data })
}
export function deleteLineRateAPI(data) {
  return request({ url: PREFIX + '/rate/delete', method: 'post', data })
}

/** 工作台只读：当前坐席可用线路 */
export function getMyLinesAPI() {
  return request({ url: '/wh/line/my', method: 'get' })
}

/** 工作台：坐席切换当前线路 */
export function selectMyLineAPI(data) {
  return request({ url: '/wh/line/select', method: 'post', data })
}
