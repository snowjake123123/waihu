import request from '@/utils/request'

// 分页查询试用记录列表
export function queryTryPageApi(data) {
  return request({
    url: '/owm/mTryOutRecord/page',
    method: 'post',
    data,
  })
}

// 处理试用记录
export function handleTryApi(data) {
  return request({
    url: '/owm/mTryOutRecord/handle',
    method: 'post',
    data,
  })
}
