// 轨迹查询分页列表
import request from "@/utils/request";
import {saveTenantMenuApi} from "@/api/tenant/tenant";

/**
 * 智能沟通列表
 * @param data
 * @returns {*}
 */
export function chatPageApi(data) {
  return request({
    url: '/resource/tenantChatQuota/page',
    method: 'post',
    data,
  })
}

/**
 * 只能沟通数量查询
 * @param params
 * @returns {*}
 */
export function getQuotaListByTenantApi(params) {
  return request({
    url: '/resource/tenantChatQuota/getQuotaListByTenantId',
    method: 'get',
    params,
  })
}
/**
 * 只能沟通数量查询
 * @returns {*}
 * @param data
 */
export function saveTenantMaxCountApi(data) {
  return request({
    url: '/resource/tenantChatQuota/batchUpdateMaxCount',
    method: 'post',
    data,
  })
}




saveTenantMenuApi
