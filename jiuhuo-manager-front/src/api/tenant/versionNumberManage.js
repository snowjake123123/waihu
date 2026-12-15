/*
 * @Author: wenlong.ma
 * @Date: 2024-09-25 09:58:17
 * @LastEditors: wenlong.ma
 * @LastEditTime: 2024-10-15 16:32:42
 * @Description: If you have any questions or need further information, please contact our official representative Zhang Gai.
 * @FilePath: \jiuhuo-manager-front\src\api\tenant\versionNumberManage.js
 */
import request from '@/utils/request'

// 分页查询版本号列表
export function getVersionNumberPageApi(data) {
  return request({
    url: '/product/versionNumber/page',
    method: 'post',
    data
  })
}

// 查询版本号列表
export function getVersionNumberListApi(data) {
  return request({
    url: '/product/versionNumber/list',
    method: 'post',
    data
  })
}

// 查询版本号详情
export function getVersionNumberDetailApi(id) {
  return request({
    url: `/product/versionNumber/${id}`,
    method: 'get'
  })
}

// 版本号新增
export function insertVersionNumberApi(data) {
  return request({
    url: '/product/versionNumber/insert',
    method: 'post',
    data
  })
}

// 版本号修改
export function updatetVersionNumberApi(data) {
  return request({
    url: '/product/versionNumber/update',
    method: 'post',
    data
  })
}

// 版本号删除
export function deleteVersionNumberApi(data) {
  return request({
    url: '/product/versionNumber/delete',
    method: 'post',
    data
  })
}

// 版本号同步
export function syncVersionNumberApi(softVersion, appVersion) {
  return request({
    url: `/product/versionNumber/sync/${softVersion}/${appVersion}`,
    method: 'get',
  })
}
