/*
 * @Author: wenlong.ma
 * @Date: 2025-09-04 09:44:50
 * @LastEditors: wenlong.ma
 * @LastEditTime: 2025-09-04 09:49:35
 * @Description: If you have any questions or need further information, please contact our official representative Zhang Gai.
 * @FilePath: \jiuhuo-manager-front\src\api\base\logisticsCompany.js
 */
import request from '@/utils/request'

// 分页查询物流公司列表
export function logisticsCompanyPageApi(data) {
  return request({
    url: '/sysdata/logisticsCompany/page',
    method: 'post',
    data
  })
}

// 新增物流公司
export function logisticsCompanyInsertApi(data) {
  return request({
    url: '/sysdata/logisticsCompany/insert',
    method: 'post',
    data
  })
}

// 修改物流公司
export function logisticsCompanyUpdateApi(data) {
  return request({
    url: '/sysdata/logisticsCompany/update',
    method: 'post',
    data
  })
}

// 删除物流公司
export function logisticsCompanyDeleteApi(data) {
  return request({
    url: '/sysdata/logisticsCompany/delete',
    method: 'post',
    data
  })
}

// 根据ID获取物流公司详情
export function logisticsCompanyDetailApi(id) {
  return request({
    url: `/sysdata/logisticsCompany/detail/${id}`,
    method: 'get',
  })
}

// 禁用和启用
export function logisticsCompanyEnableOrDisableApi(data) {
  return request({
    url: '/sysdata/logisticsCompany/enableOrDisable',
    method: 'post',
    data
  })
}
