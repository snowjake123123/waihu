import request from '@/utils/request'

// 分页查询联系记录列表
export function queryContactPageApi(data) {
  return request({
    url: '/owm/mContactRecord/page',
    method: 'post',
    data,
  })
}

// 处理联系记录
export function handleContactApi(data) {
  return request({
    url: '/owm/mContactRecord/handle',
    method: 'post',
    data,
  })
}
