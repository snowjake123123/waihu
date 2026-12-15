import request from '@/utils/request'

// 查询城市tree
export function getAreaTree() {
  return request({
    url: '/area/city/tree',
    method: 'post',
  })
}

// 分页查询城市列表
export function queryCityList(params, data) {
  return request({
    url: '/area/city/list',
    method: 'post',
    params,
    data: data
  })
}

// 查询时区列表
export function queryTimeZoneList() {
  return request({
    url: '/area/time_zone',
    method: 'post',
  })
}

// 新增城市
export function addArea(data) {
  return request({
    url: '/area/city/add',
    method: 'post',
    data: data
  })
}

// 修改城市
export function updateArea(data) {
  return request({
    url: '/area/city/update',
    method: 'post',
    data: data
  })
}

// 批量删除城市
export function deleteArea(data) {
  return request({
    url: '/area/city/del',
    method: 'post',
    data: data
  })
}

// 查询城市详情
export function queryAreaDetail(id) {
  return request({
    url: '/area/city/' + id,
    method: 'get'
  })
}

// 查询中国国家地区
export function queryChinaList() {
  return request({
    url: '/area/chineseStates',
    method: 'post',
  })
}

/** ****************************大洲************************* */

// 大洲分页列表
export function queryContinentPage(params) {
  return request({
    url: '/area/continent/list',
    method: 'post',
    params,
  })
}

// 新增大洲
export function addContinentApi(data) {
  return request({
    url: '/area/continent/add',
    method: 'post',
    data,
  })
}

// 修改大洲
export function updateContinentApi(data) {
  return request({
    url: '/area/continent/update',
    method: 'post',
    data,
  })
}

// 删除大洲
export function delContinentApi(data) {
  return request({
    url: '/area/continent/del',
    method: 'post',
    data,
  })
}

// 查询大洲下拉列表
export function queryContinentSelect() {
  return request({
    url: '/area/continents/select',
    method: 'post',
  })
}

/** ****************************国家************************* */

// 国家分页列表
export function queryCountryPage(params) {
  return request({
    url: '/area/country/list',
    method: 'post',
    params,
  })
}

// 新增国家
export function addCountryApi(data) {
  return request({
    url: '/area/country/add',
    method: 'post',
    data,
  })
}

// 修改国家
export function updateCountryApi(data) {
  return request({
    url: '/area/country/update',
    method: 'post',
    data,
  })
}

// 删除国家
export function delCountryApi(data) {
  return request({
    url: '/area/country/del',
    method: 'post',
    data,
  })
}

// 查询国家下拉列表
export function queryCountrySelect(params) {
  return request({
    url: '/area/countries/select',
    method: 'post',
    params,
  })
}

// 获取全部国家(用于基础资料港口)
export function queryAllCountryToPort() {
  return request({
    url: '/area/country/all',
    method: 'post',
  })
}

/** ****************************省/州************************* */

// 省/州分页列表
export function queryProvincePage(params, data) {
  return request({
    url: '/area/state/list',
    method: 'post',
    params,
    data,
  })
}

// 新增省/州
export function addProvinceApi(data) {
  return request({
    url: '/area/state/add',
    method: 'post',
    data,
  })
}

// 修改省/州
export function updateProvinceApi(data) {
  return request({
    url: '/area/state/update',
    method: 'post',
    data,
  })
}

// 删除省/州
export function delProvinceApi(data) {
  return request({
    url: '/area/state/del',
    method: 'post',
    data,
  })
}

// 查询省/州下拉列表
export function queryProvinceSelect(params) {
  return request({
    url: '/area/states/select',
    method: 'post',
    params
  })
}

// 省/州树状列表
export function queryProvinceTree() {
  return request({
    url: '/area/state/tree',
    method: 'post',
  })
}
