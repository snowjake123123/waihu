import request from '@/utils/request'

const PREFIX = '/wh'

// ==================== 登录态（一次性 code 换发同源会话） ====================
/** 用 ERP 入口带过来的一次性 code 换发 HttpOnly 会话，响应体不含令牌 */
export function exchangeWhEntryAPI(data) {
  return request({ url: PREFIX + '/auth/exchange', method: 'post', data, silent: true })
}
/** 退出登录：服务端销毁会话并清 Cookie */
export function logoutWhAPI() {
  return request({ url: PREFIX + '/auth/logout', method: 'post', silent: true })
}

// ==================== 电话授权 ====================
export function getWhPhoneAuthPageAPI(data) {
  return request({ url: PREFIX + '/auth/page', method: 'post', data })
}
export function saveWhPhoneAuthAPI(data) {
  return request({ url: PREFIX + '/auth/save', method: 'post', data })
}
export function toggleWhPhoneAuthStatusAPI(params) {
  return request({ url: PREFIX + '/auth/toggleStatus', method: 'post', params })
}
export function deleteWhPhoneAuthAPI(params) {
  return request({ url: PREFIX + '/auth/delete', method: 'post', params })
}
// 统计卡：已授权员工数 / 本月外呼次数 / 本月话费合计
export function getWhPhoneAuthStatisticsAPI(params) {
  return request({ url: PREFIX + '/auth/statistics', method: 'get', params })
}
// 按部门统计
export function getWhPhoneAuthByDeptAPI(params) {
  return request({ url: PREFIX + '/auth/statistics/byDept', method: 'get', params })
}

// 按人统计外呼次数/接通/话费（需求 F2）
export function getWhPhoneAuthByUserAPI(params) {
  return request({ url: PREFIX + '/auth/statistics/byUser', method: 'get', params })
}

// 坐席配额使用情况：上限 / 已授权（实时） / 剩余
export function getWhPhoneAuthQuotaAPI(params) {
  return request({ url: PREFIX + '/auth/quota', method: 'get', params })
}

// 当前登录人的外呼授权（外显号码 / 启用状态 / 录音提示音）
export function getWhCurrentAuthAPI() {
  return request({ url: PREFIX + '/auth/current', method: 'get' })
}

// ==================== 企业控制台（租户管理端，数据域锁本租户） ====================
export function getWhTenantOverviewAPI() {
  return request({ url: PREFIX + '/tenant/overview', method: 'get' })
}
/** 本租户/当前组织线路绑定（企业概览用） */
export function getWhTenantBindingAPI() {
  return request({ url: PREFIX + '/tenant/binding', method: 'get' })
}
export function getWhTenantAuthPageAPI(data) {
  return request({ url: PREFIX + '/tenant/auth/page', method: 'post', data })
}
export function saveWhTenantAuthAPI(data) {
  return request({ url: PREFIX + '/tenant/auth/save', method: 'post', data })
}
export function toggleWhTenantAuthStatusAPI(params) {
  return request({ url: PREFIX + '/tenant/auth/toggleStatus', method: 'post', params })
}
export function deleteWhTenantAuthAPI(params) {
  return request({ url: PREFIX + '/tenant/auth/delete', method: 'post', params })
}
export function getWhTenantQuotaAPI(params) {
  return request({ url: PREFIX + '/tenant/auth/quota', method: 'get', params })
}
// 企业端：按应用汇总的坐席配额与组织分布（运营端可传 tenantId 查看指定租户）
export function getWhTenantAppQuotasAPI(params) {
  return request({ url: PREFIX + '/tenant/auth/app-quotas', method: 'get', params })
}
export function getWhTenantAppListAPI() {
  return request({ url: PREFIX + '/tenant/app/list', method: 'get' })
}
export function getWhTenantUsagePageAPI(data) {
  return request({ url: PREFIX + '/tenant/usage/page', method: 'post', data })
}
export function getWhTenantInvoicePageAPI(data) {
  return request({ url: PREFIX + '/tenant/invoice/page', method: 'post', data })
}

// ==================== 外呼发起（坐席工作台） ====================
export function getWhCallPlatformAPI() {
  return request({ url: PREFIX + '/call/platform', method: 'get' })
}
export function startCallAPI(data) {
  // silent：受限电话命中时后端回 4604/4605，由工作台自行弹确认框，避免被全局提示打断
  return request({ url: PREFIX + '/call/start', method: 'post', data, silent: true })
}
export function endCallAPI(callId, data) {
  return request({ url: PREFIX + '/call/end/' + callId, method: 'post', data })
}
export function getCallContextAPI(callId) {
  return request({ url: PREFIX + '/call/context/' + callId, method: 'get' })
}

