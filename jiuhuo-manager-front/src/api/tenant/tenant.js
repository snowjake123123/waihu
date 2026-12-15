import request from '@/utils/request'

// 删除只提交后台任务，后续以服务端持久化进度为准。
export function startTenantRemoval(data) {
  return request({ url: '/tenant/remove/start', method: 'post', data })
}

export function getTenantRemovalStatus(data) {
  return request({ url: '/tenant/remove/status', method: 'post', data })
}

export function retryTenantRemoval(data) {
  return request({ url: '/tenant/remove/retry', method: 'post', data })
}

// 分页查询租户列表
export function queryTenantList(data) {
  return request({
    url: '/tenant/page',
    method: 'post',
    data
  })
}

// 新增租户
export function addTenant(data) {
  // 构建FormData对象,通过该对象存储要上传的文件
  const formData = new FormData()
  // 遍历当前临时文件List,将上传文件添加到FormData对象中
  for (var key in data) {
    if (data[key] === null) {
      data[key] = ''
    }
    formData.append(key, data[key])
  }
  return request({
    url: '/tenant/add',
    method: 'post',
    data
  })
}

// 修改租户
export function updateTenant(id, data) {
  // 构建FormData对象,通过该对象存储要上传的文件
  const formData = new FormData()
  // 遍历当前临时文件List,将上传文件添加到FormData对象中
  for (var key in data) {
    if (data[key] === null) {
      data[key] = ''
    }
    formData.append(key, data[key])
  }
  return request({
    url: '/tenant/edit/' + id,
    method: 'post',
    data
  })
}

// 启用或禁用租户
export function enableOrDisableTenant(data) {
  return request({
    url: '/tenant/enableOrDisable',
    method: 'post',
    data
  })
}

// 查询租户
export function getTenantDetail(id) {
  return request({
    url: `/tenant/detail/${id}`,
    method: 'get',
  })
}

// 修改密码
export function changeTenantPwd(data) {
  return request({
    url: '/tenant/editTenantPwd',
    method: 'post',
    data
  })
}
// 获取租户简称首字母大写
export function getTenantAccount(params) {
  return request({
    url: '/tenant/getTenantAccount',
    method: 'get',
    params
  })
}
// 获取授权码
export function getAuthCode(id) {
  return request({
    url: '/tenant/getAuthorizationCode/' + id,
    method: 'get',
  })
}
// 操作记录
export function geteditRecordPage(data) {
  return request({
    url: '/editRecord/list',
    method: 'post',
    data
  })
}

// 维护版本号
export function editVersionApi(id, data) {
  return request({
    url: '/tenant/editVersion/' + id,
    method: 'post',
    data
  })
}

// 查询租户已授权菜单
export function quereyTenantMenuApi(tenantId) {
  return request({
    url: '/tenant/get/auth/menu/' + tenantId,
    method: 'get',
  })
}

// 租户菜单授权
export function saveTenantMenuApi(data) {
  return request({
    url: '/tenant/auth/menu',
    method: 'post',
    data
  })
}
