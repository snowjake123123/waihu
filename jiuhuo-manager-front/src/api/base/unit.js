import request from '@/utils/request'

// 分页查询计量单位列表
export function listUnit(data) {
  return request({
    url: '/sysdata/meteringUnit/page',
    method: 'post',
    data
  })
}
// 查询全部计量单位
export function allUnit(data) {
  return request({
    url: '/sysdata/meteringUnit/list',
    method: 'post',
    data: {
      ...data,
      unitStatus: 0,
    }
  })
}
// 新增计量单位
export function addUnit(data) {
  return request({
    url: '/sysdata/meteringUnit/insert',
    method: 'post',
    data
  })
}
// 修改计量单位
export function updateUnit(data) {
  return request({
    url: '/sysdata/meteringUnit/update',
    method: 'post',
    data
  })
}
// 批量删除计量单位
export function delUnit(data) {
  return request({
    url: '/sysdata/meteringUnit/delete',
    method: 'post',
    data
  })
}
// 启用或禁用计量单位
export function enableOrDisableUnit(data) {
  return request({
    url: '/sysdata/meteringUnit/enableOrDisable',
    method: 'post',
    data
  })
}
// 查询计量单位
export function getUnitDetail(unitId) {
  return request({
    url: `/sysdata/meteringUnit/detail/${unitId}`,
    method: 'get',
  })
}
