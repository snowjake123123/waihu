/**
 * 外呼平台菜单 / 按钮权限
 * <p>
 * 权限标识由「端 + 模块 + 动作」组成：
 * menu.platform.tenant / btn.platform.tenant.assignApp
 * menu.tenant.auth / btn.tenant.auth.create
 * 角色权限配置页直接复用这里的树，避免前后端各维护一份清单。
 */

export const SCOPE_PLATFORM = 'PLATFORM'
export const SCOPE_TENANT = 'TENANT'

/**
 * 工作台菜单权限键（单一来源：路由守卫、侧栏过滤、角色权限树共用）
 */
export const WORKBENCH_MENU_KEYS = {
  home: 'menu.workbench.home',
  task: 'menu.workbench.task',
  record: 'menu.workbench.record',
  restricted: 'menu.workbench.restricted',
  script: 'menu.workbench.script',
  dashboard: 'menu.workbench.dashboard',
  analysis: 'menu.workbench.analysis',
  requirement: 'menu.workbench.requirement',
  summary: 'menu.workbench.summary',
  reply: 'menu.workbench.reply'
}

export const PERM_TREE = {
  PLATFORM: [
    {
      group: '平台运营',
      key: 'menu.platform.overview',
      title: '运营概览',
      buttons: []
    },
    {
      group: '平台运营',
      key: 'menu.platform.tenant',
      title: '租户管理',
      buttons: [
        { key: 'btn.platform.tenant.refresh', title: '刷新' },
        { key: 'btn.platform.tenant.assignApp', title: '分配应用/坐席' },
        { key: 'btn.platform.tenant.auth', title: '跨租户授权' }
      ]
    },
    {
      group: '平台运营',
      key: 'menu.platform.account',
      title: '云账号与线路',
      buttons: [
        { key: 'btn.platform.account.create', title: '新增' },
        { key: 'btn.platform.account.edit', title: '编辑' },
        { key: 'btn.platform.account.delete', title: '删除' }
      ]
    },
    {
      group: '平台运营',
      key: 'menu.platform.line',
      title: '线路管理',
      buttons: [
        { key: 'btn.platform.line.add', title: '新增线路' },
        { key: 'btn.platform.line.edit', title: '编辑线路' },
        { key: 'btn.platform.line.del', title: '删除线路' },
        { key: 'btn.platform.line.probe', title: '手动拨测' },
        { key: 'btn.platform.line.switch', title: '主备切换/回切' },
        { key: 'btn.platform.line.rate', title: '维护费率' },
        { key: 'btn.platform.line.bind', title: '绑定坐席/任务' }
      ]
    },
    {
      group: '平台运营',
      key: 'menu.platform.app',
      title: '应用与坐席分配',
      buttons: [
        { key: 'btn.platform.app.create', title: '分配应用' },
        { key: 'btn.platform.app.edit', title: '编辑' },
        { key: 'btn.platform.app.delete', title: '删除' }
      ]
    },
    {
      group: '平台运营',
      key: 'menu.platform.seat',
      title: '坐席总览',
      buttons: []
    },
    {
      group: '平台运营',
      key: 'menu.platform.auth',
      title: '跨租户授权',
      buttons: [
        { key: 'btn.platform.auth.create', title: '新增授权' },
        { key: 'btn.platform.auth.edit', title: '编辑' },
        { key: 'btn.platform.auth.delete', title: '删除' }
      ]
    },
    {
      group: '计费与收入',
      key: 'menu.platform.rule',
      title: '计费规则',
      buttons: [
        { key: 'btn.platform.rule.create', title: '新增' },
        { key: 'btn.platform.rule.edit', title: '编辑' },
        { key: 'btn.platform.rule.delete', title: '删除' }
      ]
    },
    {
      group: '计费与收入',
      key: 'menu.platform.usage',
      title: '用量与对账',
      buttons: [{ key: 'btn.platform.usage.backfill', title: '补账' }]
    },
    {
      group: '计费与收入',
      key: 'menu.platform.invoice',
      title: '账单',
      buttons: [
        { key: 'btn.platform.invoice.generate', title: '生成账单' },
        { key: 'btn.platform.invoice.snapshot', title: '规则快照' },
        { key: 'btn.platform.invoice.pay', title: '收款确认' }
      ]
    },
    {
      group: '产品与配置',
      key: 'menu.platform.config',
      title: '系统配置',
      buttons: [{ key: 'btn.platform.config.save', title: '保存配置' }]
    },
    {
      group: '产品与配置',
      key: 'menu.platform.access',
      title: '角色管理',
      buttons: [
        { key: 'btn.platform.access.save', title: '保存授权' },
        { key: 'btn.platform.access.user', title: '选择用户' },
        { key: 'btn.platform.access.perm', title: '分配权限' }
      ]
    },
    {
      group: '产品与配置',
      key: 'menu.platform.cli',
      title: 'CLI 分析通道',
      buttons: [
        { key: 'btn.platform.cli.query', title: '查询' },
        { key: 'btn.platform.cli.copy', title: '复制 cURL' }
      ]
    },
    {
      group: '运营支撑',
      key: 'menu.platform.postcall',
      title: '后处理队列',
      buttons: [
        { key: 'btn.platform.postcall.retry', title: '重试' },
        { key: 'btn.platform.postcall.skip', title: '跳过' }
      ]
    },
    {
      group: '计费与收入',
      key: 'menu.platform.recharge',
      title: '充值管理',
      buttons: [
        { key: 'btn.platform.recharge.create', title: '登记充值' },
        { key: 'btn.platform.recharge.confirm', title: '确认到账' }
      ]
    }
  ],
  TENANT: [
    {
      group: '坐席工作台',
      key: WORKBENCH_MENU_KEYS.home,
      title: '坐席工作台',
      buttons: []
    },
    {
      group: '坐席工作台',
      key: WORKBENCH_MENU_KEYS.task,
      title: '外呼任务',
      buttons: []
    },
    {
      group: '坐席工作台',
      key: WORKBENCH_MENU_KEYS.record,
      title: '通话记录',
      buttons: []
    },
    {
      group: '坐席工作台',
      key: WORKBENCH_MENU_KEYS.restricted,
      title: '受限电话',
      buttons: []
    },
    {
      group: '坐席工作台',
      key: WORKBENCH_MENU_KEYS.script,
      title: '话术文档',
      buttons: []
    },
    {
      group: '坐席工作台',
      key: WORKBENCH_MENU_KEYS.dashboard,
      title: '管理看板',
      buttons: []
    },
    {
      group: '坐席工作台',
      key: WORKBENCH_MENU_KEYS.analysis,
      title: '问题库',
      buttons: []
    },
    {
      group: '坐席工作台',
      key: WORKBENCH_MENU_KEYS.requirement,
      title: '需求池',
      buttons: []
    },
    {
      group: '坐席工作台',
      key: WORKBENCH_MENU_KEYS.summary,
      title: '外呼日小结',
      buttons: []
    },
    {
      group: '坐席工作台',
      key: WORKBENCH_MENU_KEYS.reply,
      title: '企微回复',
      buttons: []
    },
    {
      group: '企业运营',
      key: 'menu.tenant.overview',
      title: '企业概览',
      buttons: [
        { key: 'btn.tenant.overview.auth', title: '坐席与授权' },
        { key: 'btn.tenant.overview.invoice', title: '查看账单' }
      ]
    },
    {
      group: '企业运营',
      key: 'menu.tenant.auth',
      title: '坐席与授权',
      buttons: [
        { key: 'btn.tenant.auth.create', title: '新增授权' },
        { key: 'btn.tenant.auth.edit', title: '编辑' },
        { key: 'btn.tenant.auth.delete', title: '删除' }
      ]
    },
    {
      group: '企业运营',
      key: 'menu.tenant.seat',
      title: '坐席管理',
      buttons: [
        { key: 'btn.tenant.seat.add', title: '新增坐席' },
        { key: 'btn.tenant.seat.edit', title: '编辑/启停/改号' },
        { key: 'btn.tenant.seat.del', title: '删除坐席' },
        { key: 'btn.tenant.seat.skill', title: '技能组管理' },
        { key: 'btn.tenant.seat.force', title: '强制下线/小休' }
      ]
    },
    {
      group: '企业运营',
      key: 'menu.tenant.app',
      title: '我的应用',
      buttons: []
    },
    {
      group: '企业运营',
      key: 'menu.tenant.access',
      title: '访问设置',
      buttons: [
        { key: 'btn.tenant.access.save', title: '保存授权' },
        { key: 'btn.tenant.access.user', title: '选择用户' },
        { key: 'btn.tenant.access.perm', title: '分配权限' }
      ]
    },
    {
      group: '企业运营',
      key: 'menu.tenant.restricted',
      title: '受限电话',
      buttons: []
    },
    {
      group: '费用中心',
      key: 'menu.tenant.usage',
      title: '用量流水',
      buttons: [
        { key: 'btn.tenant.usage.search', title: '查询' },
        { key: 'btn.tenant.usage.reset', title: '重置' }
      ]
    },
    {
      group: '费用中心',
      key: 'menu.tenant.invoice',
      title: '账单',
      buttons: [
        { key: 'btn.tenant.invoice.search', title: '查询' },
        { key: 'btn.tenant.invoice.reset', title: '重置' }
      ]
    }
  ]
}

