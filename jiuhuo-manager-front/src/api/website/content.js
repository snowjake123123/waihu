import request from '@/utils/request'

// 分类-----------------------------------------------------
// 分类不分页
export function getClassifyListApi(data) {
  return request({
    url: '/owm/mContentCategory/list',
    method: 'post',
    data,
  })
}

// 分类分页
export function getClassifyPageApi(data) {
  return request({
    url: '/owm/mContentCategory/page',
    method: 'post',
    data,
  })
}

// 新增分类
export function addClassifyApi(data) {
  return request({
    url: '/owm/mContentCategory/insert',
    method: 'post',
    data,
  })
}

// 修改分类
export function updateClassifyApi(data) {
  return request({
    url: '/owm/mContentCategory/update',
    method: 'post',
    data,
  })
}

// 删除分类
export function delClassifyApi(data) {
  return request({
    url: '/owm/mContentCategory/delete',
    method: 'post',
    data,
  })
}

// 详情
export function getClassifyDetailApi(id) {
  return request({
    url: '/owm/mContentCategory/detail/' + id,
    method: 'get',
  })
}

// 内容--------------------------------
// 内容列表
export function getContentListApi(params) {
  return request({
    url: '/owm/mContent/list',
    method: 'post',
    params
  })
}
// 内容分页
export function getContentPageApi(data) {
  return request({
    url: '/owm/mContent/page',
    method: 'post',
    data,
  })
}
// 发布内容
export function publishContentApi(data) {
  return request({
    url: '/owm/mContent/publish',
    method: 'post',
    data,
  })
}
// 草稿内容
export function draftContentApi(data) {
  return request({
    url: '/owm/mContent/manuscript',
    method: 'post',
    data,
  })
}
// 删除内容
export function delContentApi(data) {
  return request({
    url: '/owm/mContent/delete',
    method: 'post',
    data,
  })
}
// 内容详情
export function getContentDetailApi(id) {
  return request({
    url: '/owm/mContent/detail/' + id,
    method: 'get',
  })
}
