<template>
  <div class="layout">
    <!-- 侧边栏 -->
    <aside class="sidebar">
      <!-- Logo 区域 -->
      <div class="sidebar-logo">
        <div class="logo-mark">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none">
            <path d="M12 2L2 7l10 5 10-5-10-5z" fill="currentColor" opacity="0.9"/>
            <path d="M2 17l10 5 10-5" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" fill="none"/>
            <path d="M2 12l10 5 10-5" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" fill="none" opacity="0.6"/>
          </svg>
        </div>
        <div class="logo-text">
          <span class="logo-name">AI 助手</span>
          <span class="logo-version">v2.0</span>
        </div>
      </div>

      <!-- 主导航 -->
      <nav class="sidebar-nav">
        <div class="nav-group-label">功能</div>
        <router-link
          v-for="item in navItems" :key="item.path"
          :to="item.path"
          class="nav-item"
          :class="{ active: isActive(item.path) }"
        >
          <span class="nav-icon">
            <component :is="item.icon" />
          </span>
          <span class="nav-label">{{ item.label }}</span>
          <span v-if="item.badge" class="nav-badge">{{ item.badge }}</span>
          <span v-if="isActive(item.path)" class="nav-indicator" />
        </router-link>
      </nav>

      <!-- 底部：用户信息 -->
      <div class="sidebar-footer">
        <router-link to="/profile" class="user-section" :class="{ active: $route.path === '/profile' }">
          <div class="user-avatar">{{ avatarChar }}</div>
          <div class="user-info">
            <span class="user-name">{{ authStore.user?.username }}</span>
            <span class="user-role">{{ authStore.user?.role === 'ADMIN' ? '管理员' : '普通用户' }}</span>
          </div>
        </router-link>
        <button class="logout-btn" @click="handleLogout" title="退出登录">
          <el-icon><SwitchButton /></el-icon>
        </button>
      </div>
    </aside>

    <!-- 主内容区 -->
    <main class="main-content">
      <router-view v-slot="{ Component }">
        <transition name="page" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessageBox, ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { DataAnalysis, ChatDotRound, Collection, Picture, SwitchButton } from '@element-plus/icons-vue'

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const navItems = [
  { path: '/home',      label: '数据概览', icon: DataAnalysis  },
  { path: '/chat',      label: 'AI 对话',  icon: ChatDotRound  },
  { path: '/knowledge', label: '知识库',   icon: Collection    },
  { path: '/draw',      label: 'AI 绘画',  icon: Picture       },
]

const avatarChar = computed(() => {
  const av = authStore.user?.avatar
  if (av && av.length <= 2) return av
  return authStore.user?.username?.charAt(0).toUpperCase() || '?'
})

function isActive(path) {
  if (path === '/home') return route.path === '/home'
  return route.path.startsWith(path)
}

async function handleLogout() {
  await ElMessageBox.confirm('确定要退出登录吗？', '退出登录', {
    type: 'warning',
    confirmButtonText: '确定退出',
    cancelButtonText: '取消',
  })
  authStore.logout()
  ElMessage.success('已安全退出')
  router.push('/login')
}
</script>

<style scoped>
/* ==================== 整体布局 ==================== */
.layout {
  display: flex;
  height: 100vh;
  overflow: hidden;
  background: var(--bg-page);
}

/* ==================== 侧边栏 ==================== */
.sidebar {
  width: 220px;
  background: var(--sidebar-bg);
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  position: relative;
  /* 右侧细微分割 */
  border-right: 1px solid var(--sidebar-border);
  /* 内部细节：顶部微妙渐变 */
  background-image:
    radial-gradient(ellipse 80% 40% at 50% 0%, rgba(91, 108, 249, 0.12) 0%, transparent 60%);
}

/* ==================== Logo ==================== */
.sidebar-logo {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 22px 20px 18px;
  border-bottom: 1px solid var(--sidebar-border);
}

