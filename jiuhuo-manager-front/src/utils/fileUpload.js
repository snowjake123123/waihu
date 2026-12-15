import OSS from 'ali-oss'
import SparkMD5 from 'spark-md5'
import axios from 'axios'
import { getCookieVal, setCookie } from '@/utils/auth'
import { getOssTokenApi, saveOssFileApi, getFileInfoApi, getMinioTokenApi, getMinioUploadApi, getMinioMergeApi } from '@/api/file'
import { getFileType } from '@/api/login'
import { ElMessage } from 'element-plus'
import { fileObjTypeEnum } from '@/utils/fileObjTypeEnum'

let client = null
const partSize = 10 * 1024 * 1024 // 每个分片大小(byte) 10 M
const parallel = ref(4) // 同时上传的分片数
const checkpoints = {} // 所有分片上传文件的检查点
const sliceSize = ref(5 * 1024 * 1024) // 5MB的分片大小 minio分片大小
let size = 0 //
let objType = ''
let bizType = ''
let ossData = {}
let forceFresh = false
let tenantId = ''

// 获取OSS上传路径
export function getOssFinalPath(objType) {
  let rootPath = ''
  if (tenantId && tenantId !== '0') {
    rootPath = `${tenantId}/Attachment/`
  } else if (tenantId === '0') {
    rootPath = 'temp/'
  } else {
    rootPath = 'admin/'
  }

  let targetDirectory = ''
  // Find name by value
  for (const key in fileObjTypeEnum) {
    if (fileObjTypeEnum[key].value === Number(objType)) {
      targetDirectory = fileObjTypeEnum[key].name
      break
    }
  }

  if (targetDirectory) {
    rootPath += `${targetDirectory}/`
  }
  return rootPath
}

export async function ossUploadFile(files) {
  // const ossData = await getOssToken()
  size = files.size
  if (isSize()) {
    return false
  }
  if (!client) {
    ossData = await getOssToken()
    client = new OSS({
      region: 'oss-' + ossData.region,
      accessKeyId: ossData.accessKeyId,
      accessKeySecret: ossData.accessKeySecret,
      stsToken: ossData.stsToken,
      bucket: ossData.bucket,
      secure: true,
      refreshSTSToken: async() => {
        const data = await getOssToken()
        return {
          accessKeyId: data.accessKeyId,
          accessKeySecret: data.accessKeySecret,
          stsToken: data.stsToken
        }
      },
      refreshSTSTokenInterval: 1800 * 1000
    })
  }
  if (size < partSize) {
    // 普通上传
    return commonUpload(files)
  } else {
    // 分片上传
    return multipartUpload(files)
  }
}

async function getOssToken() {
  return getOssTokenApi({ objType, forceFresh }).then(res => {
    return res.data
  })
}

// 获取文件hash值
const getFileMD5 = (file) => {
  return new Promise((resolve, reject) => {
    const spark = new SparkMD5.ArrayBuffer()
    const fileReader = new FileReader()
    fileReader.onload = (e) => {
      spark.append(e.target?.result)
      resolve(spark.end())
    }
    fileReader.onerror = () => {
      reject('')
    }
    fileReader.readAsArrayBuffer(file)
  })
}

// 普通上传
async function commonUpload(file) {
  const fileName = file.name
  const list = fileName.split('.')
  const fileExt = list[list.length - 1]
  const fileSize = (size / 1024).toFixed(1) + 'KB'
  const hash = await getFileMD5(file)
  const fileInfo = await getFileInfo(hash, fileName)
  if (JSON.stringify(fileInfo) !== '{}') return fileInfo
  const config = {
    headers: {
      'Content-Type': getContentType(fileExt),
    }
  }
  try {
    const uploadDirectory = getOssFinalPath(objType)
    const result = await client.put(uploadDirectory + hash + '.' + fileExt, file, config)
    console.log(result, '普通上传成功')
    const fileData = {
      fileExt,
      fileStoragePath: uploadDirectory + hash + `.${fileExt}`, // 文件访问路径
      fileRealName: fileName, // 	源文件名称
      fileSize, // 文件大小
      fileSourceType: 'OSS', // 文件来源
      md5Code: hash,
      fileBytes: size
    }
    return saveOssInfo(fileData)
  } catch (e) {
    console.log(e, '普通上传失败')
    handleOssError(e)
    return false
  }
}


// OSS处理异常
function handleOssError(e) {
  if (e.code === 'SecurityTokenExpired' || e.code === 'InvalidAccessKeyId') {
    forceFresh = true
    client = null
  }
}

