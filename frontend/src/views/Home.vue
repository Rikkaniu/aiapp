<template>
  <div class="home-page">
    <div class="page-header">
      <div>
        <h2>👋 欢迎回来，{{ stats.username }}</h2>
        <p class="sub">这是你的AI助手平台使用概览</p>
      </div>
    </div>

    <!-- 统计卡片 -->
    <div class="stats-grid" v-loading="loading">
      <div class="stat-card" v-for="s in statCards" :key="s.key"
           :style="{ background: s.bg }" @click="$router.push(s.link)">
        <div class="stat-icon">{{ s.icon }}</div>
        <div class="stat-info">
          <div class="stat-value">{{ stats[s.key] ?? 0 }}</div>
          <div class="stat-label">{{ s.label }}</div>
        </div>
      </div>
    </div>

    <div class="bottom-area">
      <!-- 最近对话 -->
      <div class="panel">
        <div class="panel-header">
          <span>🗨️ 最近对话</span>
          <el-button text size="small" @click="$router.push('/chat')">查看全部 →</el-button>
        </div>
        <div class="recent-list">
          <div v-if="stats.recentConvs?.length === 0" class="empty-tip">暂无对话记录</div>
          <div v-for="conv in stats.recentConvs" :key="conv.id"
               class="recent-item" @click="goToChat(conv.id)">
            <el-icon><ChatDotRound /></el-icon>
            <span class="recent-title">{{ conv.title }}</span>
            <span class="recent-time">{{ formatTime(conv.updatedAt) }}</span>
          </div>
        </div>
      </div>

      <!-- 快捷操作 -->
      <div class="panel">
        <div class="panel-header"><span>⚡ 快捷操作</span></div>
        <div class="quick-actions">
          <div class="action-btn" @click="$router.push('/chat')">
            <div class="action-icon">💬</div>
            <span>新建对话</span>
          </div>
          <div class="action-btn" @click="$router.push('/draw')">
            <div class="action-icon">🎨</div>
            <span>AI 绘画</span>
          </div>
          <div class="action-btn" @click="$router.push('/knowledge')">
            <div class="action-icon">📚</div>
            <span>知识库</span>
          </div>
          <div class="action-btn" @click="$router.push('/profile')">
            <div class="action-icon">👤</div>
            <span>个人资料</span>
          </div>
        </div>

        <!-- 提示词模板 -->
        <div class="panel-header" style="margin-top:20px"><span>✨ 热门提示词</span></div>
        <div class="prompt-templates">
          <div v-for="t in templates" :key="t.text"
               class="template-tag" @click="useTemplate(t)">
            <span class="t-icon">{{ t.icon }}</span>{{ t.text }}
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { statsApi } from '@/api'
import { ChatDotRound } from '@element-plus/icons-vue'

const router = useRouter()
const loading = ref(false)
const stats = ref({ username: '', convCount: 0, msgCount: 0, drawCount: 0, kbCount: 0, favoriteCount: 0, recentConvs: [] })

const statCards = [
  { key: 'convCount',    label: '对话会话数', icon: '💬', bg: 'linear-gradient(135deg,#667eea,#764ba2)', link: '/chat' },
  { key: 'msgCount',     label: '消息总数',   icon: '📨', bg: 'linear-gradient(135deg,#f093fb,#f5576c)', link: '/chat' },
  { key: 'drawCount',    label: '绘画作品数', icon: '🎨', bg: 'linear-gradient(135deg,#4facfe,#00f2fe)', link: '/draw' },
  { key: 'favoriteCount',label: '收藏画作',   icon: '⭐', bg: 'linear-gradient(135deg,#fa709a,#fee140)', link: '/draw' },
  { key: 'kbCount',      label: '知识库数量', icon: '📚', bg: 'linear-gradient(135deg,#43e97b,#38f9d7)', link: '/knowledge' },
]

