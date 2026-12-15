import request from '@/utils/request'
import mode from '@/utils/module'

export function uploadFile(data, onUploadProgress) {
  return request({
    url: '/common/upload',
    method: 'post',
    data,
    onUploadProgress,
  })
}

// 文件预览地址
export function getFilePreviewUrlAPI() {
  return request({
    url: '/files/preview',
    method: 'get',
  })
}

// 获取oss文件上传的token
export function getOssTokenApi(data, time = 3600) {
  return request({
    url: `${mode.module10}/get/oss/token`,
    method: 'post',
    data: {
      ...data,
      durationSeconds: time,
    }
  })
}
// oss文件上传成功后把文件数据信息提交到服务器
export function saveOssFileApi(data) {
  return request({
    url: mode.module10 + '/uploadEndSave',
    method: 'post',
    data
  })
}
// 根据文件fullName获取文件数据
export function getFileInfoApi(data) {
  return request({
    url: mode.module10 + '/get/files/code',
    method: 'post',
    data
  })
}
// 获取minio上传文件地址
export function getMinioTokenApi(data) {
  return request({
    url: mode.module10 + '/get/mini/token',
    method: 'post',
    data
  })
}
// 获取minio分片上传
export function getMinioUploadApi(data) {
  return request({
    url: mode.module10 + '/get/mini/createMultipartUpload',
    method: 'post',
    data
  })
}
// 获取minio分片上传完成后合并
export function getMinioMergeApi(data) {
  return request({
    url: mode.module10 + '/get/mini/completeMultipartUpload',
    method: 'post',
    data
  })
}

// 文件拷贝并返回地址
export function copyAndGetApi(relatedId) {
  return request({
    url: `${mode.module10}/copyAndGet/${relatedId}`,
    method: 'get',
  })
}
// 未关联文件预览
export function fileCopyAndGetApi(fileId, fileName) {
  return request({
    url: `${mode.module10}/copyAndGet/file/${fileId}`,
    method: 'get',
    params: { fileName }
  })
}
