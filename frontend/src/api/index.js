import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

// 创建axios实例
const api = axios.create({
  baseURL: '/api',
  timeout: 120000  // 2分钟（AI回复可能较慢）
})

// 请求拦截器：自动附带Token
api.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截器：统一处理错误
api.interceptors.response.use(
  response => response.data,
  error => {
    if (error.response?.status === 401) {
      localStorage.removeItem('token')
      router.push('/login')
      ElMessage.error('登录已过期，请重新登录')
    } else {
      ElMessage.error(error.response?.data?.message || '网络请求失败')
    }
    return Promise.reject(error)
  }
)

// ========== 认证相关 ==========
export const authApi = {
  login: (data) => api.post('/auth/login', data),
  register: (data) => api.post('/auth/register', data)
}

// ========== 对话相关 ==========
export const chatApi = {
  sendMessage: (data) => api.post('/chat/send', data),
  getConversations: () => api.get('/chat/conversations'),
  getMessages: (convId) => api.get(`/chat/${convId}/messages`),
  deleteConversation: (convId) => api.delete(`/chat/${convId}`)
}

// ========== 知识库相关 ==========
export const knowledgeApi = {
  list: () => api.get('/kb'),
  create: (name, description) => api.post('/kb', null, { params: { name, description } }),
  delete: (kbId) => api.delete(`/kb/${kbId}`),
  upload: (kbId, file) => {
    const form = new FormData()
    form.append('file', file)
    return api.post(`/kb/${kbId}/upload`, form, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  },
  getDocs: (kbId) => api.get(`/kb/${kbId}/docs`)
}

// ========== 绘画相关 ==========
export const drawApi = {
  generate: (data) => api.post('/draw/generate', data),
  history: (page = 0, size = 12) => api.get('/draw/history', { params: { page, size } })
}

export default api
