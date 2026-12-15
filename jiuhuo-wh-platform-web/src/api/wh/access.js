import request from '@/utils/request'

const PREFIX = '/wh/access'

/** 角色授权列表（scope=PLATFORM 运营后台 / TENANT 企业管理） */
export function getRoleAccessListAPI(params) {
  return request({ url: PREFIX + '/roles', method: 'get', params })
}

/** 指定角色下的用户（含是否已勾选） */
export function getRoleAccessUsersAPI(params) {
  return request({ url: PREFIX + '/role-users', method: 'get', params })
}

/** 保存角色授权：角色开关 + 角色下用户勾选 */
export function saveRoleAccessAPI(data) {
  return request({ url: PREFIX + '/save', method: 'post', data })
}

/** 指定角色已配置的菜单与按钮权限 */
export function getRolePermsAPI(params) {
  return request({ url: PREFIX + '/role-perms', method: 'get', params })
}

/** 保存角色菜单与按钮权限 */
export function saveRolePermsAPI(data) {
  return request({ url: PREFIX + '/save-perms', method: 'post', data })
}
