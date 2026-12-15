import request from '@/utils/request'

// 分页查询岗位列表
export function queryPostListApi(data) {
  return request({
    url: '/build/in/post/page',
    method: 'post',
    data,
  })
}

// 新增岗位
export function insertPostApi(data) {
  return request({
    url: '/build/in/post/insert',
    method: 'post',
    data,
  })
}

// 修改岗位
export function updatePostApi(data) {
  return request({
    url: '/build/in/post/update',
    method: 'post',
    data,
  })
}

// 查询岗位详情
export function queryPostDetailApi(PostId) {
  return request({
    url: `/build/in/post/detail/${PostId}`,
    method: 'get',
  })
}

// 批量删除岗位
export function deletePostApi(data) {
  return request({
    url: '/build/in/post/delete',
    method: 'post',
    data,
  })
}

// 岗位不分页列表
export function queryAllPostApi() {
  return request({
    url: '/build/in/post/all',
    method: 'get',
  })
}