// ==================== 通话记录 ====================
export function getWhCallRecordPageAPI(data) {
  return request({ url: PREFIX + '/record/page', method: 'post', data })
}
export function getWhCallRecordDetailAPI(id) {
  return request({ url: PREFIX + '/record/detail/' + id, method: 'get' })
}
// 批量删除通话记录（软删除，进行中的通话会被跳过）
export function batchDeleteWhCallRecordsAPI(ids) {
  return request({ url: PREFIX + '/record/delete', method: 'post', data: { ids } })
}
// 录音播放地址（含过期校验）
export function getWhRecordingAPI(id) {
  return request({ url: PREFIX + '/record/' + id + '/recording', method: 'get' })
}
// 转写全文
export function getWhTranscriptAPI(id) {
  return request({ url: PREFIX + '/record/' + id + '/transcript', method: 'get' })
}
// 导入通话录音（保存后自动识别成转写稿）
export function uploadWhRecordingAPI(id, file, onUploadProgress) {
  const data = new FormData()
  data.append('file', file)
  return request({
    url: PREFIX + '/record/' + id + '/recording/upload',
    method: 'post',
    data,
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 180000,
    onUploadProgress
  })
}
// 重新识别已有录音
export function retryWhTranscriptAPI(id) {
  return request({ url: PREFIX + '/record/' + id + '/transcript/retry', method: 'post' })
}
// 生成小结
export function generateWhSummaryAPI(id) {
  return request({ url: PREFIX + '/record/' + id + '/summary/generate', method: 'post' })
}
// 小结写入档案跟进
export function writeWhFollowUpAPI(id) {
  return request({ url: PREFIX + '/record/' + id + '/summary/writeFollowUp', method: 'post' })
}
// 该通话已写入的跟进流水（wh_followup_log）
export function getWhCallFollowupsAPI(id) {
  return request({ url: PREFIX + '/record/' + id + '/followups', method: 'get' })
}
// 未建档号码识别
export function recognizeWhCallAPI(id) {
  return request({ url: PREFIX + '/record/' + id + '/recognize', method: 'post' })
}
// 认领通话
export function claimWhCallAPI(id, data) {
  return request({ url: PREFIX + '/record/' + id + '/claim', method: 'post', data })
}
// 暂不建档
export function ignoreWhClaimAPI(id) {
  return request({ url: PREFIX + '/record/' + id + '/ignoreClaim', method: 'post' })
}
// 保存期信息
export function getWhRetentionAPI(id) {
  return request({ url: PREFIX + '/record/' + id + '/retention', method: 'get' })
}
// 设置保存期档位（录音 3/6/12，转写 3/6/12/72）
export function setWhRetentionAPI(id, data) {
  return request({ url: PREFIX + '/record/' + id + '/retention/set', method: 'post', data })
}
// 按档案维度回溯全部通话
export function getWhRecordsByArchiveAPI(data) {
  return request({ url: PREFIX + '/record/byArchive', method: 'post', data })
}
// 跟进草稿（供档案以电话跟进方式调取时填充）
export function getWhFollowupDraftAPI(id) {
  return request({ url: PREFIX + '/record/' + id + '/followupDraft', method: 'get' })
}
// 待建档清单
export function getWhPendingArchiveAPI() {
  return request({ url: PREFIX + '/record/pendingArchive', method: 'get' })
}
// 导出（返回 blob）
export function exportWhCallRecordAPI(data) {
  return request({ url: PREFIX + '/record/export', method: 'post', data, responseType: 'blob' })
}

// ==================== 日小结 ====================
export function generateWhDailySummaryAPI(data) {
  return request({ url: PREFIX + '/summary/daily/generate', method: 'post', data })
}
export function getWhDailySummaryPageAPI(data) {
  return request({ url: PREFIX + '/summary/daily/page', method: 'post', data })
}
export function getWhDailySummaryDetailAPI(id) {
  return request({ url: PREFIX + '/summary/daily/' + id, method: 'get' })
}
export function saveWhDailySummaryAPI(id, data) {
  return request({ url: PREFIX + '/summary/daily/' + id + '/save', method: 'post', data })
}
export function writeWhDailySummaryFollowUpAPI(id) {
  return request({ url: PREFIX + '/summary/daily/' + id + '/writeFollowUp', method: 'post' })
}

