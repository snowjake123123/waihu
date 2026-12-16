import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { getToken, setToken, getErpEntry, getPlatformAdminFlag, setPlatformAdminFlag } from '@/utils/auth'
import Layout from '@/layout/index.vue'
import OpsLayout from '@/layout/ops.vue'

let adminProbe = null
let tenantProbe = null
let serviceDownNotified = false

/**
 * 守卫里的用户信息探测：
 * 必须给短超时，否则后端不可用时 axios 默认 60 秒超时会让导航一直挂起，页面呈现纯白；
 * silent 让请求失败时不弹重复提示。
 */
async function probeUserinfo() {
  const res = await request.get('/wh/auth/userinfo', { timeout: 3000, silent: true })
  return res && res.data ? res.data : {}
}

/**
 * 探测失败时给一次可读的提示，而不是让用户对着白屏猜
 */
function notifyProbeFailure(error) {
  const msg = (error && error.message) || ''
  if (msg.indexOf('登录状态已失效') >= 0 || serviceDownNotified) {
    return
  }
  serviceDownNotified = true
  ElMessage.error('外呼服务连接失败，页面可能不完整，请稍后刷新重试')
}

/**
 * 平台运营权限探针：只对平台运营白名单返回 true
 * 缓存一次，避免每个页面都请求 userinfo
 */
async function isPlatformAdmin() {
  if (adminProbe !== null) {
    return adminProbe
  }
  const cached = getPlatformAdminFlag()
  if (cached === '1') {
    adminProbe = true
    return adminProbe
  }
  try {
    const data = await probeUserinfo()
    adminProbe = !!data.platformAdmin
    tenantProbe = !!data.tenantAdmin
    setPlatformAdminFlag(adminProbe)
  } catch (e) {
    adminProbe = false
    notifyProbeFailure(e)
  }
  return adminProbe
}

/**
 * 企业管理端权限探针：企业管理员（租户超管/总经理/管理员角色，不要求平台白名单）
 */
async function isTenantAdmin() {
  if (tenantProbe !== null) {
    return tenantProbe
  }
  try {
    const data = await probeUserinfo()
    tenantProbe = !!data.tenantAdmin
    adminProbe = !!data.platformAdmin
    setPlatformAdminFlag(adminProbe)
  } catch (e) {
    tenantProbe = false
    notifyProbeFailure(e)
  }
  return tenantProbe
}

export function resetAdminProbe() {
  adminProbe = null
  tenantProbe = null
  serviceDownNotified = false
}

/**
 * 工作台端：坐席日常业务（外呼、记录、任务、看板、分析、小结、回复）
 * 配置类内容一律归管理端，工作台只保留纯业务
 */
const workbenchRoutes = [
  { path: 'home', name: 'WhHome', component: () => import('@/views/workbench/home/index.vue'), meta: { title: '坐席工作台' } },
  { path: 'task', name: 'WhTask', component: () => import('@/views/workbench/task/index.vue'), meta: { title: '外呼任务' } },
  { path: 'record', name: 'WhRecord', component: () => import('@/views/workbench/record/index.vue'), meta: { title: '通话记录' } },
  { path: 'restricted', name: 'WhRestricted', component: () => import('@/views/workbench/restricted/index.vue'), meta: { title: '受限电话' } },
  { path: 'script', name: 'WhScript', component: () => import('@/views/workbench/script/index.vue'), meta: { title: '话术文档' } },
  { path: 'dashboard', name: 'WhDashboard', component: () => import('@/views/workbench/dashboard/index.vue'), meta: { title: '管理看板' } },
  { path: 'analysis', name: 'WhAnalysis', component: () => import('@/views/workbench/analysis/index.vue'), meta: { title: '问题库' } },
  { path: 'requirement', name: 'WhRequirement', component: () => import('@/views/workbench/requirement/index.vue'), meta: { title: '需求池' } },
  { path: 'summary', name: 'WhSummary', component: () => import('@/views/workbench/summary/index.vue'), meta: { title: '外呼日小结' } },
  { path: 'reply', name: 'WhReply', component: () => import('@/views/workbench/reply/index.vue'), meta: { title: '企微回复', hidden: true } }
]

/**
 * 企业控制台：购买方管理员使用（本租户数据域）
 * 锁死本租户，不提供跨租户入口
 */
const tenantRoutes = [
  { path: 'overview', name: 'WhTenantOverview', component: () => import('@/views/tenant/overview/index.vue'), meta: { title: '企业概览' } },
  { path: 'auth', name: 'WhTenantAuth', component: () => import('@/views/tenant/auth/index.vue'), meta: { title: '坐席与授权' } },
  { path: 'seat', name: 'WhTenantSeat', component: () => import('@/views/tenant/seat/index.vue'), meta: { title: '坐席管理' } },
  { path: 'app', name: 'WhTenantApp', component: () => import('@/views/tenant/app/index.vue'), meta: { title: '我的应用' } },
  { path: 'usage', name: 'WhTenantUsage', component: () => import('@/views/tenant/usage/index.vue'), meta: { title: '用量流水' } },
  { path: 'invoice', name: 'WhTenantInvoice', component: () => import('@/views/tenant/invoice/index.vue'), meta: { title: '账单' } },
  { path: 'access', name: 'WhTenantAccess', component: () => import('@/views/tenant/access/index.vue'), meta: { title: '访问设置' } },
  { path: 'restricted', name: 'WhTenantRestricted', component: () => import('@/views/workbench/restricted/index.vue'), meta: { title: '受限电话' } }
]

