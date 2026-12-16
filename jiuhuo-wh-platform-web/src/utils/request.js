import axios from 'axios'
import { ElMessage } from 'element-plus'
import { clearSession } from './auth'
import { clearPerms } from './perm'

/** 统一响应状态码 */
const SUCCESS_CODE = 200
/** 未登录状态码 */
const UNAUTHORIZED_CODE = 401

const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 60000,
  // 登录态由同源 HttpOnly Cookie 承载，跨域部署时也需要带凭证
  withCredentials: true,
  headers: { 'Content-Type': 'application/json;charset=utf-8' }
})

/**
 * 请求拦截：只补语言头
 * 令牌不再放在 Authorization 里（浏览器端不保存令牌），鉴权交给同源会话 Cookie
 */
service.interceptors.request.use(config => {
  config.headers['X-Language'] = 'zh_CN'
  return config
}, error => Promise.reject(error))

/**
 * 响应拦截：统一处理登录失效与业务失败提示
 */
service.interceptors.response.use(response => {
  const body = response.data
  // 导出/下载类接口返回 Blob，二进制内容没有业务码，直接透传，否则会被当成「请求失败」
  if (body instanceof Blob) {
    return body
  }
  if (!body || typeof body !== 'object') {
    return body
  }
  if (body.code === UNAUTHORIZED_CODE) {
    clearSession()
    clearPerms()
    ElMessage.error('登录状态已失效，请从 ERP 顶栏的「久火云呼」入口重新进入')
    return Promise.reject(new Error('登录状态已失效'))
  }
  if (body.code !== SUCCESS_CODE) {
    // silent：辅助型接口（下拉、档案补全）失败时不弹全局提示，由调用方自行降级
    const cfg = response.config || {}
    if (!cfg.silent) {
      ElMessage.error(body.msg || '请求失败')
    }
    // 业务码透出：调用方需要按码分支（如受限电话 4604 二次确认 / 4605 直接拦截）
    const err = new Error(body.msg || '请求失败')
    err.code = body.code
    err.body = body
    return Promise.reject(err)
  }
  return body
}, error => {
  // silent：路由守卫等后台探测请求，失败时不弹全局提示，由调用方自行降级
  const cfg = error && error.config ? error.config : {}
  if (!cfg.silent) {
    const message = error && error.message ? error.message : '网络异常'
    if (message.indexOf('timeout') >= 0) {
      ElMessage.error('请求超时，请稍后重试')
    } else {
      ElMessage.error(message)
    }
  }
  return Promise.reject(error)
})

export default service
