import http from '@/utils/request'

// 查询用户列表
export function queryUserPageApi(data) {
  return http({
    url: '/mgr/user/page',
    method: 'post',
    data
  })
}

// 批量删除用户
export function deleteUserApi(data) {
  return http({
    url: '/mgr/user/delete',
    method: 'post',
    data
  })
}

// 批量启用/禁用用户
export function batchEnableDisableApi(data) {
  return http({
    url: '/mgr/user/enableOrDisable',
    method: 'post',
    data
  })
}

// 批量重置密码
export function resetPasswordApi(data) {
  return http({
    url: '/mgr/user/reset/pwd',
    method: 'post',
    data
  })
}

// 新增用户
export function insertUserApi(data) {
  return http({
    url: '/mgr/user/insert',
    method: 'post',
    data
  })
}

// 修改用户
export function updateUserApi(data, userId) {
  return http({
    url: `/mgr/user/update/${userId}`,
    method: 'post',
    data
  })
}

// 查询用户详情
export function queryUserDetailApi(userId) {
  return http({
    url: `/mgr/user/detail/${userId}`,
    method: 'post',
  })
}

// 修改密码
export function editUserPwd(data) {
  return http({
    url: '/mgr/user/edit/pwd',
    method: 'post',
    data
  })
}
