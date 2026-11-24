import axios from 'axios'
import { ElMessage } from 'element-plus'

// Create axios instance
const service = axios.create({
  baseURL: '/api', // Configured via Vite proxy to point to http://localhost:8081
  timeout: 30000 // Request timeout
})

// Request interceptor
service.interceptors.request.use(
  (config) => {
    // Inject token if needed (stored in localStorage or state)
    const token = localStorage.getItem('admin_token') || localStorage.getItem('guest_token')
    if (token) {
      config.headers['Authorization'] = 'Bearer ' + token
    }
    return config
  },
  (error) => {
    console.error('Request error:', error)
    return Promise.reject(error)
  }
)

// Response interceptor
service.interceptors.response.use(
  (response) => {
    const res = response.data

    // If backend uses CommonResult { code, data, msg }
    if (res.code !== undefined && res.code !== 0 && res.code !== 200) {
      ElMessage({
        message: res.msg || 'Error occurred',
        type: 'error',
        duration: 5 * 1000
      })
      return Promise.reject(new Error(res.msg || 'Error'))
    }
    return res
  },
  (error) => {
    console.error('Response error:', error)
    ElMessage({
      message: error.message || 'Network Error',
      type: 'error',
      duration: 5 * 1000
    })
    return Promise.reject(error)
  }
)

export default service
