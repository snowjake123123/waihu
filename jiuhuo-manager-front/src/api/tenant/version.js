import request from '@/utils/request'

// 分页查询版本列表
export function getVersionList() {
  return request({
    url: '/sysPvMenu/page',
    method: 'get',
  })
}

// 查询版本详情
export function getVersionDetail(id) {
  return request({
    url: `/sysPvMenu/detail/${id}`,
    method: 'get'
  })
}

// 版本菜单配置
export function versionConfig(data) {
  return request({
    url: '/sysPvMenu/config',
    method: 'post',
    data
  })
}

// 根据版本id查询一级菜单
export function getMenuByVersionId(params) {
  return request({
    url: '/sysPvMenu/firstLevelMenuListByPvId',
    method: 'get',
    params
  })
}

