import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { hasSession, markSession, setPlatformAdminFlag } from '@/utils/auth'
import { WORKBENCH_MENU_KEYS, hasPerm, setPerms, clearPerms } from '@/utils/perm'
import { exchangeWhEntryAPI } from '@/api/wh'
import Layout from '@/layout/index.vue'
import OpsLayout from '@/layout/ops.vue'

let userinfoPromise = null
let userinfoCache = null
let serviceDownNotified = false

/**
 * 用户信息探测：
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
 * 拉取当前登录人信息（含权限）并写入本地缓存。
 * 路由守卫必须在放行前拿到权限，否则页面挂载时 v-perm 会把按钮全部按「无权限」移除。
 */
function ensureUserinfo() {
  if (userinfoCache) {
    return Promise.resolve(userinfoCache)
  }
  if (!userinfoPromise) {
    userinfoPromise = probeUserinfo()
      .then(data => {
        userinfoCache = data || {}
        // 后端下发的是显式集合或 unrestricted，前端不再用「未配置=放行」的宽松语义
        setPerms(userinfoCache.perms)
        setPlatformAdminFlag(!!userinfoCache.platformAdmin)
        return userinfoCache
      })
      .catch(e => {
        userinfoPromise = null
        notifyProbeFailure(e)
        return null
      })
  }
  return userinfoPromise
}

export function resetAdminProbe() {
  userinfoPromise = null
  userinfoCache = null
  serviceDownNotified = false
  clearPerms()
}

/**
 * 入口 code 换发同源会话：令牌/一次性 code 不落浏览器存储
 */
async function exchangeEntry(value, legacyToken) {
  try {
    const res = await exchangeWhEntryAPI(legacyToken ? { token: String(value) } : { code: String(value) })
    if (res && res.code === 200) {
      markSession()
      resetAdminProbe()
      setPlatformAdminFlag(false)
      return true
    }
  } catch (e) {
    // 换发失败统一提示，不把原始参数打到控制台
  }
  ElMessage.error('入口链接已失效，请从 ERP 顶栏的「久火云呼」重新进入')
  return false
}

/**
 * 立即从地址栏抹掉 code/token：避免进入历史记录与代理日志里的可见 URL
 */
function stripEntryFromUrl(path) {
  if (typeof window === 'undefined') return
  try {
    window.history.replaceState(window.history.state, '', path)
  } catch (e) {
    // 部分浏览器在导航中限制 replaceState，失败时由 next({ replace: true }) 兜底
  }
}

/**
 * 工作台端：坐席日常业务（外呼、记录、任务、看板、分析、小结、回复）
 * 配置类内容一律归管理端，工作台只保留纯业务
 */
const workbenchRoutes = [
  { path: 'home', name: 'WhHome', component: () => import('@/views/workbench/home/index.vue'), meta: { title: '坐席工作台', permKey: WORKBENCH_MENU_KEYS.home } },
  { path: 'task', name: 'WhTask', component: () => import('@/views/workbench/task/index.vue'), meta: { title: '外呼任务', permKey: WORKBENCH_MENU_KEYS.task } },
  { path: 'record', name: 'WhRecord', component: () => import('@/views/workbench/record/index.vue'), meta: { title: '通话记录', permKey: WORKBENCH_MENU_KEYS.record } },
  { path: 'restricted', name: 'WhRestricted', component: () => import('@/views/workbench/restricted/index.vue'), meta: { title: '受限电话', permKey: WORKBENCH_MENU_KEYS.restricted } },
  { path: 'script', name: 'WhScript', component: () => import('@/views/workbench/script/index.vue'), meta: { title: '话术文档', permKey: WORKBENCH_MENU_KEYS.script } },
  { path: 'dashboard', name: 'WhDashboard', component: () => import('@/views/workbench/dashboard/index.vue'), meta: { title: '管理看板', permKey: WORKBENCH_MENU_KEYS.dashboard } },
  { path: 'analysis', name: 'WhAnalysis', component: () => import('@/views/workbench/analysis/index.vue'), meta: { title: '问题库', permKey: WORKBENCH_MENU_KEYS.analysis } },
  { path: 'requirement', name: 'WhRequirement', component: () => import('@/views/workbench/requirement/index.vue'), meta: { title: '需求池', permKey: WORKBENCH_MENU_KEYS.requirement } },
  { path: 'summary', name: 'WhSummary', component: () => import('@/views/workbench/summary/index.vue'), meta: { title: '外呼日小结', permKey: WORKBENCH_MENU_KEYS.summary } },
  { path: 'reply', name: 'WhReply', component: () => import('@/views/workbench/reply/index.vue'), meta: { title: '企微回复', hidden: true, permKey: WORKBENCH_MENU_KEYS.reply } }
]

