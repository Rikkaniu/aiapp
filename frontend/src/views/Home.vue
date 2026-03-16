<template>
  <div class="home-page">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="header-left">
        <div class="greeting">
          <span class="greeting-wave">{{ greeting.wave }}</span>
          <h1>{{ greeting.text }}，<span class="username">{{ stats.username || '...' }}</span></h1>
        </div>
        <p class="subtitle">这是你的 AI 助手平台使用概览，今日也要加油 ✨</p>
      </div>
      <div class="header-right">
        <div class="date-badge">
          <el-icon><Calendar /></el-icon>
          <span>{{ currentDate }}</span>
        </div>
      </div>
    </div>

    <!-- 统计卡片 -->
    <div class="stats-grid" v-loading="loading">
      <div
        v-for="(card, i) in statCards" :key="card.key"
        class="stat-card"
        :style="{ animationDelay: i * 60 + 'ms' }"
        @click="$router.push(card.link)"
      >
        <div class="stat-card-bg" :style="{ background: card.bg }"></div>
        <div class="stat-content">
          <div class="stat-icon-wrap" :style="{ color: card.iconColor }">
            <span class="stat-icon">{{ card.icon }}</span>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ stats[card.key] ?? 0 }}</div>
            <div class="stat-label">{{ card.label }}</div>
          </div>
        </div>
        <div class="stat-arrow">→</div>
      </div>
    </div>

    <!-- 底部双列 -->
    <div class="content-grid">
      <!-- 最近对话 -->
      <div class="panel">
        <div class="panel-header">
          <div class="panel-title">
            <span class="panel-icon">🗨️</span>
            <span>最近对话</span>
          </div>
          <button class="view-all-btn" @click="$router.push('/chat')">查看全部 →</button>
        </div>

        <div class="recent-list" v-if="stats.recentConvs?.length">
          <div
            v-for="conv in stats.recentConvs"
            :key="conv.id"
            class="recent-item"
            @click="goToChat(conv.id)"
          >
            <div class="recent-avatar">
              <el-icon><ChatDotRound /></el-icon>
            </div>
            <div class="recent-body">
              <span class="recent-title">{{ conv.title }}</span>
              <span class="recent-time">{{ formatTime(conv.updatedAt) }}</span>
            </div>
            <div class="recent-arrow">›</div>
          </div>
        </div>
        <div v-else class="empty-state">
          <div class="empty-icon">💬</div>
          <p>暂无对话记录</p>
          <button class="empty-action" @click="$router.push('/chat')">开始第一次对话</button>
        </div>
      </div>

      <!-- 快捷入口 + 热门提示词 -->
      <div class="panel">
        <div class="panel-header">
          <div class="panel-title">
            <span class="panel-icon">⚡</span>
            <span>快捷入口</span>
          </div>
        </div>

        <div class="quick-grid">
          <div v-for="q in quickActions" :key="q.label"
               class="quick-card" @click="$router.push(q.link)">
            <div class="quick-icon" :style="{ background: q.bg }">{{ q.icon }}</div>
            <span class="quick-label">{{ q.label }}</span>
          </div>
        </div>

        <!-- 热门提示词 -->
        <div class="panel-header" style="margin-top: 20px; margin-bottom: 10px;">
          <div class="panel-title">
            <span class="panel-icon">✨</span>
            <span>热门提示词</span>
          </div>
        </div>
        <div class="tags-wrap">
          <div
            v-for="t in templates" :key="t.text"
            class="tag" @click="useTemplate(t.text)"
          >
            <span class="tag-icon">{{ t.icon }}</span>
            <span>{{ t.text }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { statsApi } from '@/api'
import { ChatDotRound, Calendar } from '@element-plus/icons-vue'

const router = useRouter()
const loading = ref(false)
const stats = ref({
  username: '', convCount: 0, msgCount: 0,
  drawCount: 0, kbCount: 0, favoriteCount: 0, recentConvs: []
})

const currentDate = computed(() => {
  return new Date().toLocaleDateString('zh-CN', { month: 'long', day: 'numeric', weekday: 'long' })
})

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6)  return { wave: '🌙', text: '夜深了' }
  if (h < 12) return { wave: '🌅', text: '早上好' }
  if (h < 18) return { wave: '☀️', text: '下午好' }
  return { wave: '🌆', text: '晚上好' }
})

