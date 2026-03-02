<template>
  <div class="layout">
    <aside class="sidebar">
      <div class="sidebar-logo">
        <span class="logo-icon">🤖</span>
        <span class="logo-text">AI助手</span>
      </div>

      <nav class="sidebar-nav">
        <router-link to="/home"      class="nav-item" :class="{ active: $route.path === '/home' }">
          <el-icon><DataAnalysis /></el-icon><span>数据统计</span>
        </router-link>
        <router-link to="/chat"      class="nav-item" :class="{ active: $route.path.startsWith('/chat') }">
          <el-icon><ChatDotRound /></el-icon><span>AI 对话</span>
        </router-link>
        <router-link to="/knowledge" class="nav-item" :class="{ active: $route.path.startsWith('/knowledge') }">
          <el-icon><Collection /></el-icon><span>知识库</span>
        </router-link>
        <router-link to="/draw"      class="nav-item" :class="{ active: $route.path.startsWith('/draw') }">
          <el-icon><Picture /></el-icon><span>AI 绘画</span>
        </router-link>
      </nav>

      <div class="sidebar-bottom">
        <router-link to="/profile" class="nav-item profile-link"
                     :class="{ active: $route.path === '/profile' }">
          <div class="user-avatar-small">{{ avatarChar }}</div>
          <span>{{ authStore.user?.username }}</span>
        </router-link>
        <el-button text @click="handleLogout" class="logout-btn">
          <el-icon><SwitchButton /></el-icon>
        </el-button>
      </div>
    </aside>

    <main class="main-content">
      <router-view />
    </main>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox, ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { DataAnalysis, ChatDotRound, Collection, Picture, SwitchButton } from '@element-plus/icons-vue'

const router = useRouter()
const authStore = useAuthStore()

const avatarChar = computed(() => {
  const avatar = authStore.user?.avatar
  if (avatar) return avatar
  return authStore.user?.username?.charAt(0).toUpperCase() || '?'
})

async function handleLogout() {
  await ElMessageBox.confirm('确定要退出登录吗？', '提示', { type: 'warning' })
  authStore.logout()
  ElMessage.success('已退出登录')
  router.push('/login')
}
</script>

<style scoped>
.layout { display: flex; height: 100vh; overflow: hidden; }

.sidebar {
  width: 200px; background: #1a1a2e; display: flex;
  flex-direction: column; flex-shrink: 0;
}

.sidebar-logo {
  display: flex; align-items: center; gap: 10px;
  padding: 20px 20px 16px; border-bottom: 1px solid rgba(255,255,255,0.1);
}
.logo-icon { font-size: 24px; }
.logo-text { color: white; font-size: 16px; font-weight: 700; }

.sidebar-nav {
  flex: 1; padding: 16px 12px;
  display: flex; flex-direction: column; gap: 4px;
}

.nav-item {
  display: flex; align-items: center; gap: 12px;
  padding: 12px 16px; border-radius: 10px;
  color: rgba(255,255,255,0.65); text-decoration: none;
  font-size: 14px; transition: all 0.2s;
}
.nav-item:hover { background: rgba(255,255,255,0.1); color: white; }
.nav-item.active { background: linear-gradient(135deg,#667eea,#764ba2); color: white; }
.nav-item .el-icon { font-size: 18px; }

.sidebar-bottom {
  padding: 12px; border-top: 1px solid rgba(255,255,255,0.1);
  display: flex; align-items: center; gap: 4px;
}
.profile-link { flex: 1; padding: 10px 12px; }
.user-avatar-small {
  width: 28px; height: 28px; border-radius: 50%;
  background: linear-gradient(135deg,#667eea,#764ba2);
  display: flex; align-items: center; justify-content: center;
  color: white; font-weight: 600; font-size: 13px; flex-shrink: 0;
}
.logout-btn { color: rgba(255,255,255,0.4) !important; padding: 8px !important; }
.logout-btn:hover { color: white !important; }

.main-content { flex: 1; overflow: hidden; display: flex; }
</style>