/**
 * 企业控制台：购买方管理员使用（本租户数据域）
 * 锁死本租户，不提供跨租户入口
 */
const tenantRoutes = [
  { path: 'overview', name: 'WhTenantOverview', component: () => import('@/views/tenant/overview/index.vue'), meta: { title: '企业概览', permKey: 'menu.tenant.overview' } },
  { path: 'auth', name: 'WhTenantAuth', component: () => import('@/views/tenant/auth/index.vue'), meta: { title: '坐席与授权', permKey: 'menu.tenant.auth' } },
  { path: 'seat', name: 'WhTenantSeat', component: () => import('@/views/tenant/seat/index.vue'), meta: { title: '坐席管理', permKey: 'menu.tenant.seat' } },
  { path: 'app', name: 'WhTenantApp', component: () => import('@/views/tenant/app/index.vue'), meta: { title: '我的应用', permKey: 'menu.tenant.app' } },
  { path: 'usage', name: 'WhTenantUsage', component: () => import('@/views/tenant/usage/index.vue'), meta: { title: '用量流水', permKey: 'menu.tenant.usage' } },
  { path: 'invoice', name: 'WhTenantInvoice', component: () => import('@/views/tenant/invoice/index.vue'), meta: { title: '账单', permKey: 'menu.tenant.invoice' } },
  { path: 'access', name: 'WhTenantAccess', component: () => import('@/views/tenant/access/index.vue'), meta: { title: '访问设置', permKey: 'menu.tenant.access' } },
  { path: 'restricted', name: 'WhTenantRestricted', component: () => import('@/views/workbench/restricted/index.vue'), meta: { title: '受限电话', permKey: 'menu.tenant.restricted' } }
]

/**
 * 平台运营端：我方运营使用（可跨租户，仅白名单可见）
 */
