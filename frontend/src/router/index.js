import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const routes = [
  { path: '/login',    component: () => import('@/views/Login.vue'),    meta: { requiresAuth: false } },
  { path: '/register', component: () => import('@/views/Register.vue'), meta: { requiresAuth: false } },
  {
    path: '/',
    component: () => import('@/views/Layout.vue'),
    meta: { requiresAuth: true },
    children: [
      { path: '',          redirect: '/home' },
      { path: 'home',      name: 'Home',      component: () => import('@/views/Home.vue') },      // ✅ 新增
      { path: 'chat',      name: 'Chat',      component: () => import('@/views/Chat.vue') },
      { path: 'knowledge', name: 'Knowledge', component: () => import('@/views/Knowledge.vue') },
      { path: 'draw',      name: 'Draw',      component: () => import('@/views/Draw.vue') },
      { path: 'profile',   name: 'Profile',   component: () => import('@/views/Profile.vue') },   // ✅ 新增
    ]
  }
]

const router = createRouter({ history: createWebHistory(), routes })

router.beforeEach((to, from, next) => {
  const authStore = useAuthStore()
  if (to.meta.requiresAuth && !authStore.isLoggedIn) {
    next('/login')
  } else if (!to.meta.requiresAuth && authStore.isLoggedIn &&
             (to.path === '/login' || to.path === '/register')) {
    next('/home')
  } else {
    next()
  }
})

export default router
