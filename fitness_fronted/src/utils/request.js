import axios from 'axios'
import { ElMessage } from 'element-plus'

/**
 * Axios 统一封装
 * 后端接口统一返回 { code, message, data }，code=200 表示成功。
 */
export const USE_MOCK = false

const AUTH_KEYS = ['token', 'userId', 'username', 'realName', 'role', 'needChangePassword']

function clearAuth() {
  AUTH_KEYS.forEach(k => localStorage.removeItem(k))
}

function handleAuthCode(code) {
  const hadToken = !!localStorage.getItem('token')
  if (code === 401 || (hadToken && (code === 1002 || code === 1003))) {
    // 未登录/登录过期/账号被禁用或审核状态变化：清理登录态并回到登录页
    clearAuth()
    if (!window.location.pathname.startsWith('/login')) {
      window.location.href = '/login'
    }
  } else if (code === 1004) {
    // 首次登录需改密（服务端强制），保存标记并跳转改密页
    localStorage.setItem('needChangePassword', '1')
    if (!window.location.pathname.startsWith('/change-password')) {
      window.location.href = '/change-password'
    }
  }
}

const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

request.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

request.interceptors.response.use(
  res => {
    const data = res.data
    if (data instanceof Blob) {
      // 文件下载：后端业务失败时仍返回 HTTP 200 + JSON，需要按 Blob 文本解析后提示
      if (data.type && data.type.includes('application/json')) {
        return data.text().then(text => {
          let payload
          try {
            payload = JSON.parse(text)
          } catch (e) {
            payload = { code: 500, message: '文件加载失败，请重试' }
          }
          handleAuthCode(payload.code)
          ElMessage.error(payload.message || '文件加载失败，请重试')
          return Promise.reject(payload)
        })
      }
      return data
    }
    if (data && typeof data.code === 'number' && data.code !== 200) {
      handleAuthCode(data.code)
      ElMessage.error(data.message || '请求失败')
      return Promise.reject(data)
    }
    return data ? data.data : null
  },
  err => {
    ElMessage.error(err.response?.data?.message || '网络异常，请检查后端服务是否启动')
    return Promise.reject(err)
  }
)

export default request