const statCards = [
  { key: 'convCount',     label: '对话会话',   icon: '💬', bg: 'linear-gradient(135deg,rgba(91,108,249,0.08),rgba(91,108,249,0.02))', iconColor: '#5b6cf9', link: '/chat' },
  { key: 'msgCount',      label: '消息总数',   icon: '📨', bg: 'linear-gradient(135deg,rgba(240,147,251,0.08),rgba(245,87,108,0.02))', iconColor: '#f093fb', link: '/chat' },
  { key: 'drawCount',     label: '绘画作品',   icon: '🎨', bg: 'linear-gradient(135deg,rgba(79,172,254,0.08),rgba(0,242,254,0.02))', iconColor: '#4facfe', link: '/draw' },
  { key: 'favoriteCount', label: '收藏画作',   icon: '⭐', bg: 'linear-gradient(135deg,rgba(250,112,154,0.08),rgba(254,225,64,0.02))', iconColor: '#fa709a', link: '/draw' },
  { key: 'kbCount',       label: '知识库',     icon: '📚', bg: 'linear-gradient(135deg,rgba(67,233,123,0.08),rgba(56,249,215,0.02))', iconColor: '#43e97b', link: '/knowledge' },
]

const quickActions = [
  { label: '新建对话',  icon: '💬', bg: 'linear-gradient(135deg,#667eea,#764ba2)', link: '/chat'      },
  { label: 'AI 绘画',  icon: '🎨', bg: 'linear-gradient(135deg,#4facfe,#00f2fe)', link: '/draw'      },
  { label: '知识库',   icon: '📚', bg: 'linear-gradient(135deg,#43e97b,#38f9d7)', link: '/knowledge' },
  { label: '个人资料', icon: '👤', bg: 'linear-gradient(135deg,#fa709a,#fee140)', link: '/profile'   },
]

const templates = [
  { icon: '✍️', text: '帮我写一篇关于AI的文章' },
  { icon: '💡', text: '解释机器学习的基本原理' },
  { icon: '🔍', text: '分析这段代码有什么问题' },
  { icon: '🌍', text: '将以下内容翻译成英文' },
  { icon: '🎯', text: '制定一个学习计划' },
  { icon: '📊', text: '帮我生成数据分析报告' },
]

onMounted(async () => {
  loading.value = true
  try {
    const res = await statsApi.get()
    stats.value = res.data || stats.value
  } finally {
    loading.value = false
  }
})

function goToChat(convId) { router.push({ path: '/chat', query: { convId } }) }
function useTemplate(text) { router.push({ path: '/chat', query: { prompt: text } }) }

function formatTime(dateStr) {
  if (!dateStr) return ''
  const d = new Date(dateStr)
  const diff = Date.now() - d
  if (diff < 60000)    return '刚刚'
  if (diff < 3600000)  return Math.floor(diff / 60000) + ' 分钟前'
  if (diff < 86400000) return Math.floor(diff / 3600000) + ' 小时前'
  return d.toLocaleDateString('zh-CN', { month: 'short', day: 'numeric' })
}
</script>

<style scoped>
.home-page {
  flex: 1;
  padding: 28px 32px;
  overflow-y: auto;
  background: var(--bg-page);
  animation: fadeIn 0.3s ease;
}

/* ==================== 页面头部 ==================== */
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 28px;
}

.greeting {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 6px;
}

.greeting-wave { font-size: 24px; }

.greeting h1 {
  font-family: var(--font-serif);
  font-size: 24px;
  font-weight: 700;
  color: var(--text-primary);
  letter-spacing: -0.01em;
}

.username {
  color: var(--color-primary);
}

.subtitle {
  color: var(--text-muted);
  font-size: 13.5px;
}

.date-badge {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  background: var(--bg-card);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-full);
  font-size: 12.5px;
  color: var(--text-secondary);
  box-shadow: var(--shadow-sm);
}

/* ==================== 统计卡片 ==================== */
.stats-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 14px;
  margin-bottom: 20px;
}

.stat-card {
  position: relative;
  background: var(--bg-card);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  padding: 18px;
  cursor: pointer;
  overflow: hidden;
  transition: all var(--transition-normal);
  animation: fadeInUp 0.4s ease both;
  box-shadow: var(--shadow-sm);
}

.stat-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-md);
  border-color: var(--border-color-dark);
}