// 分片上传
async function multipartUpload(file) {
  const fileName = file.name
  const list = fileName.split('.')
  const fileExt = list[list.length - 1]
  const fileSize = (size / 1024).toFixed(1) + 'KB'
  const hash = await getFileMD5(file)
  const fileInfo = await getFileInfo(hash, fileName)
  if (JSON.stringify(fileInfo) !== '{}') return fileInfo
  const config = {
    headers: {
      'Content-Type': getContentType(fileExt),
    }
  }
  try {
    const uploadDirectory = getOssFinalPath(objType)
    await client.multipartUpload(uploadDirectory + hash + '.' + fileExt, file, config, {
      parallel: parallel.value,
      partSize: partSize,
      progress: (progress, checkpoint) => {
        if (progress === 1) return
        checkpoints[checkpoint.uploadId] = checkpoint
        // 判断STS Token是否将要过期，过期则重新获取
        // const { Expiration } = credentials
        // const timegap = 1
        // if (Expiration && moment(Expiration).subtract(timegap, 'minute').isBefore(moment())) {
        //   if (ossClient.value) {
        //     ossClient.value.cancel()
        //   }
        //   await getOssToken()
        //   await resumeMultipartUpload()
        // }
      },
    })
    const fileData = {
      fileExt,
      fileStoragePath: uploadDirectory + hash + `.${fileExt}`, // 文件访问路径
      fileRealName: fileName, // 	源文件名称
      fileSize, // 文件大小
      fileSourceType: 'OSS', // 文件来源
      md5Code: hash,
      fileBytes: size
    }
    return saveOssInfo(fileData)
  } catch (e) {
    handleOssError(e)
    console.log(e, '分片上传失败')
    return false
  }
}

// 根据文件fullName获取文件数据
const getFileInfo = async(md5, fileName) => {
  let fileInfo = {}
  try {
    const res = await getFileInfoApi([{ md5Code: md5, fileRealName: fileName }])
    fileInfo = res.data[0] || {}
  } catch (e) { /* empty */ }
  return fileInfo
}

// 保存上传的文件信息
async function saveOssInfo(fileObj) {
  const params = {
    extension: {
      bizType
    },
    objType: objType,
    sysFiles: []
  }
  params.sysFiles.push(fileObj)
  const { data } = await saveOssFileApi(params)
  return data[0]
}

// minio 上传文件
async function minioUpload(file) {
  size = file.size
  if (isSize()) {
    return false
  }
  if (size < sliceSize.value) {
    // 普通上传
    return minioCommonUpload(file)
  } else {
    // 分片上传
    return minioMultiUpload(file)
  }
}