// 提示词模板库
const templates = [
  { icon: '✍️', text: '帮我写一篇关于AI技术的文章',  category: 'write' },
  { icon: '💡', text: '解释机器学习的基本原理',        category: 'explain' },
  { icon: '🔍', text: '分析这段代码有什么问题',        category: 'code' },
  { icon: '🌍', text: '将以下内容翻译成英文',          category: 'translate' },
  { icon: '📝', text: '帮我优化这段文字的表达',        category: 'write' },
  { icon: '🎯', text: '制定一个学习计划',              category: 'plan' },
  { icon: '🤔', text: '这个问题有哪些解决方案',        category: 'think' },
  { icon: '📊', text: '帮我生成一份数据分析报告',      category: 'data' },
]

onMounted(async () => {
  loading.value = true
  try {
    const res = await statsApi.get()
    stats.value = res.data
  } finally {
    loading.value = false
  }
})

function goToChat(convId) {
  router.push({ path: '/chat', query: { convId } })
}

function useTemplate(t) {
  router.push({ path: '/chat', query: { prompt: t.text } })
}

function formatTime(dateStr) {
  if (!dateStr) return ''
  const d = new Date(dateStr)
  const now = new Date()
  const diff = now - d
  if (diff < 60000)     return '刚刚'
  if (diff < 3600000)   return Math.floor(diff / 60000) + '分钟前'
  if (diff < 86400000)  return Math.floor(diff / 3600000) + '小时前'
  return d.toLocaleDateString('zh-CN')
}
</script>

<style scoped>
.home-page { flex: 1; padding: 24px; overflow-y: auto; background: #f0f2f5; }

.page-header { margin-bottom: 24px; }
.page-header h2 { font-size: 22px; color: #1a1a2e; font-weight: 700; }
.sub { color: #888; font-size: 13px; margin-top: 4px; }

/* 统计卡片 */
.stats-grid {
  display: grid; grid-template-columns: repeat(5, 1fr); gap: 16px; margin-bottom: 24px;
}
.stat-card {
  border-radius: 14px; padding: 20px; cursor: pointer;
  transition: transform 0.2s, box-shadow 0.2s;
  display: flex; align-items: center; gap: 14px;
}
.stat-card:hover { transform: translateY(-3px); box-shadow: 0 10px 30px rgba(0,0,0,0.15); }
.stat-icon { font-size: 32px; }
.stat-value { font-size: 28px; font-weight: 700; color: white; line-height: 1; }
.stat-label { font-size: 12px; color: rgba(255,255,255,0.85); margin-top: 4px; }

/* 底部两列 */
.bottom-area { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }

.panel { background: white; border-radius: 14px; padding: 20px; box-shadow: 0 2px 8px rgba(0,0,0,0.06); }

.panel-header {
  display: flex; align-items: center; justify-content: space-between;
  font-weight: 600; font-size: 14px; margin-bottom: 14px;
}

/* 最近对话 */
.recent-item {
  display: flex; align-items: center; gap: 10px;
  padding: 10px 0; border-bottom: 1px solid #f5f5f5;
  cursor: pointer; font-size: 13px; color: #555;
}
.recent-item:last-child { border-bottom: none; }
.recent-item:hover { color: #667eea; }
.recent-title { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.recent-time { color: #bbb; font-size: 11px; flex-shrink: 0; }
.empty-tip { color: #bbb; text-align: center; padding: 20px; font-size: 13px; }

/* 快捷操作 */
.quick-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.action-btn {
  background: #f8f8ff; border-radius: 10px; padding: 16px;
  text-align: center; cursor: pointer; transition: all 0.2s; font-size: 13px; color: #555;
}
.action-btn:hover { background: #f0f0ff; color: #667eea; transform: translateY(-1px); }
.action-icon { font-size: 24px; margin-bottom: 6px; }

/* 提示词模板 */
.prompt-templates { display: flex; flex-wrap: wrap; gap: 8px; }
.template-tag {
  background: #f5f5f5; border-radius: 20px; padding: 6px 14px;
  font-size: 12px; cursor: pointer; transition: all 0.2s; color: #555;
  display: flex; align-items: center; gap: 5px;
}
.template-tag:hover { background: #667eea; color: white; }
.t-icon { font-size: 14px; }

@media (max-width: 1200px) {
  .stats-grid { grid-template-columns: repeat(3, 1fr); }
  .bottom-area { grid-template-columns: 1fr; }
}
</style>
