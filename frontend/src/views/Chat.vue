<template>
  <div class="chat-page">
    <!-- 左侧：会话列表 -->
    <aside class="conv-list">
      <div class="conv-header">
        <span>对话历史</span>
        <el-button type="primary" size="small" @click="newConversation" :icon="Plus" circle />
      </div>

      <div class="conv-items" v-loading="loadingConvs">
        <div v-for="conv in conversations" :key="conv.id"
             class="conv-item"
             :class="{ active: currentConvId === conv.id }"
             @click="selectConversation(conv)">
          <el-icon class="conv-icon"><ChatDotRound /></el-icon>
          <span class="conv-title">{{ conv.title }}</span>
          <el-button
            class="conv-delete"
            text type="danger" size="small"
            @click.stop="deleteConversation(conv.id)"
            :icon="Delete"
          />
        </div>
        <div v-if="conversations.length === 0" class="empty-convs">
          <el-icon><ChatLineRound /></el-icon>
          <p>还没有对话，开始聊天吧！</p>
        </div>
      </div>
    </aside>

    <!-- 右侧：聊天区域 -->
    <div class="chat-area">
      <!-- 顶部工具栏 -->
      <div class="chat-toolbar">
        <div class="toolbar-left">
          <span class="toolbar-title">{{ currentConvTitle || 'AI 智能对话' }}</span>
        </div>
        <div class="toolbar-right">
          <!-- RAG开关 -->
          <el-switch v-model="useKb" active-text="知识库模式" inactive-text="" size="small" />
          <el-select v-if="useKb" v-model="selectedKbId" placeholder="选择知识库"
                     size="small" style="width:140px">
            <el-option v-for="kb in knowledgeBases" :key="kb.id" :label="kb.name" :value="kb.id" />
          </el-select>
        </div>
      </div>

      <!-- 消息列表 -->
      <div class="messages" ref="messagesRef">
        <!-- 欢迎语（无消息时显示） -->
        <div v-if="messages.length === 0" class="welcome">
          <div class="welcome-icon">🤖</div>
          <h3>你好，我是AI助手</h3>
          <p>你可以问我任何问题，我会尽力帮助你</p>
          <div class="quick-prompts">
            <el-tag v-for="p in quickPrompts" :key="p" @click="sendQuickPrompt(p)"
                    class="quick-tag" type="info" effect="plain">{{ p }}</el-tag>
          </div>
        </div>

        <!-- 消息气泡 -->
        <div v-for="msg in messages" :key="msg.id" class="message-wrapper" :class="msg.role">
          <!-- 头像 -->
          <div class="avatar" :class="msg.role">
            {{ msg.role === 'user' ? '我' : 'AI' }}
          </div>
          <!-- 消息内容 -->
          <div class="bubble" :class="msg.role">
            <div v-if="msg.role === 'assistant'" v-html="renderMarkdown(msg.content)" class="md-content" />
            <div v-else>{{ msg.content }}</div>
          </div>
        </div>

        <!-- 加载动画（AI思考中） -->
        <div v-if="aiThinking" class="message-wrapper assistant">
          <div class="avatar assistant">AI</div>
          <div class="bubble assistant thinking">
            <span class="dot"></span>
            <span class="dot"></span>
            <span class="dot"></span>
          </div>
        </div>
      </div>

      <!-- 底部输入框 -->
      <div class="input-area">
        <el-input
          v-model="inputText"
          type="textarea"
          :rows="3"
          placeholder="输入消息，Ctrl+Enter发送..."
          resize="none"
          @keydown.ctrl.enter="sendMessage"
        />
        <el-button
          type="primary"
          :loading="sending"
          @click="sendMessage"
          class="send-btn"
          size="large"
        >
          <el-icon v-if="!sending"><Promotion /></el-icon>
          发送
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Delete, ChatDotRound, ChatLineRound, Promotion } from '@element-plus/icons-vue'
import { chatApi, knowledgeApi } from '@/api'
import { marked } from 'marked'