// minio 普通上传
async function minioCommonUpload(file) {
  const fileName = file.name
  const list = fileName.split('.')
  const fileExt = list[list.length - 1]
  const fileSize = (size / 1024).toFixed(1) + 'KB'
  const config = {
    headers: {
      'Content-Type': getContentType(fileExt),
    }
  }
  const hash = await getFileMD5(file)
  const fileInfo = await getFileInfo(hash, fileName)
  if (JSON.stringify(fileInfo) !== '{}') return fileInfo
  try {
    const uploadDirectory = getOssFinalPath(objType)
    const objectName = uploadDirectory + hash + `.${fileExt}`
    const result = await getMinioTokenApi({ durationSeconds: 3600, objName: objectName, objType })
    await axios.put(result.data.stsToken, file, config)
    const fileData = {
      fileExt,
      fileStoragePath: objectName, // 文件访问路径
      fileRealName: fileName, // 	源文件名称
      fileSize, // 文件大小
      fileSourceType: 'MINIO', // 文件来源
      md5Code: hash,
      fileBytes: size
    }
    return saveOssInfo(fileData)
  } catch (e) {
    console.log(e, '普通上传失败')
    return false
  }
}
// minio 分片上传
async function minioMultiUpload(file) {
  const fileName = file.name
  const list = fileName.split('.')
  const fileExt = list[list.length - 1]
  const fileSize = (size / 1024).toFixed(1) + 'KB'
  const hash = await getFileMD5(file)
  const fileInfo = await getFileInfo(hash, fileName)
  if (JSON.stringify(fileInfo) !== '{}') return fileInfo
  try {
    const chunks = Math.ceil(file.size / sliceSize.value) // 文件分片数
    const uploadDirectory = getOssFinalPath(objType)
    const objectName = uploadDirectory + hash + `.${fileExt}`
    const result = await getMinioUploadApi({
      chunkSize: chunks,
      durationSeconds: 3600,
      objName: objectName,
      objType
    })
    // eslint-disable-next-line no-const-assign
    // for (let i = 0; i < parallel.value; i++) {
    //   const key = 'chunk_' + i
    //   console.log(i)
    //   await axios.put(result.data[key], file, config)
    // }
    const requests = [] // 分片请求的promise列表
    for (let i = 0; i < chunks; i++) {
      const key = 'chunk_' + i
      const start = i * sliceSize.value // 当前分片在文件中的起始位置
      const end = Math.min(start + sliceSize.value, file.size) // 当前分片在文件中的终止位置
      const chunk = file.slice(start, end) // 获取当前分片
      // const formData = new FormData() // 构建formdata用于上传文件
      // formData.append('chunk', chunk)
      // formData.append('hash', hash)
      // formData.append('name', file.name)
      // formData.append('chunkIndex', i)
      // formData.append('chunks', chunks)
      const config = {
        headers: {
          'Content-Type': getContentType(fileExt),
        },
        // onUploadProgress: progressEvent => {
        //   const uploaded = start + progressEvent.loaded // 已上传的大小
        //   const total = file.size // 文件总大小
        //   const percentCompleted = Math.floor((uploaded / total) * 100) // 计算上传进度
        //   // 更新当前分片的上传进度
        //   // this.$set(this.chunks, i, percentCompleted)
        //   // 更新已上传总大小
        //   this.uploadedSize += progressEvent.loaded
        //   // 更新已上传总进度
        //   this.totalPercentCompleted = Math.floor((this.uploadedSize / this.fileSize) * 100)
        // }
      }
      const request = await axios.put(result.data[key], chunk, config)
      requests.push(request)
    }
    Promise.all(requests).then(() => { }).catch(() => { })
    await getMinioMergeApi({ objName: result.data.objName, uploadId: result.data.uploadId })
    const fileData = {
      fileExt,
      fileStoragePath: objectName, // 文件访问路径
      fileRealName: fileName, // 	源文件名称
      fileSize, // 文件大小
      fileSourceType: 'MINIO', // 文件来源
      md5Code: hash,
      fileBytes: size
    }
    return saveOssInfo(fileData)
  } catch (e) {
    console.log(e, '普通上传失败')
    return false
  }
}

export const getFileTypeSuggest = (arr) => {
  return [...arr.map(item => `.${item}`)].join(',')
}

// 处理上传文件
export const handleUploadFlie = async(files = [], params, type, id = '') => {
  objType = params
  tenantId = id
  if (type) bizType = type
  let uploadType = getCookieVal('fileUploadType')
  console.log(uploadType)
  let uploadFunc = null
  if (!uploadType) {
    const res = await getFileType()
    uploadType = res?.data || 'OSS'
    setCookie('fileUploadType', uploadType)
  }
  if (uploadType === 'OSS') {
    forceFresh = false
    uploadFunc = ossUploadFile
  } else if (uploadType === 'MINIO') {
    uploadFunc = minioUpload
  }
  if (!uploadFunc) {
    return
  }
  const list = []
  for (const i in files) {
    if (typeof files[i] === 'object') {
      list.push(await uploadFunc(files[i]))
    } else {
      if (forceFresh) {
        ossData = await getOssToken()
        forceFresh = false
        const res = await uploadFunc(files[i])
        if (res) {
          list.push(res)
        }
      }
    }
  }
  return list
}

// 获取Content-Type
const getContentType = (ext) => {
  let typeLabel = ''
  const fileExt = ext.toLowerCase()
  const contentTypeObj = {
    'png': 'image/png',
    'jpg': 'image/jpeg',
    'jpeg': 'image/jpeg',
    'gif': 'image/gif',
    'bmp': 'image/bmp',
    'doc': 'application/msword',
    'docx': 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    'xls': 'application/vnd.ms-excel',
    'xlsx': 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    'ppt': 'application/vnd.ms-powerpoint',
    'pptx': 'application/vnd.openxmlformats-officedocument.presentationml.presentation',
    'pdf': 'application/pdf',
    'txt': 'text/plain',
    'apk': 'application/vnd.android.package-archive',
    'zip': 'application/zip',
    'rar': 'application/x-rar-compressed',
    'wav': 'audio/wav',
    'mp3': 'audio/mpeg',
    'avi': 'video/avi',
    'mp4': 'video/mp4',
  }
  typeLabel = contentTypeObj[fileExt]
  if (!typeLabel) {
    typeLabel = 'application/json'
  }
  return typeLabel
}

// 判断有效文件
const isSize = () => {
  if (size === 0) {
    ElMessage.warning('请上传有效文件！')
    return true
  } else {
    return false
  }
}
