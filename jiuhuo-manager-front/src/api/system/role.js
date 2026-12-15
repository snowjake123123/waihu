import request from '@/utils/request'

// 不分页查询角色列表
export function queryAllRoleListApi() {
  return request({
    url: '/mgr/role/list',
    method: 'post',
    data: {},
  })
}

// 查询角色列表
export function listRole(data) {
  return request({
    url: '/mgr/role/page',
    method: 'post',
    data
  })
}

// 删除角色
export function delRole(data) {
  return request({
    url: '/mgr/role/delete',
    method: 'post',
    data,
  })
}

// 启用 禁用
export function enableOrDisableRoleAPI(data) {
  return request({
    url: '/mgr/role/enableOrDisable',
    method: 'post',
    data
  })
}

// 新增/修改角色
export function addUpdateRoleApi(data) {
  return request({
    url: '/mgr/role/save',
    method: 'post',
    data
  })
}

// 查询角色详情
export function queryRoleDetail(roleId) {
  return request({
    url: `/mgr/role/detail/${roleId}`,
    method: 'post',
  })
}

// 给角色添加用户
export function addUserToRoleApi(data) {
  return request({
    url: '/mgr/role/addUser',
    method: 'post',
    data
  })
}

// 角色查询用户
export function queryUsrByRoleId(roleId) {
  return request({
    url: `/mgr/user/listByRoleId/${roleId}`,
    method: 'get',
  })
}

/** *********************************角色授权*************************** */

// 根据角色id查询菜单权限
export function queryPermiByRoleId(roleId) {
  return request({
    url: `/mgr/role/roleMenu/${roleId}`,
    method: 'get',
  })
}

// 保存角色菜单权限
export function saveRolePermission(data) {
  return request({
    url: '/mgr/role/saveRoleMenu',
    method: 'post',
    data
  })
}