// ========== 响应式状态 ==========
const conversations = ref([])
const messages = ref([])
const currentConvId = ref(null)
const currentConvTitle = ref('')
const inputText = ref('')
const sending = ref(false)
const aiThinking = ref(false)
const loadingConvs = ref(false)
const messagesRef = ref()

// RAG知识库
const useKb = ref(false)
const selectedKbId = ref(null)
const knowledgeBases = ref([])

// 快捷提示词
const quickPrompts = [
  '帮我写一篇关于AI的文章',
  '解释什么是机器学习',
  '给我推荐几本编程书籍',
  '如何提高学习效率？'
]

// ========== 初始化 ==========
onMounted(async () => {
  await loadConversations()
  await loadKnowledgeBases()
})

// ========== 对话管理 ==========
async function loadConversations() {
  loadingConvs.value = true
  try {
    const res = await chatApi.getConversations()
    conversations.value = res.data || []
  } finally {
    loadingConvs.value = false
  }
}

async function selectConversation(conv) {
  currentConvId.value = conv.id
  currentConvTitle.value = conv.title
  const res = await chatApi.getMessages(conv.id)
  messages.value = res.data || []
  scrollToBottom()
}

function newConversation() {
  currentConvId.value = null
  currentConvTitle.value = ''
  messages.value = []
  inputText.value = ''
}

async function deleteConversation(id) {
  await chatApi.deleteConversation(id)
  conversations.value = conversations.value.filter(c => c.id !== id)
  if (currentConvId.value === id) newConversation()
  ElMessage.success('已删除')
}

// ========== 发送消息 ==========
async function sendMessage() {
  const text = inputText.value.trim()
  if (!text) return
  if (sending.value) return

  // 立即显示用户消息
  messages.value.push({ id: Date.now(), role: 'user', content: text })
  inputText.value = ''
  sending.value = true
  aiThinking.value = true
  scrollToBottom()

  try {
    const res = await chatApi.sendMessage({
      conversationId: currentConvId.value,
      message: text,
      useKnowledgeBase: useKb.value,
      kbId: selectedKbId.value
    })

    aiThinking.value = false

    if (res.code === 200) {
      const { conversationId, reply, title } = res.data

      // 更新会话ID
      if (!currentConvId.value) {
        currentConvId.value = conversationId
        currentConvTitle.value = title
        // 刷新会话列表
        await loadConversations()
      }

      // 显示AI回复
      messages.value.push({ id: Date.now() + 1, role: 'assistant', content: reply })
      scrollToBottom()
    } else {
      ElMessage.error(res.message || 'AI回复失败')
    }
  } catch (e) {
    aiThinking.value = false
    ElMessage.error('发送失败：' + e.message)
  } finally {
    sending.value = false
  }
}

function sendQuickPrompt(prompt) {
  inputText.value = prompt
  sendMessage()
}

// ========== 知识库 ==========
async function loadKnowledgeBases() {
  const res = await knowledgeApi.list()
  knowledgeBases.value = res.data || []
}

// ========== 工具函数 ==========
function renderMarkdown(text) {
  if (!text) return ''
  return marked(text)
}

function scrollToBottom() {
  nextTick(() => {
    if (messagesRef.value) {
      messagesRef.value.scrollTop = messagesRef.value.scrollHeight
    }
  })
}
</script>

<style scoped>
.chat-page {
  display: flex;
  width: 100%;
  height: 100%;
  overflow: hidden;
}

/* 会话列表 */
.conv-list {
  width: 220px;
  background: white;
  border-right: 1px solid #f0f0f0;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}

.conv-header {
  padding: 16px;
  font-weight: 600;
  font-size: 14px;
  border-bottom: 1px solid #f0f0f0;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.conv-items {
  flex: 1;
  overflow-y: auto;
  padding: 8px;
}

.conv-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 8px;
  cursor: pointer;
  font-size: 13px;
  color: #555;
  transition: all 0.2s;
  position: relative;
}

.conv-item:hover {
  background: #f5f5f5;
}

.conv-item.active {
  background: #f0f0ff;
  color: #667eea;
}

