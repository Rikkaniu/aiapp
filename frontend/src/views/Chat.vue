<template>
  <div class="chat-page">
    <!-- 左侧：会话列表 -->
    <div class="conv-panel">
      <div class="conv-header">
        <span class="panel-title">💬 对话</span>
        <el-button type="primary" size="small" @click="newConversation" :icon="Plus" circle />
      </div>
      <div class="conv-list">
        <div v-for="conv in conversations" :key="conv.id"
             class="conv-item" :class="{ active: currentConvId === conv.id }"
             @click="selectConversation(conv.id)">
          <div class="conv-title">{{ conv.title }}</div>
          <div class="conv-actions">
            <el-icon class="action-icon" @click.stop="exportConv(conv.id)" title="导出"><Download /></el-icon>
            <el-icon class="action-icon delete" @click.stop="deleteConv(conv.id)" title="删除"><Delete /></el-icon>
          </div>
        </div>
        <div v-if="conversations.length === 0" class="empty-tip">还没有对话，点击 + 开始</div>
      </div>
    </div>

    <!-- 右侧：聊天区 -->
    <div class="chat-area">
      <!-- 顶部工具栏 -->
      <div class="chat-toolbar">
        <div class="toolbar-left">
          <span class="conv-name">{{ currentTitle }}</span>
        </div>
        <div class="toolbar-right">
          <el-tooltip content="RAG知识库">
            <el-switch v-model="useKb" size="small" />
          </el-tooltip>
          <span style="font-size:12px;color:#888;margin-left:6px">知识库</span>
          <el-select v-if="useKb" v-model="selectedKbId" size="small"
                     placeholder="选择知识库" style="width:140px;margin-left:8px">
            <el-option v-for="kb in knowledgeBases" :key="kb.id" :label="kb.name" :value="kb.id" />
          </el-select>
          <!-- 流式开关 -->
          <el-tooltip content="打字机效果">
            <el-switch v-model="streamMode" size="small" style="margin-left:16px" />
          </el-tooltip>
          <span style="font-size:12px;color:#888;margin-left:6px">流式输出</span>
        </div>
      </div>

      <!-- 消息列表 -->
      <div class="messages-wrap" ref="messagesWrapRef">
        <!-- 欢迎页 -->
        <div v-if="messages.length === 0 && !currentConvId" class="welcome">
          <div class="welcome-icon">🤖</div>
          <h3>你好！我是 AI 助手</h3>
          <p>有什么可以帮助你的？</p>
          <div class="template-area">
            <p class="tpl-title">💡 试试这些提示词</p>
            <div class="template-grid">
              <div v-for="t in templates" :key="t.text"
                   class="tpl-item" @click="useTemplate(t.text)">
                <span class="tpl-icon">{{ t.icon }}</span>
                <span>{{ t.text }}</span>
              </div>
            </div>
          </div>
        </div>

        <!-- 消息列表 -->
        <div v-for="msg in messages" :key="msg.id"
             class="message" :class="msg.role">
          <div class="avatar">{{ msg.role === 'user' ? '我' : 'AI' }}</div>
          <div class="bubble-wrap">
            <div class="bubble" v-html="renderMarkdown(msg.content)" />
            <div class="msg-time">{{ formatTime(msg.createdAt) }}</div>
          </div>
        </div>

        <!-- 流式输出中的消息 -->
        <div v-if="streamingText" class="message assistant">
          <div class="avatar">AI</div>
          <div class="bubble-wrap">
            <div class="bubble streaming" v-html="renderMarkdown(streamingText)" />
          </div>
        </div>

        <!-- 加载中 -->
        <div v-if="loading && !streamingText" class="message assistant">
          <div class="avatar">AI</div>
          <div class="bubble loading-bubble">
            <span class="dot"></span><span class="dot"></span><span class="dot"></span>
          </div>
        </div>
      </div>

      <!-- 输入框 -->
      <div class="input-area">
        <div class="input-wrap">
          <el-input
            v-model="inputText"
            type="textarea"
            :rows="3"
            resize="none"
            placeholder="输入消息，Ctrl+Enter 发送..."
            @keydown.ctrl.enter="sendMessage"
          />
          <el-button type="primary" :loading="loading" @click="sendMessage"
                     class="send-btn" :disabled="!inputText.trim()">
            发送
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Delete, Download } from '@element-plus/icons-vue'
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

