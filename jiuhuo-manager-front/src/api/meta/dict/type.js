import request from '@/utils/request'

// 查询字典类型列表
export function listType(query) {
  return request({
    url: '/dict/type/list',
    method: 'get',
    params: query
  })
}

// 查询字典类型详细
export function getType(dictId) {
  return request({
    url: `/dict/type/detail/${dictId}`,
    method: 'get'
  })
}

// 新增字典类型
export function addType(data) {
  return request({
    url: '/dict/type',
    method: 'post',
    data: data
  })
}

// 修改字典类型
export function updateType(data) {
  return request({
    url: '/dict/type',
    method: 'put',
    data: data
  })
}

// 删除字典类型
export function delType(dictIds) {
  return request({
    url: `/dict/type/delete/${dictIds}`,
    method: 'delete'
  })
}

// 刷新字典缓存
export function refreshCache() {
  return request({
    url: '/dict/type/refreshCache',
    method: 'delete'
  })
}

// 获取字典选择框列表
export function optionselect() {
  return request({
    url: '/dict/type/optionselect',
    method: 'get'
  })
}
