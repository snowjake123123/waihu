import http from '@/utils/request'

// 查询角色列表
export function listRole(data) {
  return http({
    url: '/build/in/role/page',
    method: 'post',
    data
  })
}

// 删除角色
export function delRole(params) {
  return http({
    url: '/build/in/role/delete',
    method: 'post',
    params,
  })
}

// 启用 禁用
export function enableOrDisableRoleAPI(data) {
  return http({
    url: '/build/in/role/update/status',
    method: 'post',
    data
  })
}

// 新增角色
export function addRoleApi(data) {
  return http({
    url: '/build/in/role/insert',
    method: 'post',
    data
  })
}

// 修改角色
export function updateRoleApi(data) {
  return http({
    url: '/build/in/role/update',
    method: 'post',
    data
  })
}

// 查询角色详情(包含菜单权限)
export function queryRoleDetail(roleId) {
  return http({
    url: `/build/in/role/get/${roleId}`,
    method: 'get',
  })
}

/** *********************************角色授权*************************** */

// 根据角色id查询数据权限
export function queryDataScopeByRoleId(roleId) {
  return http({
    url: `/build/in/role/permission/${roleId}`,
    method: 'get',
  })
}

// 保存角色菜单权限
export function saveRolePermission(data) {
  return http({
    url: '/build/in/role/saveRoleMenu',
    method: 'post',
    data
  })
}

// 根据角色和菜单查询字段权限
export function getFieldByRoleMenu(roleId, menuId) {
  return http({
    url: `/build/in/role/field/${roleId}/${menuId}`,
    method: 'post',
  })
}

// 字段授权
export function saveFieldPermission(data) {
  return http({
    url: '/build/in/role/saveRoleField',
    method: 'post',
    data
  })
}

// 保存角色例外数据权限
export function saveExceptDataScope(data) {
  return http({
    url: '/build/in/role/saveRoleMenu/permission',
    method: 'post',
    data,
  })
}

// 根据角色、菜单查询例外数据权限
export function getExceptDataByMenu(roleId, menuId) {
  return http({
    url: `/build/in/role/permission/menu/${roleId}/${menuId}`,
    method: 'get',
  })
}
