import request from '@/utils/request'

// 分页查询部门列表
export function queryDeptListApi(data) {
  return request({
    url: '/build/in/dept/page',
    method: 'post',
    data,
  })
}

// 新增部门
export function insertDeptApi(data) {
  return request({
    url: '/build/in/dept/insert',
    method: 'post',
    data,
  })
}

// 修改部门
export function updateDeptApi(data) {
  return request({
    url: '/build/in/dept/update',
    method: 'post',
    data,
  })
}

// 查询部门详情
export function queryDeptDetailApi(deptId) {
  return request({
    url: `/build/in/dept/detail/${deptId}`,
    method: 'get',
  })
}

// 批量删除部门
export function deleteDeptApi(data) {
  return request({
    url: '/build/in/dept/delete',
    method: 'post',
    data,
  })
}

// 部门不分页列表
export function queryAllDeptApi() {
  return request({
    url: '/build/in/dept/deptTree',
    method: 'get',
  })
}
