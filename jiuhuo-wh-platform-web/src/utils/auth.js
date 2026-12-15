/**
 * 登录态存储
 * 令牌由 ERP 签发（与 ERP 共用同一用户体系），平台只负责携带与传递
 */
const TOKEN_KEY = 'wh_platform_token'
const ENTRY_KEY = 'wh_platform_entry'
const ADMIN_KEY = 'wh_platform_admin'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token)
  }
}

export function removeToken() {
  localStorage.removeItem(TOKEN_KEY)
}

/**
 * 管理端权限标记（平台运营白名单）
 * 空表示尚未校验；'1' 有权限；'0' 无权限
 */
export function getPlatformAdminFlag() {
  return localStorage.getItem(ADMIN_KEY)
}

export function setPlatformAdminFlag(flag) {
  localStorage.setItem(ADMIN_KEY, flag ? '1' : '0')
}

/**
 * ERP 入口地址，用于未登录时引导用户回去登录
 */
export function getErpEntry() {
  return localStorage.getItem(ENTRY_KEY) || window.location.origin.replace(':8083', ':8082')
}
