import { reactive } from 'vue'
import { getTenantOptionsAPI, getOrgOptionsAPI } from '@/api/wh/meta'

/**
 * 租户与组织字典
 *
 * 外呼库只存 tenant_id / org_id，名称属于 ERP 主数据，
 * 这里集中拉一次全量字典缓存到内存，页面用名称渲染、用下拉选择。
 */
export const dict = reactive({
  tenants: [],
  orgs: [],
  ready: false
})

let loadingPromise = null

/** 拉取全量字典，重复调用复用同一次请求 */
export function loadDict(force) {
  if (loadingPromise && !force) {
    return loadingPromise
  }
  loadingPromise = Promise.all([
    getTenantOptionsAPI(''),
    getOrgOptionsAPI('', '')
  ])
    .then(([tenantRes, orgRes]) => {
      if (tenantRes && tenantRes.code === 200) {
        dict.tenants = tenantRes.data || []
      }
      if (orgRes && orgRes.code === 200) {
        dict.orgs = orgRes.data || []
      }
      dict.ready = true
      return dict
    })
    .catch(() => {
      loadingPromise = null
      return dict
    })
  return loadingPromise
}

/** 本地过滤租户（避免每次输入都打接口） */
export function filterTenants(keyword) {
  const kw = (keyword || '').trim().toLowerCase()
  if (!kw) {
    return dict.tenants
  }
  return dict.tenants.filter(
    t =>
      (t.tenantName || '').toLowerCase().indexOf(kw) >= 0 ||
      (t.tenantCode || '').toLowerCase().indexOf(kw) >= 0
  )
}

/** 本地过滤组织，可按租户限定 */
export function filterOrgs(tenantId, keyword) {
  const kw = (keyword || '').trim().toLowerCase()
  let list = dict.orgs
  if (tenantId) {
    list = list.filter(o => String(o.tenantId) === String(tenantId))
  }
  if (!kw) {
    return list
  }
  return list.filter(o => (o.orgName || '').toLowerCase().indexOf(kw) >= 0)
}

/**
 * 租户名称
 *
 * 字典里查不到说明租户已不在 ERP（多为历史测试数据），
 * 显示原始 ID 对读者没有意义，字典就绪时统一标注为「未登记租户」。
 */
export function tenantLabel(id) {
  if (id === undefined || id === null || id === '') {
    return ''
  }
  const target = dict.tenants.find(t => String(t.tenantId) === String(id))
  if (target) {
    return target.tenantName
  }
  return dict.ready ? '未登记租户' : String(id)
}

/** 组织名称，0 或空表示租户级 */
export function orgLabel(id) {
  if (id === undefined || id === null || id === '' || String(id) === '0') {
    return ''
  }
  const target = dict.orgs.find(o => String(o.orgId) === String(id))
  return target ? target.orgName : ''
}

/**
 * 组织展示：租户级 / 组织名称
 *
 * 字典优先，其次用行里的 org_name 冗余字段兜底，两者都没有才回落 ID。
 */
export function orgText(id, fallbackName) {
  if (id === undefined || id === null || String(id) === '0') {
    return '租户级'
  }
  const name = orgLabel(id) || fallbackName
  if (name) {
    return name
  }
  return dict.ready ? '未登记组织' : String(id)
}
