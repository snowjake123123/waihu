import request from '@/utils/request'

// 查询菜单列表
export function listMenu() {
  return request({
    url: '/mgr/menu/list',
    method: 'get',
  })
}

// 查询菜单详细
export function getMenuDetail(menuId) {
  return request({
    url: `/mgr/menu/get/${menuId}`,
    method: 'get'
  })
}

// 新增菜单
export function addMenu(data) {
  return request({
    url: '/mgr/menu/insert',
    method: 'post',
    data
  })
}

// 修改菜单
export function updateMenu(data) {
  return request({
    url: '/mgr/menu/update',
    method: 'post',
    data
  })
}

// 批量删除菜单
export function batchDeleteMenuApi(data) {
  return request({
    url: '/mgr/menu/deleteIds',
    method: 'post',
    data
  })
}

// 查询可授权菜单列表
export function queryUserMenuListApi() {
  return request({
    url: '/mgr/menu/userMenuList',
    method: 'get',
  })
}