const STORAGE_KEY = 'wh_platform_perm_scope'

/**
 * 当前端：运营后台页面在 /platform 下，其余按企业管理端处理
 */
export function detectScope(path) {
  const p = path || (typeof window !== 'undefined' ? window.location.pathname : '')
  return p && p.indexOf('/platform') === 0 ? SCOPE_PLATFORM : SCOPE_TENANT
}

/**
 * 写入 userinfo 返回的权限
 * <p>
 * 后端对内置管理员下发 { unrestricted: true }，表示该端不做菜单限制；
 * 其余账号下发明确的菜单/按钮集合；缺失该端配置时按「拒绝」处理（fail-close）。
 */
export function setPerms(perms) {
  if (typeof localStorage === 'undefined') return
  const scopeMap = perms || {}
  localStorage.setItem(STORAGE_KEY, JSON.stringify({
    PLATFORM: normalizeScopePerm(scopeMap.PLATFORM),
    TENANT: normalizeScopePerm(scopeMap.TENANT)
  }))
}

function normalizeScopePerm(perm) {
  if (!perm) {
    return null
  }
  if (perm.unrestricted === true) {
    return { unrestricted: true, menus: [], buttons: [] }
  }
  if (!Array.isArray(perm.menus)) {
    return null
  }
  return {
    unrestricted: false,
    menus: perm.menus.slice(),
    buttons: Array.isArray(perm.buttons) ? perm.buttons.slice() : []
  }
}