.stat-card-bg {
  position: absolute;
  inset: 0;
  opacity: 0;
  transition: opacity var(--transition-normal);
}
.stat-card:hover .stat-card-bg { opacity: 1; }

.stat-content {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
}

.stat-icon {
  font-size: 26px;
  display: block;
  transition: transform var(--transition-normal);
}
.stat-card:hover .stat-icon { transform: scale(1.15); }

.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: var(--text-primary);
  line-height: 1;
  font-family: var(--font-serif);
}

.stat-label {
  font-size: 11.5px;
  color: var(--text-muted);
  margin-top: 3px;
}

.stat-arrow {
  position: absolute;
  bottom: 10px;
  right: 14px;
  font-size: 14px;
  color: var(--text-placeholder);
  opacity: 0;
  transform: translateX(-4px);
  transition: all var(--transition-fast);
}
.stat-card:hover .stat-arrow { opacity: 1; transform: translateX(0); }

/* ==================== 内容双列 ==================== */
.content-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

/* ==================== 通用面板 ==================== */
.panel {
  background: var(--bg-card);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  padding: 20px;
  box-shadow: var(--shadow-sm);
  animation: fadeInUp 0.4s 0.1s ease both;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.panel-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  font-size: 14px;
  color: var(--text-primary);
}

.panel-icon { font-size: 16px; }

.view-all-btn {
  background: none;
  border: none;
  font-size: 12.5px;
  color: var(--color-primary);
  cursor: pointer;
  font-weight: 500;
  padding: 0;
  transition: color var(--transition-fast);
}
.view-all-btn:hover { color: var(--color-primary-dark); }

/* ==================== 最近对话 ==================== */
.recent-list { display: flex; flex-direction: column; }

.recent-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 8px;
  border-radius: 8px;
  cursor: pointer;
  transition: background var(--transition-fast);
}

.recent-item:hover { background: var(--bg-hover); }

.recent-avatar {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: var(--color-primary-bg);
  color: var(--color-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  flex-shrink: 0;
}

.recent-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.recent-title {
  font-size: 13px;
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.recent-time {
  font-size: 11px;
  color: var(--text-muted);
}

.recent-arrow {
  font-size: 18px;
  color: var(--text-placeholder);
  opacity: 0;
  transition: opacity var(--transition-fast);
}
.recent-item:hover .recent-arrow { opacity: 1; }

/* 空状态 */
.empty-state {
  text-align: center;
  padding: 28px 16px;
}

.empty-icon { font-size: 36px; margin-bottom: 8px; }

.empty-state p {
  font-size: 13px;
  color: var(--text-muted);
  margin-bottom: 12px;
}

.empty-action {
  background: var(--color-primary-bg);
  color: var(--color-primary);
  border: 1px solid rgba(91,108,249,0.2);
  border-radius: var(--radius-sm);
  padding: 6px 16px;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all var(--transition-fast);
}
.empty-action:hover {
  background: var(--color-primary);
  color: white;
  box-shadow: var(--shadow-primary);
}

/* ==================== 快捷入口 ==================== */
.quick-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.quick-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  background: var(--bg-subtle);
  border: 1px solid var(--border-color);
  border-radius: 10px;
  cursor: pointer;
  transition: all var(--transition-fast);
}

.quick-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-md);
  border-color: var(--border-color-dark);
}

.quick-icon {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  flex-shrink: 0;
}

.quick-label {
  font-size: 13px;
  font-weight: 500;
  color: var(--text-secondary);
}

/* ==================== 标签 ==================== */
.tags-wrap {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.tag {
  display: flex;
  align-items: center;
  gap: 5px;
  background: var(--bg-subtle);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-full);
  padding: 5px 12px;
  font-size: 12px;
  color: var(--text-secondary);
  cursor: pointer;
  transition: all var(--transition-fast);
  white-space: nowrap;
}

.tag:hover {
  background: var(--color-primary-bg);
  border-color: rgba(91,108,249,0.3);
  color: var(--color-primary);
  transform: translateY(-1px);
}

.tag-icon { font-size: 13px; }

/* ==================== 响应式 ==================== */
@media (max-width: 1280px) {
  .stats-grid { grid-template-columns: repeat(3, 1fr); }
}
@media (max-width: 1024px) {
  .content-grid { grid-template-columns: 1fr; }
}
</style>
