<template>
  <div class="chat-page">
    <!-- 左侧会话列表 -->
    <aside class="conv-panel">
      <div class="conv-header">
        <span class="conv-header-title">
          <el-icon><ChatDotRound /></el-icon>
          对话列表
        </span>
        <button class="new-conv-btn" @click="newConversation" title="新建对话">
          <el-icon><Plus /></el-icon>
        </button>
      </div>

      <div class="conv-list">
        <div
          v-for="conv in conversations"
          :key="conv.id"
          class="conv-item"
          :class="{ active: currentConvId === conv.id }"
          @click="selectConversation(conv.id)"
        >
          <div class="conv-item-icon">
            <el-icon><ChatDotRound /></el-icon>
          </div>
          <div class="conv-item-body">
            <span class="conv-title">{{ conv.title }}</span>
          </div>
          <div class="conv-item-actions">
            <button class="icon-btn" @click.stop="exportConv(conv.id)" title="导出">
              <el-icon><Download /></el-icon>
            </button>
            <button class="icon-btn danger" @click.stop="deleteConv(conv.id)" title="删除">
              <el-icon><Delete /></el-icon>
            </button>
          </div>
        </div>

        <div v-if="conversations.length === 0" class="conv-empty">
          <div class="conv-empty-icon">💬</div>
          <p>点击右上角<strong>+</strong>开始对话</p>
        </div>
      </div>
    </aside>

    <!-- 右侧聊天区 -->
    <section class="chat-main">
      <!-- 顶部工具栏 -->
      <header class="chat-toolbar">
        <div class="toolbar-title">
          <el-icon class="toolbar-icon"><ChatDotRound /></el-icon>
          <span>{{ currentTitle }}</span>
        </div>
        <div class="toolbar-controls">
          <!-- 知识库 -->
          <div class="ctrl-group">
            <el-switch v-model="useKb" size="small" />
            <span class="ctrl-label">知识库</span>
            <transition name="slide-fade">
              <el-select
                v-if="useKb"
                v-model="selectedKbId"
                size="small"
                placeholder="选择知识库"
                class="kb-select"
              >
                <el-option v-for="kb in knowledgeBases" :key="kb.id" :label="kb.name" :value="kb.id" />
              </el-select>
            </transition>
          </div>
          <!-- 流式 -->
          <div class="ctrl-group ctrl-divider">
            <el-switch v-model="streamMode" size="small" />
            <span class="ctrl-label">流式输出</span>
          </div>
        </div>
      </header>

      <!-- 消息区 -->
      <div class="messages-wrap" ref="messagesWrapRef">
        <!-- 欢迎屏 -->
        <transition name="welcome-fade">
          <div v-if="messages.length === 0 && !currentConvId" class="welcome-screen">
            <div class="welcome-bot">🤖</div>
            <h2 class="welcome-title">你好！我是 AI 助手</h2>
            <p class="welcome-sub">有什么我可以帮你的吗？</p>
            <div class="tpl-section">
              <p class="tpl-heading">💡 试试这些提示词</p>
              <div class="tpl-grid">
                <div
                  v-for="t in templates" :key="t.text"
                  class="tpl-card"
                  @click="useTemplate(t.text)"
                >
                  <span class="tpl-icon">{{ t.icon }}</span>
                  <span class="tpl-text">{{ t.text }}</span>
                </div>
              </div>
            </div>
          </div>
        </transition>

        <!-- 消息列表 -->
        <div
          v-for="(msg, i) in messages"
          :key="msg.id || i"
          class="msg-row"
          :class="msg.role"
        >
          <div class="msg-avatar">
            <span v-if="msg.role === 'user'">我</span>
            <span v-else>AI</span>
          </div>
          <div class="msg-body">
            <div class="msg-bubble" v-html="renderMarkdown(msg.content)" />
            <div class="msg-meta">{{ formatTime(msg.createdAt) }}</div>
          </div>
        </div>

        <!-- 流式响应 -->
        <div v-if="streamingText" class="msg-row assistant">
          <div class="msg-avatar"><span>AI</span></div>
          <div class="msg-body">
            <div class="msg-bubble streaming" v-html="renderMarkdown(streamingText)" />
          </div>
        </div>

        <!-- 加载中 -->
        <div v-if="loading && !streamingText" class="msg-row assistant">
          <div class="msg-avatar"><span>AI</span></div>
          <div class="msg-body">
            <div class="msg-bubble loading-bubble">
              <span class="dot"></span>
              <span class="dot"></span>
              <span class="dot"></span>
            </div>
          </div>
        </div>
      </div>

      <!-- 输入区 -->
      <footer class="input-area">
        <div class="input-wrap">
          <el-input
            v-model="inputText"
            type="textarea"
            :rows="3"
            resize="none"
            placeholder="输入消息...  Ctrl + Enter 发送"
            class="msg-input"
            @keydown.ctrl.enter.prevent="sendMessage"
          />
          <div class="input-actions">
            <span class="input-hint">Ctrl ⏎</span>
            <el-button
              type="primary"
              :loading="loading"
              :disabled="!inputText.trim()"
              @click="sendMessage"
              class="send-btn"
            >
              <el-icon v-if="!loading"><Promotion /></el-icon>
              发送
            </el-button>
          </div>
        </div>
      </footer>
    </section>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Delete, Download, ChatDotRound, Promotion } from '@element-plus/icons-vue'
