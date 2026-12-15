import request from '@/utils/request'

// 根据单据id分页查询数据源列表
export function queryPrintDataList(data) {
  return request({
    url: '/metadata/print/template/data/page',
    method: 'post',
    data
  })
}

// 新增/修改数据源
export function saveTemplateOrigin(data) {
  return request({
    url: '/metadata/print/template/data/save',
    method: 'post',
    data
  })
}

// 删除数据源
export function deleteTemplateOrigin(data) {
  return request({
    url: '/metadata/print/template/data/delete',
    method: 'post',
    data
  })
}

// 根据数据源id查询所有字段
export function getOriginDataById(dataId) {
  return request({
    url: `/metadata/print/template/data/column/${dataId}`,
    method: 'post',
  })
}

// 保存单个数据源字段
export function saveDataFieldSingle(data) {
  return request({
    url: '/metadata/print/template/data/column/save',
    method: 'post',
    data
  })
}

// 删除数据源字段
export function deleteDataField(id) {
  return request({
    url: `/metadata/print/template/data/column/delete/${id}`,
    method: 'post',
  })
}

// 保存批量数据源字段
export function saveDataFieldBatch(data) {
  return request({
    url: '/metadata/print/template/data/column/batchInsert',
    method: 'post',
    data
  })
}

// 保存数据源全部字段
export function saveOriginDataField(data) {
  return request({
    url: '/metadata/print/template/data/field/save',
    method: 'post',
    data
  })
}
