import request from '@/utils/request'

// 查询菜单列表
export function listMenu() {
  return request({
    url: '/menu/list',
    method: 'get',
  })
}

// 查询所有可配置字段方案的菜单
export function listMenuForScheme() {
  return request({
    url: '/menu/list_for_scheme',
    method: 'get',
  })
}

// 查询菜单详细
export function getMenuDetail(menuId) {
  return request({
    url: `/menu/get/${menuId}`,
    method: 'get'
  })
}

// 新增菜单
export function addMenu(data) {
  return request({
    url: '/menu/insert',
    method: 'post',
    data
  })
}

// 修改菜单
export function updateMenu(data) {
  return request({
    url: '/menu/update',
    method: 'post',
    data
  })
}

// 删除菜单
export function delMenu(data) {
  return request({
    url: '/menu/delete',
    method: 'post',
    data
  })
}

// 批量删除菜单
export function batchDeleteMenuApi(data) {
  return request({
    url: '/menu/deleteIds',
    method: 'post',
    data
  })
}

// 查询租户菜单
export function tenantMenuList() {
  return request({
    url: '/menu/tenantMenuList',
    method: 'get'
  })
}

// 查询一级菜单下的子菜单(单据管理用)
export function queryMenuListByFirst(id) {
  return request({
    url: `/menu/list_by_first/${id}`,
    method: 'post'
  })
}

// 查询可分配权限的菜单
export function queryUserMenuList() {
  return request({
    url: '/menu/userMenuList',
    method: 'get'
  })
}

// 查询功能组列表
export function queryMenuGroupListApi() {
  return request({
    url: '/sys/menuGroup/list',
    method: 'get'
  })
}

// 新增功能组
export function addMenuGroupApi(data) {
  return request({
    url: '/sys/menuGroup/save',
    method: 'post',
    data
  })
}

// 修改功能组
export function updateMenuGroupApi(data) {
  return request({
    url: '/sys/menuGroup/edit',
    method: 'post',
    data
  })
}

// 批量删除功能组
export function deleteMenuGroupApi(data) {
  return request({
    url: '/sys/menuGroup/batch',
    method: 'post',
    data
  })
}

// 查询功能组详情
export function queryMenuGroupDetail(groupId) {
  return request({
    url: `/sys/menuGroup/${groupId}`,
    method: 'get'
  })
}
