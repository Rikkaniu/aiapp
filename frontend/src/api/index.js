import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

const api = axios.create({ baseURL: '/api', timeout: 120000 })

api.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  res => res.data,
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

export const authApi = {
  login: (data) => api.post('/auth/login', data),
  register: (data) => api.post('/auth/register', data)
}

export const chatApi = {
  sendMessage: (data) => api.post('/chat/send', data),
  getConversations: () => api.get('/chat/conversations'),
  getMessages: (id) => api.get(`/chat/${id}/messages`),
  deleteConversation: (id) => api.delete(`/chat/${id}`),
  // ✅ 导出对话（直接打开HTML页面）
  exportConversation: (id) => {
    const token = localStorage.getItem('token')
    const url = `/api/chat/${id}/export`
    // 用fetch携带token打开新窗口
    fetch(url, { headers: { Authorization: `Bearer ${token}` } })
      .then(r => r.text())
      .then(html => {
        const win = window.open('', '_blank')
        win.document.write(html)
        win.document.close()
      })
  }
}

export const knowledgeApi = {
  list: () => api.get('/kb'),
  create: (name, description) => api.post('/kb', null, { params: { name, description } }),
  delete: (kbId) => api.delete(`/kb/${kbId}`),
  upload: (kbId, file) => {
    const form = new FormData()
    form.append('file', file)
    return api.post(`/kb/${kbId}/upload`, form, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  getDocs: (kbId) => api.get(`/kb/${kbId}/docs`)
}

export const drawApi = {
  generate: (data) => api.post('/draw/generate', data),
  // ✅ AI优化提示词
  optimize: (prompt) => api.post('/draw/optimize', { prompt }),
  history: (page = 0, size = 12, favorite = false) =>
    api.get('/draw/history', { params: { page, size, favorite } }),
  // ✅ 删除
  delete: (id) => api.delete(`/draw/${id}`),
  // ✅ 收藏
  toggleFavorite: (id) => api.put(`/draw/${id}/favorite`)
}

// ✅ 统计接口
export const statsApi = {
  get: () => api.get('/stats')
}

// ✅ 用户接口
export const userApi = {
  getProfile: () => api.get('/user/profile'),
  updateProfile: (data) => api.put('/user/profile', data),
  changePassword: (data) => api.put('/user/password', data),
  updateAvatar: (avatar) => api.put('/user/avatar', { avatar })
}

export default api