// ==================== CLI 分析通道 ====================
export function getWhCliMetaAPI() {
  return request({ url: PREFIX + '/cli/meta', method: 'get' })
}
export function getWhCliCallsAPI(params) {
  return request({ url: PREFIX + '/cli/calls', method: 'get', params })
}
export function getWhCliTranscriptsAPI(params) {
  return request({ url: PREFIX + '/cli/transcripts', method: 'get', params })
}
export function getWhCliDailySummariesAPI(params) {
  return request({ url: PREFIX + '/cli/daily-summaries', method: 'get', params })
}

// ==================== 外呼任务 ====================
export function getWhTaskPageAPI(data) {
  return request({ url: PREFIX + '/task/page', method: 'post', data })
}
export function createWhTaskAPI(data) {
  return request({ url: PREFIX + '/task/create', method: 'post', data })
}
export function updateWhTaskAPI(data) {
  return request({ url: PREFIX + '/task/update', method: 'post', data })
}
export function getWhTaskDetailAPI(id) {
  return request({ url: PREFIX + '/task/detail/' + id, method: 'get' })
}
export function getWhTaskCustomersAPI(id) {
  return request({ url: PREFIX + '/task/' + id + '/customers', method: 'get' })
}
export function closeWhTaskAPI(id) {
  return request({ url: PREFIX + '/task/close/' + id, method: 'post' })
}
export function reopenWhTaskAPI(id) {
  return request({ url: PREFIX + '/task/reopen/' + id, method: 'post' })
}

// ==================== AI分析与问题库 ====================
export function getWhAnalysisPageAPI(data) {
  return request({ url: PREFIX + '/analysis/page', method: 'post', data })
}
export function getWhAnalysisDetailAPI(id) {
  return request({ url: PREFIX + '/analysis/' + id, method: 'get' })
}
// 按通话记录取最新分析结果（五维评分 + 问题明细 + 入池状态）
export function getWhAnalysisByRecordAPI(recordId) {
  return request({ url: PREFIX + '/analysis/byRecord/' + recordId, method: 'get' })
}
export function confirmWhAnalysisAPI(data) {
  return request({ url: PREFIX + '/analysis/confirm', method: 'post', data })
}
export function generateWhAnalysisAPI(recordId) {
  return request({ url: PREFIX + '/analysis/generate/' + recordId, method: 'post' })
}
export function getWhAiStatusAPI() {
  return request({ url: PREFIX + '/analysis/ai-status', method: 'get' })
}
// AI 模型连通性测试：传表单里的 baseUrl/apiKey/model/timeoutMs，留空则用已保存配置
export function testWhAiAPI(data) {
  return request({ url: PREFIX + '/analysis/ai-test', method: 'post', data })
}
export function getWhProblemPageAPI(data) {
  return request({ url: PREFIX + '/analysis/problem/page', method: 'post', data })
}
export function confirmWhProblemAPI(data) {
  return request({ url: PREFIX + '/analysis/problem/confirm', method: 'post', data })
}
// 确认入池：问题转为研发需求池条目
export function confirmWhProblemInPoolAPI(data) {
  return request({ url: PREFIX + '/analysis/problem/confirmInPool', method: 'post', data })
}
// 忽略问题
export function ignoreWhProblemAPI(data) {
  return request({ url: PREFIX + '/analysis/problem/ignore', method: 'post', data })
}
export function getWhAttentionPageAPI(data) {
  return request({ url: PREFIX + '/analysis/attention/page', method: 'post', data })
}
export function processWhAttentionAPI(id, data) {
  return request({ url: PREFIX + '/analysis/attention/conclusion/' + id, method: 'post', data })
}

// ==================== 企微回复 ====================
export function getWhReplyPageAPI(data) {
  return request({ url: PREFIX + '/reply/page', method: 'post', data })
}
export function sendWhReplyAPI(id) {
  return request({ url: PREFIX + '/reply/send/' + id, method: 'post' })
}

// ==================== 研发需求池 ====================
export function getWhRequirementPageAPI(data) {
  return request({ url: PREFIX + '/requirement/page', method: 'post', data })
}
export function createWhRequirementAPI(data) {
  return request({ url: PREFIX + '/requirement/create', method: 'post', data })
}
export function updateWhRequirementStatusAPI(id, data) {
  return request({ url: PREFIX + '/requirement/updateStatus/' + id, method: 'post', data })
}
export function getWhKnowledgePageAPI(data) {
  return request({ url: PREFIX + '/requirement/knowledge/page', method: 'post', data })
}
export function saveWhKnowledgeAPI(data) {
  return request({ url: PREFIX + '/requirement/knowledge/save', method: 'post', data })
}

