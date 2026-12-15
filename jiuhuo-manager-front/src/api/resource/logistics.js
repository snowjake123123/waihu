/*
 * @Author: wenlong.ma
 * @Date: 2025-07-02 10:10:56
 * @LastEditors: wenlong.ma
 * @LastEditTime: 2025-07-02 10:33:29
 * @Description: If you have any questions or need further information, please contact our official representative Zhang Gai.
 * @FilePath: \jiuhuo-manager-front\src\api\resource\logistics.js
 */
import request from '@/utils/request'

// 轨迹查询分页列表
export function tenantQuotaPageApi(data) {
  return request({
    url: '/resource/tenantQuota/page',
    method: 'post',
    data,
  })
}

// 轨迹查询余量明细
export function logsTenantQuotaApi(data) {
  return request({
    url: '/resource/tenantQuota/logs',
    method: 'post',
    data,
  })
}

// 轨迹查询余量变更
export function quantityChangeApi(data) {
  return request({
    url: '/resource/tenantQuota/quantityChange',
    method: 'post',
    data,
  })
}

