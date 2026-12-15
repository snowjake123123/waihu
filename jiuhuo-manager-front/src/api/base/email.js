import request from '@/utils/request'

// 品牌分页列表
export function queryBrandList(data) {
  return request({
    url: '/sysdata/mailBrand/page',
    method: 'post',
    data,
  })
}

// 新增品牌
export function addBrandApi(data) {
  return request({
    url: '/sysdata/mailBrand/insert',
    method: 'post',
    data,
  })
}

// 修改品牌
export function updateBrandApi(data) {
  return request({
    url: '/sysdata/mailBrand/update',
    method: 'post',
    data,
  })
}

// 删除品牌
export function deleteBrandApi(data) {
  return request({
    url: '/sysdata/mailBrand/delete',
    method: 'post',
    data,
  })
}

// 查询品牌详情
export function queryBrandDetail(id) {
  return request({
    url: `/sysdata/mailBrand/detail/${id}`,
    method: 'get',
  })
}

// 建档例外/限制建档分页查询
export function queryExpectionList(type, data) {
  return request({
    url: `/sysdata/mailaccount/setting/page/${type}`,
    method: 'post',
    data,
  })
}

// 新增建档例外/限制建档
export function addExpectionApi(data) {
  return request({
    url: '/sysdata/mailaccount/setting/insert',
    method: 'post',
    data,
  })
}

// 删除建档例外/限制建档
export function deleteExpectionApi(data) {
  return request({
    url: '/sysdata/mailaccount/setting/delete',
    method: 'post',
    data,
  })
}

// 修改建档例外/限制建档
export function updateExpectionApi(data) {
  return request({
    url: '/sysdata/mailaccount/setting/update',
    method: 'post',
    data,
  })
}

// 查询建档例外/限制建档详情
export function queryExpectionDetail(id) {
  return request({
    url: `/sysdata/mailaccount/setting/detail/${id}`,
    method: 'get',
  })
}
