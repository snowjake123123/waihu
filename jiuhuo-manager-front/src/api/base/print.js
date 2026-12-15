import http from '@/utils/request'

// 分页查询打印模板
export function queryPrintList(data, params) {
  return http({
    url: '/matedata/print/page',
    method: 'post',
    data,
    params
  })
}

// 新增打印模板
export function addPrint(data) {
  return http({
    url: '/matedata/print/add',
    method: 'post',
    data
  })
}

// 修改打印模板
export function updatePrint(data) {
  return http({
    url: '/matedata/print/edit',
    method: 'post',
    data
  })
}

// 删除打印模板
export function deletePrint(data) {
  return http({
    url: '/matedata/print/delete',
    method: 'post',
    data
  })
}

// 查询打印模板详情
export function queryPrintDetail(templateId) {
  return http({
    url: `/matedata/print/detail/${templateId}`,
    method: 'get',
  })
}

// 根据单据查询数据源
export function querySourceByBillId(billId) {
  return http({
    url: `/matedata/print/data/${billId}`,
    method: 'post',
  })
}

// 根据数据源查询字段
export function queryFieldBySource(data) {
  return http({
    url: '/matedata/print/data/field',
    method: 'post',
    data,
  })
}