.logo-mark {
  width: 34px;
  height: 34px;
  background: linear-gradient(135deg, var(--color-primary), var(--color-accent));
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  flex-shrink: 0;
  box-shadow: 0 2px 12px rgba(91, 108, 249, 0.4);
}

.logo-text {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.logo-name {
  font-size: 15px;
  font-weight: 700;
  color: white;
  letter-spacing: 0.02em;
  line-height: 1.2;
}

.logo-version {
  font-size: 10px;
  color: rgba(255,255,255,0.35);
  letter-spacing: 0.05em;
  font-family: var(--font-mono);
}

/* ==================== 导航 ==================== */
.sidebar-nav {
  flex: 1;
  padding: 16px 12px;
  display: flex;
  flex-direction: column;
  gap: 2px;
  overflow-y: auto;
}

.nav-group-label {
  font-size: 10px;
  text-transform: uppercase;
  letter-spacing: 0.1em;
  color: rgba(255,255,255,0.2);
  padding: 0 8px 8px;
  font-weight: 600;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  color: var(--sidebar-text);
  text-decoration: none;
  font-size: 13.5px;
  font-weight: 500;
  transition: all var(--transition-fast);
  position: relative;
  cursor: pointer;
}

.nav-item:hover {
  background: rgba(255,255,255,0.07);
  color: var(--sidebar-text-hover);
}

.nav-item.active {
  background: var(--sidebar-active-bg);
  color: var(--sidebar-text-active);
  box-shadow: inset 0 0 0 1px rgba(91,108,249,0.2);
}

.nav-icon {
  font-size: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  flex-shrink: 0;
  transition: transform var(--transition-fast);
}
.nav-item:hover .nav-icon { transform: translateX(1px); }
.nav-item.active .nav-icon { color: var(--color-primary-light); }

.nav-label {
  flex: 1;
  white-space: nowrap;
}

.nav-badge {
  background: var(--color-accent);
  color: white;
  font-size: 10px;
  font-weight: 700;
  padding: 1px 6px;
  border-radius: 10px;
  line-height: 16px;
}

/* 左侧激活指示线 */
.nav-indicator {
  position: absolute;
  left: -12px;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: 18px;
  background: linear-gradient(180deg, var(--color-primary-light), var(--color-accent));
  border-radius: 0 2px 2px 0;
  box-shadow: 0 0 8px var(--color-primary-glow);
}

/* ==================== 底部用户区 ==================== */
.sidebar-footer {
  padding: 12px;
  border-top: 1px solid var(--sidebar-border);
  display: flex;
  align-items: center;
  gap: 4px;
}

.user-section {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 10px;
  text-decoration: none;
  transition: background var(--transition-fast);
  cursor: pointer;
}

.user-section:hover { background: rgba(255,255,255,0.07); }
.user-section.active { background: var(--sidebar-active-bg); }

.user-avatar {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: linear-gradient(135deg, var(--color-primary), var(--color-accent));
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  font-weight: 700;
  font-size: 13px;
  flex-shrink: 0;
  box-shadow: 0 2px 8px rgba(91, 108, 249, 0.35);
}

.user-info {
  display: flex;
  flex-direction: column;
  gap: 1px;
  overflow: hidden;
}

.user-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--sidebar-text-hover);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  line-height: 1.2;
}

.user-role {
  font-size: 10px;
  color: rgba(255,255,255,0.3);
  line-height: 1.2;
}

.logout-btn {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  border: none;
  background: transparent;
  color: rgba(255,255,255,0.3);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all var(--transition-fast);
  font-size: 16px;
  flex-shrink: 0;
}

.logout-btn:hover {
  background: rgba(246, 78, 96, 0.15);
  color: #f64e60;
}

/* ==================== 主内容区 ==================== */
.main-content {
  flex: 1;
  overflow: hidden;
  display: flex;
}

/* ==================== 页面切换动画 ==================== */
.page-enter-active, .page-leave-active {
  transition: all 0.2s ease;
}
.page-enter-from {
  opacity: 0;
  transform: translateX(8px);
}
.page-leave-to {
  opacity: 0;
  transform: translateX(-8px);
}
</style>