// 提示词模板库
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
  // 支持从首页跳转并携带提示词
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
  document.querySelector('.el-textarea__inner')?.focus()
}

async function sendMessage() {
  const text = inputText.value.trim()
  if (!text || loading.value) return

  // 添加用户消息到界面
  messages.value.push({ role: 'user', content: text, createdAt: new Date() })
  inputText.value = ''
  loading.value = true
  scrollToBottom()

  if (streamMode.value) {
    await sendStream(text)
  } else {
    await sendNormal(text)
  }
}

// 普通模式
async function sendNormal(text) {
  try {
    const res = await chatApi.sendMessage({
      message: text,
      conversationId: currentConvId.value,
      useKnowledgeBase: useKb.value,
      kbId: selectedKbId.value
    })
    if (res.code === 200) {
      if (!currentConvId.value) {
        currentConvId.value = res.data.conversationId
        currentTitle.value = res.data.title
        await loadConversations()
      }
      messages.value.push({ role: 'assistant', content: res.data.reply, createdAt: new Date() })
    }
  } catch (e) {
    ElMessage.error('发送失败')
  } finally {
    loading.value = false
    scrollToBottom()
  }
}

// 流式模式（SSE打字机效果）
async function sendStream(text) {
  streamingText.value = ''
  const token = localStorage.getItem('token')

  try {
    const response = await fetch('/api/chat/stream', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${token}`
      },
      body: JSON.stringify({
        message: text,
        conversationId: currentConvId.value,
        useKnowledgeBase: useKb.value,
        kbId: selectedKbId.value
      })
    })

    const reader = response.body.getReader()
    const decoder = new TextDecoder()

    while (true) {
      const { done, value } = await reader.read()
      if (done) break

      const chunk = decoder.decode(value, { stream: true })
      const lines = chunk.split('\n')

      for (const line of lines) {
        if (line.startsWith('data:')) {
          try {
            const data = JSON.parse(line.slice(5).trim())
            if (data.type === 'meta') {
              if (!currentConvId.value) {
                currentConvId.value = data.conversationId
                currentTitle.value = data.title
                await loadConversations()
              }
            } else if (data.type === 'token') {
              streamingText.value += data.content
              scrollToBottom()
            } else if (data.type === 'done') {
              // 流式结束：把完整回复加入消息列表
              messages.value.push({
                role: 'assistant',
                content: streamingText.value,
                createdAt: new Date()
              })
              streamingText.value = ''
            }
          } catch (e) { /* 忽略解析错误 */ }
        }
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

// 导出对话
function exportConv(id) {
  chatApi.exportConversation(id)
}

// 删除对话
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
  nextTick(() => {
    if (messagesWrapRef.value) {
      messagesWrapRef.value.scrollTop = messagesWrapRef.value.scrollHeight
    }
  })
}
</script>

<style scoped>
.chat-page { flex: 1; display: flex; overflow: hidden; }

/* 会话列表 */
.conv-panel {
  width: 220px; background: #f8f9fb; border-right: 1px solid #eee;
  display: flex; flex-direction: column; flex-shrink: 0;
}
.conv-header {
  padding: 16px; display: flex; align-items: center;
  justify-content: space-between; border-bottom: 1px solid #eee;
}
.panel-title { font-weight: 600; font-size: 14px; color: #333; }

.conv-list { flex: 1; overflow-y: auto; padding: 8px; }
.conv-item {
  padding: 10px 12px; border-radius: 8px; cursor: pointer;
  display: flex; align-items: center; gap: 6px;
  transition: background 0.2s; margin-bottom: 2px;
}
.conv-item:hover { background: #eef0f5; }
.conv-item.active { background: #e8e8ff; }
.conv-title { flex: 1; font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #444; }
.conv-actions { display: flex; gap: 4px; opacity: 0; transition: opacity 0.2s; }
.conv-item:hover .conv-actions { opacity: 1; }
.action-icon { font-size: 14px; color: #999; padding: 2px; border-radius: 4px; }
.action-icon:hover { color: #667eea; background: #f0f0ff; }
.action-icon.delete:hover { color: #f56c6c; background: #fff0f0; }
.empty-tip { color: #ccc; font-size: 12px; text-align: center; padding: 20px; }

/* 聊天区 */
.chat-area { flex: 1; display: flex; flex-direction: column; overflow: hidden; }

.chat-toolbar {
  padding: 12px 20px; border-bottom: 1px solid #eee;
  display: flex; align-items: center; justify-content: space-between;
  background: white;
}
.toolbar-left { display: flex; align-items: center; }
.conv-name { font-weight: 600; font-size: 14px; color: #333; }
.toolbar-right { display: flex; align-items: center; gap: 4px; }

/* 消息 */
.messages-wrap { flex: 1; overflow-y: auto; padding: 20px; background: #f5f7fa; }

.welcome { text-align: center; padding: 40px 20px; }
.welcome-icon { font-size: 60px; margin-bottom: 12px; }
.welcome h3 { font-size: 20px; color: #333; margin-bottom: 6px; }
.welcome p { color: #888; margin-bottom: 24px; }
.tpl-title { font-size: 13px; color: #888; margin-bottom: 12px; }
.template-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; max-width: 480px; margin: 0 auto; }
.tpl-item {
  background: white; border: 1px solid #eee; border-radius: 10px;
  padding: 12px; cursor: pointer; font-size: 13px; color: #555;
  display: flex; align-items: center; gap: 8px; transition: all 0.2s; text-align: left;
}
.tpl-item:hover { border-color: #667eea; color: #667eea; background: #f8f8ff; }
.tpl-icon { font-size: 18px; flex-shrink: 0; }

.message { display: flex; gap: 12px; margin-bottom: 16px; }
.message.user { flex-direction: row-reverse; }

.avatar {
  width: 36px; height: 36px; border-radius: 50%;
  display: flex; align-items: center; justify-content: center;
  font-size: 12px; font-weight: 700; flex-shrink: 0;
}
.message.user .avatar { background: #667eea; color: white; }
.message.assistant .avatar { background: #f093fb; color: white; }

.bubble-wrap { max-width: 70%; }
.bubble {
  padding: 12px 16px; border-radius: 12px;
  font-size: 14px; line-height: 1.7; word-break: break-word;
}
.message.user .bubble { background: #667eea; color: white; border-radius: 12px 2px 12px 12px; }
.message.assistant .bubble { background: white; border: 1px solid #eee; border-radius: 2px 12px 12px 12px; color: #333; }

/* 流式光标 */
.bubble.streaming::after { content: '▍'; animation: blink 0.7s infinite; color: #667eea; }
@keyframes blink { 0%,100% { opacity: 1; } 50% { opacity: 0; } }

.msg-time { font-size: 11px; color: #bbb; margin-top: 4px; text-align: right; }
.message.assistant .msg-time { text-align: left; }

/* 加载动画 */
.loading-bubble { display: flex; align-items: center; gap: 5px; padding: 14px 20px; }
.dot { width: 8px; height: 8px; background: #ccc; border-radius: 50%; animation: bounce 1.2s infinite; }
.dot:nth-child(2) { animation-delay: 0.2s; }
.dot:nth-child(3) { animation-delay: 0.4s; }
@keyframes bounce { 0%,80%,100% { transform: scale(0.8); opacity: 0.5; } 40% { transform: scale(1.2); opacity: 1; } }

/* 输入框 */
.input-area { padding: 16px; background: white; border-top: 1px solid #eee; }
.input-wrap { display: flex; gap: 10px; align-items: flex-end; }
.input-wrap .el-textarea { flex: 1; }
.send-btn { height: 72px; width: 72px; font-size: 14px; }

/* markdown样式 */
.bubble :deep(pre) { background: #1e1e2e; color: #cdd6f4; padding: 12px; border-radius: 8px; overflow-x: auto; font-size: 13px; }
.bubble :deep(code) { background: rgba(102,126,234,0.1); padding: 2px 6px; border-radius: 4px; font-size: 13px; }
.bubble :deep(pre code) { background: none; padding: 0; }
.bubble :deep(p) { margin: 0 0 8px; }
.bubble :deep(p:last-child) { margin: 0; }
.message.user .bubble :deep(code) { background: rgba(255,255,255,0.2); color: white; }
</style>
