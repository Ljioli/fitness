import axios from 'axios'
import { ElMessage } from 'element-plus'

/**
 * Axios 统一封装
 * USE_MOCK = true 时使用本地演示数据（无需后端即可看到页面效果）
 * 后端就绪后改为 false，即走真实接口 http://localhost:8080/api
 */
export const USE_MOCK = false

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
    if (data.code && data.code !== 200) {
      ElMessage.error(data.message || '请求失败')
      return Promise.reject(data)
    }
    return data.data
  },
  err => {
    ElMessage.error(err.response?.data?.message || '网络异常')
    return Promise.reject(err)
  }
)

export default request