/**
 * 平台运营端：我方运营使用（可跨租户，仅白名单可见）
 */
const platformRoutes = [
  { path: 'overview', name: 'WhPlatformOverview', component: () => import('@/views/admin/overview/index.vue'), meta: { title: '运营概览' } },
  { path: 'tenant', name: 'WhPlatformTenant', component: () => import('@/views/admin/tenant/index.vue'), meta: { title: '租户管理' } },
  { path: 'account', name: 'WhPlatformAccount', component: () => import('@/views/admin/account/index.vue'), meta: { title: '云账号与线路' } },
  { path: 'line', name: 'WhPlatformLine', component: () => import('@/views/admin/line/index.vue'), meta: { title: '线路管理' } },
  { path: 'app', name: 'WhPlatformApp', component: () => import('@/views/admin/app/index.vue'), meta: { title: '应用与坐席分配' } },
  { path: 'seat', name: 'WhPlatformSeat', component: () => import('@/views/admin/seat/index.vue'), meta: { title: '坐席总览' } },
  { path: 'auth', name: 'WhPlatformAuth', component: () => import('@/views/admin/auth/index.vue'), meta: { title: '跨租户授权' } },
  { path: 'rule', name: 'WhPlatformRule', component: () => import('@/views/admin/rule/index.vue'), meta: { title: '计费规则' } },
  { path: 'usage', name: 'WhPlatformUsage', component: () => import('@/views/admin/usage/index.vue'), meta: { title: '用量与对账' } },
  { path: 'postcall', name: 'WhPlatformPostcall', component: () => import('@/views/admin/postcall/index.vue'), meta: { title: '后处理队列' } },
  { path: 'recharge', name: 'WhPlatformRecharge', component: () => import('@/views/admin/recharge/index.vue'), meta: { title: '充值管理' } },
  { path: 'invoice', name: 'WhPlatformInvoice', component: () => import('@/views/admin/invoice/index.vue'), meta: { title: '账单' } },
  { path: 'config', name: 'WhPlatformConfig', component: () => import('@/views/admin/config/index.vue'), meta: { title: '系统配置' } },
  { path: 'access', name: 'WhPlatformAccess', component: () => import('@/views/admin/access/index.vue'), meta: { title: '角色管理' } },
  { path: 'cli', name: 'WhPlatformCli', component: () => import('@/views/admin/cli/index.vue'), meta: { title: 'CLI 分析通道' } }
]

const routes = [
  {
    path: '/',
    redirect: '/workbench/home'
  },
  {
    path: '/login',
    name: 'WhLogin',
    component: () => import('@/views/login.vue'),
    meta: { title: '进入久火云呼' }
  },
  {
    path: '/workbench',
    component: Layout,
    redirect: '/workbench/home',
    children: workbenchRoutes
  },
  {
    path: '/tenant',
    component: Layout,
    redirect: '/tenant/overview',
    children: tenantRoutes
  },
  {
    path: '/platform',
    component: OpsLayout,
    redirect: '/platform/overview',
    children: platformRoutes
  },
  // 兼容旧的 /admin 链接（ERP 顶栏外链、历史书签）
  {
    path: '/admin',
    redirect: '/platform/overview'
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/workbench/home'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

/**
 * 从 ERP 入口带过来的 token 写入本地，并清掉地址栏里的敏感参数
 */
router.beforeEach(async (to, from, next) => {
  if (to.query && to.query.token) {
    setToken(String(to.query.token))
    // 换账号/换入口时清掉上一次的运营白名单缓存，避免沿用到新账号
    resetAdminProbe()
    setPlatformAdminFlag(false)
    const query = Object.assign({}, to.query)
    delete query.token
    next({ path: to.path, query, replace: true })
    return
  }
  if (to.path !== '/login' && !getToken()) {
    const isOps = to.path.indexOf('/platform') === 0 || to.path.indexOf('/admin') === 0
    next({ path: '/login', query: isOps ? { scope: 'ops' } : {} })
    return
  }

  const platformAdmin = await isPlatformAdmin()
  // 运营后台只对平台运营白名单开放；运营账号默认落在企业后台，由侧栏入口进运营后台
  if (to.path.indexOf('/platform') === 0 || to.path.indexOf('/admin') === 0) {
    if (!platformAdmin) {
      next('/workbench/home')
      return
    }
  }
  // 企业后台的「企业管理」只对企业管理员（租户超管/总经理/管理员）开放
  if (to.path.indexOf('/tenant') === 0) {
    const allowed = await isTenantAdmin()
    if (!allowed) {
      next('/workbench/home')
      return
    }
  }
  next()
})

router.afterEach(to => {
  const base = '久火云呼'
  document.title = to.meta && to.meta.title ? to.meta.title + ' - ' + base : base
})

export { getErpEntry }
export default router
