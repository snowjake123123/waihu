import request from '@/utils/request'

// 登录方法
export function loginApi(data) {
  return request({
    url: '/login',
    headers: {
      isToken: false
    },
    method: 'post',
    data
  })
}

// 获取用户详细信息
export function getUserInfoApi() {
  return request({
    url: '/mgr/user/current',
    method: 'post'
  })
}

// 退出方法
export function logout() {
  return request({
    url: '/mgr/logout',
    method: 'post'
  })
}

// 获取上传文件类型
export function getFileType() {
  return request({
    url: '/get/file/type',
    method: 'get'
  })
}