const platformRoutes = [
  { path: 'overview', name: 'WhPlatformOverview', component: () => import('@/views/admin/overview/index.vue'), meta: { title: '运营概览', permKey: 'menu.platform.overview' } },
  { path: 'tenant', name: 'WhPlatformTenant', component: () => import('@/views/admin/tenant/index.vue'), meta: { title: '租户管理', permKey: 'menu.platform.tenant' } },
  { path: 'account', name: 'WhPlatformAccount', component: () => import('@/views/admin/account/index.vue'), meta: { title: '云账号与线路', permKey: 'menu.platform.account' } },
  { path: 'line', name: 'WhPlatformLine', component: () => import('@/views/admin/line/index.vue'), meta: { title: '线路管理', permKey: 'menu.platform.line' } },
  { path: 'app', name: 'WhPlatformApp', component: () => import('@/views/admin/app/index.vue'), meta: { title: '应用与坐席分配', permKey: 'menu.platform.app' } },
  { path: 'seat', name: 'WhPlatformSeat', component: () => import('@/views/admin/seat/index.vue'), meta: { title: '坐席总览', permKey: 'menu.platform.seat' } },
  { path: 'auth', name: 'WhPlatformAuth', component: () => import('@/views/admin/auth/index.vue'), meta: { title: '跨租户授权', permKey: 'menu.platform.auth' } },
  { path: 'rule', name: 'WhPlatformRule', component: () => import('@/views/admin/rule/index.vue'), meta: { title: '计费规则', permKey: 'menu.platform.rule' } },
  { path: 'usage', name: 'WhPlatformUsage', component: () => import('@/views/admin/usage/index.vue'), meta: { title: '用量与对账', permKey: 'menu.platform.usage' } },
  { path: 'postcall', name: 'WhPlatformPostcall', component: () => import('@/views/admin/postcall/index.vue'), meta: { title: '后处理队列', permKey: 'menu.platform.postcall' } },
  { path: 'recharge', name: 'WhPlatformRecharge', component: () => import('@/views/admin/recharge/index.vue'), meta: { title: '充值管理', permKey: 'menu.platform.recharge' } },
  { path: 'invoice', name: 'WhPlatformInvoice', component: () => import('@/views/admin/invoice/index.vue'), meta: { title: '账单', permKey: 'menu.platform.invoice' } },
  { path: 'config', name: 'WhPlatformConfig', component: () => import('@/views/admin/config/index.vue'), meta: { title: '系统配置', permKey: 'menu.platform.config' } },
  { path: 'access', name: 'WhPlatformAccess', component: () => import('@/views/admin/access/index.vue'), meta: { title: '角色管理', permKey: 'menu.platform.access' } },
  { path: 'cli', name: 'WhPlatformCli', component: () => import('@/views/admin/cli/index.vue'), meta: { title: 'CLI 分析通道', permKey: 'menu.platform.cli' } }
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
    path: '/no-permission',
    name: 'WhNoPermission',
    component: () => import('@/views/error/no-permission.vue'),
    meta: { title: '无访问权限' }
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
 * 工作台里第一个有权限的页面；全部无权限时返回空
 */
function firstAllowedWorkbenchPath() {
  const hit = workbenchRoutes.find(route => !route.meta.permKey || hasPerm(route.meta.permKey))
  return hit ? '/workbench/' + hit.path : ''
}

/**
 * 全局守卫：
 * 1) ERP 入口只带一次性 code（兼容期仍接受旧 token，但只用于当次换发，不落浏览器）；
 * 2) 未登录跳登录页；
 * 3) 运营/企业后台校验身份；
 * 4) 每个页面（工作台 10 个 + 管理端）都校验菜单权限，fail-close。
 */
router.beforeEach(async (to, from, next) => {
  const entryCode = to.query && (to.query.code || to.query.token)
  if (entryCode) {
    const legacyToken = !to.query.code
    // 先抹掉地址栏参数，再做换发，减少令牌在 URL/历史里停留的时间
    stripEntryFromUrl(to.path)
    await exchangeEntry(entryCode, legacyToken)
    const query = Object.assign({}, to.query)
    delete query.code
    delete query.token
    next({ path: to.path, query, replace: true })
    return
  }
  if (to.path !== '/login' && !hasSession()) {
    const isOps = to.path.indexOf('/platform') === 0 || to.path.indexOf('/admin') === 0
    next({ path: '/login', query: isOps ? { scope: 'ops' } : {} })
    return
  }
  if (to.path === '/login' || to.path === '/no-permission') {
    next()
    return
  }

  const userinfo = await ensureUserinfo()
  // 运营后台只对平台运营白名单开放；运营账号默认落在企业后台，由侧栏入口进运营后台
  if (to.path.indexOf('/platform') === 0 || to.path.indexOf('/admin') === 0) {
    if (!userinfo || !userinfo.platformAdmin) {
      next('/workbench/home')
      return
    }
  }
  // 企业后台的「企业管理」只对企业管理员（租户超管/总经理/管理员）开放
  if (to.path.indexOf('/tenant') === 0) {
    if (!userinfo || !userinfo.tenantAdmin) {
      next('/workbench/home')
      return
    }
  }

  const permKey = to.meta && to.meta.permKey
  if (permKey && !hasPerm(permKey)) {
    const fallback = firstAllowedWorkbenchPath()
    if (fallback && fallback !== to.path) {
      ElMessage.warning('当前账号未开通该页面权限，已返回可访问页面')
      next(fallback)
      return
    }
    ElMessage.error('当前账号没有访问工作台的权限，请联系管理员在「访问设置」中授权')
    // F2 关闭默认菜单后会话仍然有效，停在无权限页引导授权，不再裸跳登录
    next('/no-permission')
    return
  }
  next()
})

router.afterEach(to => {
  const base = '久火云呼'
  document.title = to.meta && to.meta.title ? to.meta.title + ' - ' + base : base
})

export default router
