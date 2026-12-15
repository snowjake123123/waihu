import request from '@/utils/request'
import mode from '@/utils/module'
const url = mode.module13 + '/template/'
// 消息管理---------------------------------------
// 新增
export function tempAdd(data) {
  return request({
    url: `${url}add`,
    method: 'post',
    data
  })
}
// 删除
export function tempDel(data) {
  return request({
    url: `${url}delete`,
    method: 'post',
    data
  })
}
// 查看
export function tempDetail(templateId) {
  return request({
    url: `${url}detail/${templateId}`,
    method: 'get',
  })
}

// 编辑
export function tempEdit(data) {
  return request({
    url: `${url}edit`,
    method: 'post',
    data
  })
}
// key列表
export function keyList() {
  return request({
    url: `${url}key/list`,
    method: 'get',
  })
}
// 列表
export function tempList(data) {
  return request({
    url: `${url}page`,
    method: 'post',
    data
  })
}