.conv-title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.conv-delete {
  display: none;
  padding: 0 !important;
}

.conv-item:hover .conv-delete {
  display: flex;
}

.empty-convs {
  text-align: center;
  color: #999;
  padding: 40px 20px;
  font-size: 13px;
}

.empty-convs .el-icon {
  font-size: 32px;
  margin-bottom: 8px;
}

/* 聊天区域 */
.chat-area {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: #fafafa;
}

.chat-toolbar {
  padding: 12px 20px;
  background: white;
  border-bottom: 1px solid #f0f0f0;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.toolbar-title {
  font-weight: 600;
  font-size: 15px;
}

.toolbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

/* 消息列表 */
.messages {
  flex: 1;
  overflow-y: auto;
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

/* 欢迎语 */
.welcome {
  margin: auto;
  text-align: center;
  padding: 40px;
}

.welcome-icon { font-size: 56px; margin-bottom: 16px; }
.welcome h3 { font-size: 20px; color: #333; margin-bottom: 8px; }
.welcome p { color: #888; font-size: 14px; }

.quick-prompts {
  margin-top: 20px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
}

.quick-tag {
  cursor: pointer;
  transition: all 0.2s;
}

.quick-tag:hover {
  background: #667eea;
  border-color: #667eea;
  color: white;
}

/* 消息气泡 */
.message-wrapper {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  max-width: 85%;
}

.message-wrapper.user {
  flex-direction: row-reverse;
  margin-left: auto;
}

.avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  flex-shrink: 0;
}

.avatar.user {
  background: linear-gradient(135deg, #667eea, #764ba2);
  color: white;
}

.avatar.assistant {
  background: linear-gradient(135deg, #f093fb, #f5576c);
  color: white;
}

.bubble {
  padding: 12px 16px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  max-width: calc(100% - 48px);
  word-break: break-word;
}

.bubble.user {
  background: linear-gradient(135deg, #667eea, #764ba2);
  color: white;
  border-radius: 12px 2px 12px 12px;
}

.bubble.assistant {
  background: white;
  color: #333;
  box-shadow: 0 2px 8px rgba(0,0,0,0.06);
  border-radius: 2px 12px 12px 12px;
}

/* 思考动画 */
.thinking {
  display: flex;
  gap: 6px;
  align-items: center;
  padding: 16px;
}

.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #aaa;
  animation: bounce 1.4s infinite ease-in-out;
}

.dot:nth-child(2) { animation-delay: 0.2s; }
.dot:nth-child(3) { animation-delay: 0.4s; }

@keyframes bounce {
  0%, 80%, 100% { transform: scale(0.8); opacity: 0.5; }
  40% { transform: scale(1); opacity: 1; }
}

/* Markdown内容样式 */
.md-content :deep(p) { margin: 0 0 8px; }
.md-content :deep(p:last-child) { margin-bottom: 0; }
.md-content :deep(code) {
  background: #f0f0f0;
  padding: 2px 6px;
  border-radius: 4px;
  font-size: 13px;
  font-family: monospace;
}
.md-content :deep(pre) {
  background: #1e1e1e;
  color: #d4d4d4;
  padding: 12px;
  border-radius: 8px;
  overflow-x: auto;
  margin: 8px 0;
}
.md-content :deep(pre code) {
  background: none;
  padding: 0;
  color: inherit;
}
.md-content :deep(ul), .md-content :deep(ol) {
  padding-left: 20px;
  margin: 8px 0;
}
.md-content :deep(h1), .md-content :deep(h2), .md-content :deep(h3) {
  margin: 8px 0 4px;
  font-weight: 600;
}

/* 输入区域 */
.input-area {
  padding: 16px;
  background: white;
  border-top: 1px solid #f0f0f0;
  display: flex;
  gap: 12px;
  align-items: flex-end;
}

.input-area .el-textarea {
  flex: 1;
}

.send-btn {
  height: 68px;
  width: 80px;
  border-radius: 12px;
  font-size: 15px;
}
</style>