import { marked } from 'marked'
import { chatApi, knowledgeApi } from '@/api'

const route = useRoute()
const conversations = ref([])
const messages = ref([])
const currentConvId = ref(null)
const currentTitle = ref('新对话')
const inputText = ref('')
const loading = ref(false)
const useKb = ref(false)
const selectedKbId = ref(null)
const knowledgeBases = ref([])
const messagesWrapRef = ref()
const streamMode = ref(true)
const streamingText = ref('')

const templates = [
  { icon: '✍️', text: '帮我写一篇500字的文章，主题是：' },
  { icon: '💡', text: '用简单的语言解释：' },
  { icon: '🔍', text: '分析以下代码并找出问题：' },
  { icon: '🌍', text: '将以下内容翻译成英文：' },
  { icon: '📝', text: '帮我优化以下文字的表达方式：' },
  { icon: '🎯', text: '帮我制定一个关于...的学习计划' },
  { icon: '📊', text: '总结以下内容的要点：' },
  { icon: '🤔', text: '列举解决...问题的5种方案' },
]

onMounted(async () => {
  await loadConversations()
  await loadKnowledgeBases()
  if (route.query.prompt) inputText.value = route.query.prompt
  if (route.query.convId) selectConversation(Number(route.query.convId))
})

watch(() => route.query.prompt, (val) => { if (val) inputText.value = val })

async function loadConversations() {
  const res = await chatApi.getConversations()
  conversations.value = res.data || []
}

async function loadKnowledgeBases() {
  const res = await knowledgeApi.list()
  knowledgeBases.value = res.data || []
}

async function selectConversation(id) {
  currentConvId.value = id
  const conv = conversations.value.find(c => c.id === id)
  currentTitle.value = conv?.title || '对话'
  const res = await chatApi.getMessages(id)
  messages.value = res.data || []
  scrollToBottom()
}

function newConversation() {
  currentConvId.value = null
  messages.value = []
  currentTitle.value = '新对话'
  inputText.value = ''
}

function useTemplate(text) {
  inputText.value = text
}

async function sendMessage() {
  const text = inputText.value.trim()
  if (!text || loading.value) return
  messages.value.push({ role: 'user', content: text, createdAt: new Date() })
  inputText.value = ''
  loading.value = true
  scrollToBottom()
  streamMode.value ? await sendStream(text) : await sendNormal(text)
}

