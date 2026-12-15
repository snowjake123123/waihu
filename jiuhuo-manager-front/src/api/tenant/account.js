import http from '@/utils/request'

// 查询分页列表
export function queryAccountPageApi(data) {
  return http({
    url: '/trial/account/page',
    method: 'post',
    data
  })
}

// 续期
export function accountRenewalApi(data) {
  return http({
    url: '/trial/account/renewal',
    method: 'post',
    data
  })
}

// 查看密码
export function accountViewPwdApi(accountId) {
  return http({
    url: `/trial/account/getPassword/${accountId}`,
    method: 'get',
  })
}
