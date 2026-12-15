import request from '@/utils/request'

// 分页查询方案
export function queryFieldList(data) {
  return request({
    url: '/metadata/sys_field/page',
    method: 'post',
    data
  })
}

// 删除方案
export function deleteField(data) {
  return request({
    url: '/metadata/sys_field/delete',
    method: 'post',
    data
  })
}

// 查询方案详情
export function querySchemeDetail(id) {
  return request({
    url: `/metadata/sys_field/get/${id}`,
    method: 'post',
  })
}

// 保存方案
export function addUpdateField(data) {
  return request({
    url: '/metadata/sys_field/save',
    method: 'post',
    data
  })
}

// 复制方案到同单据页面
export function copyScheme(data) {
  return request({
    url: '/metadata/sys_field/copy',
    method: 'post',
    data
  })
}

// 查询字段配置
export function queryFieldConfigList(schemeId) {
  return request({
    url: `/metadata/sys_field/field/${schemeId}`,
    method: 'post',
  })
}

// 保存字段配置
export function saveFieldConfig(data) {
  return request({
    url: '/metadata/sys_field/field/save',
    method: 'post',
    data
  })
}

// 根据菜单id查询模块配置列表
export function queryModuleByMenuId(menuId) {
  return request({
    url: `/metadata/sys_bill/module/list/byMenu/${menuId}`,
    method: 'post'
  })
}