async function sendNormal(text) {
  try {
    const res = await chatApi.sendMessage({
      message: text, conversationId: currentConvId.value,
      useKnowledgeBase: useKb.value, kbId: selectedKbId.value
    })
    if (res.code === 200) {
      if (!currentConvId.value) {
        currentConvId.value = res.data.conversationId
        currentTitle.value = res.data.title
        await loadConversations()
      }
      messages.value.push({ role: 'assistant', content: res.data.reply, createdAt: new Date() })
    }
  } catch { ElMessage.error('发送失败') }
  finally { loading.value = false; scrollToBottom() }
}

async function sendStream(text) {
  streamingText.value = ''
  const token = localStorage.getItem('token')
  try {
    const response = await fetch('/api/chat/stream', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${token}` },
      body: JSON.stringify({ message: text, conversationId: currentConvId.value, useKnowledgeBase: useKb.value, kbId: selectedKbId.value })
    })
    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      for (const line of decoder.decode(value, { stream: true }).split('\n')) {
        if (!line.startsWith('data:')) continue
        try {
          const data = JSON.parse(line.slice(5).trim())
          if (data.type === 'meta' && !currentConvId.value) {
            currentConvId.value = data.conversationId
            currentTitle.value = data.title
            await loadConversations()
          } else if (data.type === 'token') {
            streamingText.value += data.content
            scrollToBottom()
          } else if (data.type === 'done') {
            messages.value.push({ role: 'assistant', content: streamingText.value, createdAt: new Date() })
            streamingText.value = ''
          }
        } catch {}
      }
    }
  } catch (e) {
    ElMessage.error('发送失败: ' + e.message)
    streamingText.value = ''
  } finally {
    loading.value = false
    scrollToBottom()
  }
}

function exportConv(id) { chatApi.exportConversation(id) }

async function deleteConv(id) {
  await ElMessageBox.confirm('确定删除这个对话吗？', '确认删除', { type: 'warning' })
  await chatApi.deleteConversation(id)
  conversations.value = conversations.value.filter(c => c.id !== id)
  if (currentConvId.value === id) newConversation()
  ElMessage.success('已删除')
}

function renderMarkdown(text) {
  if (!text) return ''
  try { return marked(text) } catch { return text }
}

function formatTime(date) {
  if (!date) return ''
  return new Date(date).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}

function scrollToBottom() {
  nextTick(() => { if (messagesWrapRef.value) messagesWrapRef.value.scrollTop = messagesWrapRef.value.scrollHeight })
}
</script>

<style scoped>
.chat-page { flex: 1; display: flex; overflow: hidden; height: 100%; }

/* ==================== 会话面板 ==================== */
.conv-panel {
  width: 230px;
  flex-shrink: 0;
  background: var(--bg-card);
  border-right: 1px solid var(--border-color);
  display: flex;
  flex-direction: column;
}

.conv-header {
  padding: 14px 14px 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--border-color);
}

.conv-header-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text-secondary);
}

.new-conv-btn {
  width: 28px; height: 28px;
  border-radius: 7px;
  border: 1px solid var(--border-color);
  background: var(--bg-subtle);
  color: var(--text-secondary);
  display: flex; align-items: center; justify-content: center;
  cursor: pointer;
  font-size: 14px;
  transition: all var(--transition-fast);
}
.new-conv-btn:hover { background: var(--color-primary); color: white; border-color: var(--color-primary); box-shadow: var(--shadow-primary); }

.conv-list { flex: 1; overflow-y: auto; padding: 8px; }

.conv-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 10px;
  border-radius: 9px;
  cursor: pointer;
  transition: background var(--transition-fast);
  margin-bottom: 2px;
  position: relative;
}
.conv-item:hover { background: var(--bg-hover); }
.conv-item.active { background: var(--color-primary-bg); }
.conv-item.active .conv-item-icon { color: var(--color-primary); }

.conv-item-icon {
  font-size: 14px;
  color: var(--text-muted);
  flex-shrink: 0;
  transition: color var(--transition-fast);
}

.conv-item-body { flex: 1; min-width: 0; }
.conv-title {
  display: block;
  font-size: 12.5px;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.conv-item.active .conv-title { color: var(--color-primary); font-weight: 500; }

.conv-item-actions {
  display: flex;
  gap: 2px;
  opacity: 0;
  transition: opacity var(--transition-fast);
}
.conv-item:hover .conv-item-actions { opacity: 1; }

.icon-btn {
  width: 22px; height: 22px;
  border-radius: 5px;
  border: none;
  background: transparent;
  color: var(--text-muted);
  display: flex; align-items: center; justify-content: center;
  cursor: pointer;
  font-size: 13px;
  transition: all var(--transition-fast);
}
.icon-btn:hover { background: var(--bg-hover); color: var(--color-primary); }
.icon-btn.danger:hover { color: #f64e60; background: rgba(246,78,96,0.08); }

.conv-empty {
  padding: 32px 16px;
  text-align: center;
}
.conv-empty-icon { font-size: 32px; margin-bottom: 8px; }
.conv-empty p { font-size: 12.5px; color: var(--text-muted); }
.conv-empty strong { color: var(--color-primary); }

/* ==================== 聊天主区域 ==================== */
.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: var(--bg-page);
}

.chat-toolbar {
  padding: 12px 20px;
  background: var(--bg-card);
  border-bottom: 1px solid var(--border-color);
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-shrink: 0;
}

.toolbar-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
}
.toolbar-icon { color: var(--color-primary); }

.toolbar-controls { display: flex; align-items: center; gap: 12px; }

.ctrl-group {
  display: flex;
  align-items: center;
  gap: 7px;
}

.ctrl-divider { padding-left: 12px; border-left: 1px solid var(--border-color); }

.ctrl-label {
  font-size: 12px;
  color: var(--text-muted);
  white-space: nowrap;
}

.kb-select { width: 140px; }

/* 过渡 */
.slide-fade-enter-active { transition: all 0.2s ease; }
.slide-fade-leave-active { transition: all 0.15s ease; }
.slide-fade-enter-from, .slide-fade-leave-to { width: 0; opacity: 0; }

/* ==================== 消息区 ==================== */
.messages-wrap {
  flex: 1;
  overflow-y: auto;
  padding: 20px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* 欢迎屏 */
.welcome-screen {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 20px;
  animation: fadeInUp 0.4s ease;
}

.welcome-bot { font-size: 56px; margin-bottom: 14px; }
.welcome-title { font-family: var(--font-serif); font-size: 22px; font-weight: 700; color: var(--text-primary); margin-bottom: 6px; }
.welcome-sub { color: var(--text-muted); font-size: 14px; margin-bottom: 28px; }

.tpl-section { width: 100%; max-width: 540px; }
.tpl-heading { font-size: 12.5px; color: var(--text-muted); text-align: center; margin-bottom: 12px; }
.tpl-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.tpl-card {
  background: var(--bg-card);
  border: 1px solid var(--border-color);
  border-radius: 10px;
  padding: 12px 14px;
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 13px;
  color: var(--text-secondary);
  transition: all var(--transition-fast);
  text-align: left;
}
.tpl-card:hover { border-color: var(--color-primary); color: var(--color-primary); background: var(--color-primary-bg); transform: translateY(-1px); box-shadow: var(--shadow-sm); }
.tpl-icon { font-size: 18px; flex-shrink: 0; }

.welcome-fade-enter-active { transition: all 0.3s ease; }
.welcome-fade-leave-active { transition: all 0.2s ease; }
.welcome-fade-enter-from, .welcome-fade-leave-to { opacity: 0; transform: scale(0.98); }

/* ==================== 消息行 ==================== */
.msg-row {
  display: flex;
  gap: 10px;
  animation: fadeInUp 0.25s ease;
}
.msg-row.user { flex-direction: row-reverse; }

.msg-avatar {
  width: 34px; height: 34px;
  border-radius: 9px;
  display: flex; align-items: center; justify-content: center;
  font-size: 12px;
  font-weight: 700;
  flex-shrink: 0;
  letter-spacing: 0;
}
.msg-row.user .msg-avatar { background: linear-gradient(135deg, var(--color-primary), var(--color-primary-dark)); color: white; }
.msg-row.assistant .msg-avatar { background: linear-gradient(135deg, #06c8a8, #4facfe); color: white; }

.msg-body { max-width: 68%; display: flex; flex-direction: column; gap: 4px; }
.msg-row.user .msg-body { align-items: flex-end; }

.msg-bubble {
  padding: 11px 15px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.7;
  word-break: break-word;
  transition: box-shadow var(--transition-fast);
}
.msg-row.user .msg-bubble {
  background: linear-gradient(135deg, var(--color-primary), var(--color-primary-dark));
  color: white;
  border-radius: 12px 2px 12px 12px;
  box-shadow: 0 2px 12px rgba(91,108,249,0.25);
}
.msg-row.assistant .msg-bubble {
  background: var(--bg-card);
  border: 1px solid var(--border-color);
  border-radius: 2px 12px 12px 12px;
  color: var(--text-primary);
  box-shadow: var(--shadow-sm);
}

/* 流式光标 */
.msg-bubble.streaming::after {
  content: '▍';
  animation: cursor-blink 0.7s infinite;
  color: var(--color-primary);
  margin-left: 2px;
}

/* 加载气泡 */
.loading-bubble { display: flex; align-items: center; gap: 5px; padding: 14px 18px !important; min-width: 60px; }
.dot {
  width: 7px; height: 7px;
  background: var(--text-muted);
  border-radius: 50%;
  animation: pulse-dot 1.2s infinite;
}
.dot:nth-child(2) { animation-delay: 0.2s; }
.dot:nth-child(3) { animation-delay: 0.4s; }

.msg-meta { font-size: 11px; color: var(--text-placeholder); }
.msg-row.user .msg-meta { text-align: right; }

/* Markdown 样式 */
.msg-bubble :deep(pre) {
  background: #1e1e2e;
  color: #cdd6f4;
  padding: 14px 16px;
  border-radius: 8px;
  overflow-x: auto;
  font-size: 13px;
  font-family: var(--font-mono);
  margin: 8px 0;
}
.msg-bubble :deep(code) {
  background: rgba(91,108,249,0.1);
  color: var(--color-primary);
  padding: 1px 5px;
  border-radius: 4px;
  font-size: 13px;
  font-family: var(--font-mono);
}
.msg-bubble :deep(pre code) { background: none; color: inherit; padding: 0; }
.msg-bubble :deep(p) { margin: 0 0 8px; }
.msg-bubble :deep(p:last-child) { margin: 0; }
.msg-bubble :deep(ul), .msg-bubble :deep(ol) { padding-left: 20px; margin: 6px 0; }
.msg-bubble :deep(li) { margin: 3px 0; }
.msg-bubble :deep(blockquote) {
  border-left: 3px solid var(--color-primary);
  padding-left: 12px;
  color: var(--text-muted);
  margin: 8px 0;
}
.msg-row.user .msg-bubble :deep(code) { background: rgba(255,255,255,0.2); color: white; }

/* ==================== 输入区 ==================== */
.input-area {
  padding: 14px 20px;
  background: var(--bg-card);
  border-top: 1px solid var(--border-color);
  flex-shrink: 0;
}

.input-wrap { display: flex; gap: 10px; align-items: flex-end; }
.msg-input { flex: 1; }
.msg-input :deep(.el-textarea__inner) {
  font-size: 14px;
  padding: 10px 14px;
  min-height: 72px !important;
  border-radius: var(--radius-sm) !important;
  border-color: var(--border-color) !important;
  resize: none;
}

.input-actions { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; }

.input-hint {
  font-size: 11px;
  color: var(--text-placeholder);
  font-family: var(--font-mono);
  white-space: nowrap;
}

.send-btn {
  height: 38px !important;
  padding: 0 18px !important;
  font-size: 13.5px !important;
  font-weight: 600 !important;
  display: flex !important;
  align-items: center !important;
  gap: 5px !important;
}
</style>