export function getPerms(scope) {
  if (typeof localStorage === 'undefined') return null
  try {
    const raw = JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}')
    return raw[scope] || null
  } catch (e) {
    return null
  }
}

export function clearPerms() {
  if (typeof localStorage === 'undefined') return
  localStorage.removeItem(STORAGE_KEY)
}

/**
 * 当前端是否不受菜单限制（仅后端显式下发的内置管理员）
 */
export function isUnrestricted(scope) {
  const perm = getPerms(scope)
  return !!(perm && perm.unrestricted === true)
}

/**
 * 是否有某个权限：fail-close —— 该端未配置、权限未加载或键未授予，一律拒绝
 */
export function hasPerm(key) {
  if (!key) return false
  const scope = String(key).indexOf('menu.platform.') === 0 || String(key).indexOf('btn.platform.') === 0
    ? SCOPE_PLATFORM
    : SCOPE_TENANT
  const perm = getPerms(scope)
  if (!perm) return false
  if (perm.unrestricted === true) return true
  return perm.menus.indexOf(key) >= 0 || perm.buttons.indexOf(key) >= 0
}

/**
 * 按权限过滤菜单（传 group/items 结构的菜单数组）；未配置权限时返回空列表
 */
export function filterMenus(menus, scope) {
  const perm = getPerms(scope)
  if (!perm) return []
  if (perm.unrestricted === true) return menus
  return menus
    .map(sec => Object.assign({}, sec, {
      items: (sec.items || []).filter(item => !item.permKey || perm.menus.indexOf(item.permKey) >= 0)
    }))
    .filter(sec => sec.items.length > 0)
}

/**
 * 按权限过滤平铺菜单（工作台等）；未配置权限时返回空列表
 */
export function filterMenuItems(items, scope) {
  const perm = getPerms(scope)
  if (!perm) return []
  if (perm.unrestricted === true) return items
  return items.filter(item => !item.permKey || perm.menus.indexOf(item.permKey) >= 0)
}

/**
 * v-perm 指令：无权限时移除元素
 * 用法 <el-button v-perm="'btn.platform.account.create'">新增</el-button>
 */
export const permDirective = {
  mounted(el, binding) {
    if (hasPerm(binding.value)) return
    if (el.parentNode) {
      el.parentNode.removeChild(el)
    }
  }
}
