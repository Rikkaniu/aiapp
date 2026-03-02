import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api'

export const useAuthStore = defineStore('auth', () => {
  // 从localStorage恢复登录状态
  const token = ref(localStorage.getItem('token') || '')
  const user = ref(JSON.parse(localStorage.getItem('user') || 'null'))

  // 是否已登录
  const isLoggedIn = computed(() => !!token.value)

  // 登录
  async function login(username, password) {
    const res = await authApi.login({ username, password })
    if (res.code === 200) {
      token.value = res.data.token
      user.value = {
        id: res.data.userId,
        username: res.data.username,
        role: res.data.role,
        email: res.data.email
      }
      // 持久化到localStorage
      localStorage.setItem('token', res.data.token)
      localStorage.setItem('user', JSON.stringify(user.value))
    } else {
      throw new Error(res.message)
    }
  }

  // 注册
  async function register(username, password, email) {
    const res = await authApi.register({ username, password, email })
    if (res.code !== 200) {
      throw new Error(res.message)
    }
    return res
  }

  // 退出登录
  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('user')
  }

  return { token, user, isLoggedIn, login, register, logout }
})
