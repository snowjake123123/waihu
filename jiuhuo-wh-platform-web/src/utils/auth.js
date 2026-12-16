/**
 * 登录态存储
 * <p>
 * 令牌由 ERP 签发，但浏览器端不再保存令牌：入口只带一次性 code，前端用它换发
 * 一个 HttpOnly 会话 Cookie（WH_SESSION），这里仅保留一个不含敏感信息的登录标记，
 * 供路由守卫判断是否需要重新走 ERP 入口。
 */
const SESSION_KEY = 'wh_platform_session'
const ENTRY_KEY = 'wh_platform_entry'
const ADMIN_KEY = 'wh_platform_admin'

export function hasSession() {
  return localStorage.getItem(SESSION_KEY) === '1'
}

export function markSession() {
  localStorage.setItem(SESSION_KEY, '1')
}

export function clearSession() {
  localStorage.removeItem(SESSION_KEY)
}

/**
 * 管理端权限标记（平台运营白名单）
 * '1' 有权限；'0' 无权限
 */
export function setPlatformAdminFlag(flag) {
  localStorage.setItem(ADMIN_KEY, flag ? '1' : '0')
}

/**
 * ERP 入口地址，用于未登录时引导用户回去登录
 */
export function getErpEntry() {
  return localStorage.getItem(ENTRY_KEY) || window.location.origin.replace(':8083', ':8082')
}