// ==================== 管理看板 ====================
export function getWhDashboardSummaryAPI() {
  return request({ url: PREFIX + '/dashboard/summary', method: 'get' })
}
export function getWhDashboardTrendAPI() {
  return request({ url: PREFIX + '/dashboard/trend', method: 'get' })
}
export function getWhDashboardProblemCategoryAPI(params) {
  return request({ url: PREFIX + '/dashboard/problem-category', method: 'get', params })
}
// 周/月经营报告（客户/供货商/物流服务商三维度聚合）
export function getWhDashboardPeriodReportAPI(params) {
  return request({ url: PREFIX + '/dashboard/periodReport', method: 'get', params })
}

// ==================== 系统配置 ====================
export function getWhConfigListAPI() {
  return request({ url: PREFIX + '/config/list', method: 'get' })
}
export function saveWhConfigAPI(data) {
  return request({ url: PREFIX + '/config/save', method: 'post', data })
}

// ==================== 下拉数据源（员工 / 部门 / 档案） ====================
export function getWhSelectorUsersAPI(params) {
  return request({ url: PREFIX + '/selector/users', method: 'get', params, silent: true })
}
// 已授权坐席下拉（只含启用中的授权，外呼任务归属坐席用）
export function getWhSelectorSeatsAPI(params) {
  return request({ url: PREFIX + '/selector/seats', method: 'get', params, silent: true })
}
export function getWhSelectorDeptsAPI(params) {
  return request({ url: PREFIX + '/selector/depts', method: 'get', params, silent: true })
}
// type: CUSTOMER / SUPPLIER / LOGISTICS
export function getWhSelectorArchivesAPI(params) {
  return request({ url: PREFIX + '/selector/archives', method: 'get', params, silent: true })
}
// 档案联系人列表（选择联系人弹窗用）
export function getWhSelectorContactsAPI(params) {
  return request({ url: PREFIX + '/selector/contacts', method: 'get', params, silent: true })
}
// 按号码反查档案（快捷拨号智能关联，返回 candidates + recentCalls）
export function getWhArchiveByPhoneAPI(params) {
  return request({ url: PREFIX + '/selector/archive-by-phone', method: 'get', params, silent: true })
}

// ==================== 受限电话（黑名单） ====================
export function getWhRestrictedPageAPI(data) {
  return request({ url: PREFIX + '/restricted/page', method: 'post', data })
}
export function saveWhRestrictedAPI(data) {
  return request({ url: PREFIX + '/restricted/save', method: 'post', data })
}
// 解除受限：remark 记录解除说明，后端同时写审计
export function releaseWhRestrictedAPI(id, data) {
  return request({ url: PREFIX + '/restricted/release/' + id, method: 'post', data })
}
// 当前策略：WARN 提醒后可强制拨 / BLOCK 直接拦截
export function getWhRestrictedStrategyAPI() {
  return request({ url: PREFIX + '/restricted/strategy', method: 'get', silent: true })
}
export function saveWhRestrictedStrategyAPI(data) {
  return request({ url: PREFIX + '/restricted/strategy', method: 'post', data })
}
// 号码是否命中受限电话（拨号前提示）
export function checkWhRestrictedAPI(params) {
  return request({ url: PREFIX + '/restricted/check', method: 'get', params, silent: true })
}

// ==================== 话术文档 ====================
export function getWhScriptPageAPI(data) {
  return request({ url: PREFIX + '/script/page', method: 'post', data })
}
export function saveWhScriptAPI(data) {
  return request({ url: PREFIX + '/script/save', method: 'post', data })
}
export function getWhScriptDetailAPI(id) {
  return request({ url: PREFIX + '/script/detail/' + id, method: 'get' })
}
export function copyWhScriptAPI(id) {
  return request({ url: PREFIX + '/script/copy/' + id, method: 'post' })
}
export function deleteWhScriptAPI(id) {
  return request({ url: PREFIX + '/script/delete/' + id, method: 'post' })
}
export function getWhScriptScenesAPI() {
  return request({ url: PREFIX + '/script/scenes', method: 'get', silent: true })
}

// ==================== 外呼任务批量导入 ====================
// formData: file / removeRestricted / dedupeByPhone（multipart）
export function previewWhTaskImportAPI(formData) {
  return request({
    url: PREFIX + '/task/import/preview',
    method: 'post',
    data: formData,
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 120000
  })
}
// 模板下载：返回 Blob，由页面触发保存
export function downloadWhTaskTemplateAPI() {
  return request({ url: PREFIX + '/task/import/template', method: 'get', responseType: 'blob' })
}
