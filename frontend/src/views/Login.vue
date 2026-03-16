<template>
  <div class="auth-page">
    <!-- 左侧装饰区 -->
    <div class="auth-left">
      <div class="left-content">
        <div class="left-logo">
          <div class="logo-icon">
            <svg width="28" height="28" viewBox="0 0 24 24" fill="none">
              <path d="M12 2L2 7l10 5 10-5-10-5z" fill="white" opacity="0.9"/>
              <path d="M2 17l10 5 10-5" stroke="white" stroke-width="1.5" stroke-linecap="round" fill="none"/>
              <path d="M2 12l10 5 10-5" stroke="white" stroke-width="1.5" stroke-linecap="round" fill="none" opacity="0.6"/>
            </svg>
          </div>
          <span>AI 助手平台</span>
        </div>

        <div class="left-headline">
          <h1>探索AI的<br /><em>无限可能</em></h1>
          <p>智能对话 · 知识库管理 · AI 创意绘画<br />一站式 AI 助手，让工作更高效</p>
        </div>

        <div class="feature-list">
          <div v-for="f in features" :key="f.text" class="feature-item">
            <div class="feature-dot"></div>
            <span>{{ f.text }}</span>
          </div>
        </div>

        <!-- 装饰性浮动卡片 -->
        <div class="deco-cards">
          <div class="deco-card deco-card--1">
            <span class="deco-icon">💬</span>
            <div>
              <div class="deco-title">AI 对话</div>
              <div class="deco-sub">流式打字机效果</div>
            </div>
          </div>
          <div class="deco-card deco-card--2">
            <span class="deco-icon">🎨</span>
            <div>
              <div class="deco-title">AI 绘画</div>
              <div class="deco-sub">一句话生成图像</div>
            </div>
          </div>
        </div>
      </div>

      <!-- 背景装饰 -->
      <div class="bg-orb bg-orb--1"></div>
      <div class="bg-orb bg-orb--2"></div>
      <div class="bg-grid"></div>
    </div>

    <!-- 右侧登录表单 -->
    <div class="auth-right">
      <div class="form-container">
        <!-- 头部 -->
        <div class="form-header">
          <h2>欢迎回来</h2>
          <p>登录你的账号，继续使用 AI 助手</p>
        </div>

        <!-- 表单 -->
        <el-form :model="form" :rules="rules" ref="formRef" class="login-form">
          <el-form-item prop="username">
            <label class="field-label">用户名</label>
            <el-input
              v-model="form.username"
              placeholder="请输入用户名"
              size="large"
              :prefix-icon="User"
              clearable
            />
          </el-form-item>

          <el-form-item prop="password">
            <label class="field-label">密码</label>
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              size="large"
              :prefix-icon="Lock"
              show-password
              @keyup.enter="handleLogin"
            />
          </el-form-item>

          <el-button
            type="primary"
            size="large"
            :loading="loading"
            @click="handleLogin"
            class="submit-btn"
          >
            <span v-if="!loading">登 录</span>
            <span v-else>登录中...</span>
          </el-button>
        </el-form>

        <!-- 演示账号提示 -->
        <div class="demo-hint">
          <el-icon><InfoFilled /></el-icon>
          <span>演示账号：<strong>admin</strong> / <strong>admin123</strong></span>
        </div>

        <!-- 底部跳转 -->
        <div class="form-footer">
          <span>还没有账号？</span>
          <button class="link-btn" @click="$router.push('/register')">立即注册 →</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, InfoFilled } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()
const formRef = ref()
const loading = ref(false)

const form = reactive({ username: '', password: '' })

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

const features = [
  { text: '基于 Ollama 的本地大模型对话' },
  { text: 'RAG 知识库，精准检索回答' },
  { text: '智谱 AI CogView 图像生成' },
  { text: 'SSE 流式输出打字机体验' },
]

async function handleLogin() {
  await formRef.value.validate()
  loading.value = true
  try {
    const ok = await authStore.login(form.username, form.password)
    if (ok) {
      ElMessage.success('登录成功，欢迎回来！')
      router.push('/home')
    }
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
/* ==================== 整体页面 ==================== */
.auth-page {
  min-height: 100vh;
  display: flex;
  font-family: var(--font-body);
}

/* ==================== 左侧装饰区 ==================== */
.auth-left {
  flex: 1;
  background: linear-gradient(150deg, #0f1623 0%, #1a1d3a 50%, #0d1f3c 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  overflow: hidden;
}

.left-content {
  position: relative;
  z-index: 2;
  padding: 48px;
  max-width: 480px;
  animation: fadeInUp 0.6s ease both;
}

.left-logo {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 52px;
  color: white;
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.logo-icon {
  width: 44px;
  height: 44px;
  background: linear-gradient(135deg, var(--color-primary), var(--color-accent));
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4px 16px rgba(91, 108, 249, 0.4);
}

.left-headline h1 {
  font-family: var(--font-serif);
  font-size: 42px;
  font-weight: 700;
  color: white;
  line-height: 1.25;
  margin-bottom: 16px;
  letter-spacing: -0.01em;
}

.left-headline h1 em {
  font-style: normal;
  background: linear-gradient(135deg, var(--color-primary-light), var(--color-accent));
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
}

.left-headline p {
  color: rgba(255,255,255,0.45);
  font-size: 14px;
  line-height: 1.8;
}

.feature-list {
  margin-top: 32px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.feature-item {
  display: flex;
  align-items: center;
  gap: 10px;
  color: rgba(255,255,255,0.6);
  font-size: 13.5px;
}

.feature-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--color-accent);
  flex-shrink: 0;
  box-shadow: 0 0 6px rgba(6, 200, 168, 0.6);
}

/* 装饰卡片 */
.deco-cards {
  position: absolute;
  bottom: 32px;
  right: -20px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.deco-card {
  background: rgba(255,255,255,0.06);
  backdrop-filter: blur(12px);
  border: 1px solid rgba(255,255,255,0.1);
  border-radius: 14px;
  padding: 12px 16px;
  display: flex;
  align-items: center;
  gap: 10px;
  color: white;
  min-width: 160px;
}

.deco-card--1 { animation: fadeInUp 0.8s 0.2s ease both; }
.deco-card--2 { animation: fadeInUp 0.8s 0.4s ease both; }

.deco-icon { font-size: 22px; }
.deco-title { font-size: 12px; font-weight: 600; line-height: 1.3; }
.deco-sub   { font-size: 10px; color: rgba(255,255,255,0.45); line-height: 1.3; }

/* 背景装饰 */
.bg-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(80px);
  pointer-events: none;
}

.bg-orb--1 {
  width: 400px; height: 400px;
  top: -100px; right: -100px;
  background: radial-gradient(circle, rgba(91,108,249,0.2), transparent 70%);
}

.bg-orb--2 {
  width: 300px; height: 300px;
  bottom: -80px; left: 20px;
  background: radial-gradient(circle, rgba(6,200,168,0.15), transparent 70%);
}

.bg-grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255,255,255,0.03) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255,255,255,0.03) 1px, transparent 1px);
  background-size: 48px 48px;
  pointer-events: none;
}

/* ==================== 右侧表单区 ==================== */
.auth-right {
  width: 460px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #ffffff;
  padding: 40px;
}

.form-container {
  width: 100%;
  max-width: 360px;
  animation: fadeInUp 0.5s 0.1s ease both;
}

.form-header {
  margin-bottom: 32px;
}

.form-header h2 {
  font-family: var(--font-serif);
  font-size: 28px;
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: 6px;
  letter-spacing: -0.01em;
}

.form-header p {
  color: var(--text-muted);
  font-size: 14px;
}

/* 表单 */
.login-form { display: flex; flex-direction: column; gap: 4px; }

.field-label {
  display: block;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-secondary);
  margin-bottom: 6px;
  letter-spacing: 0.01em;
}

.login-form :deep(.el-form-item) { margin-bottom: 16px; }
.login-form :deep(.el-form-item__content) { display: flex; flex-direction: column; }

.submit-btn {
  width: 100% !important;
  height: 46px !important;
  font-size: 15px !important;
  font-weight: 600 !important;
  letter-spacing: 0.05em !important;
  margin-top: 8px;
  border-radius: var(--radius-sm) !important;
  background: linear-gradient(135deg, var(--color-primary), var(--color-primary-dark)) !important;
  border: none !important;
  box-shadow: 0 4px 16px var(--color-primary-glow) !important;
  transition: all var(--transition-normal) !important;
}

.submit-btn:hover {
  transform: translateY(-2px) !important;
  box-shadow: 0 8px 24px var(--color-primary-glow) !important;
}

/* 演示账号提示 */
.demo-hint {
  margin-top: 16px;
  padding: 10px 14px;
  background: rgba(91, 108, 249, 0.06);
  border: 1px solid rgba(91, 108, 249, 0.12);
  border-radius: 8px;
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  color: var(--color-primary);
}

.demo-hint strong { font-weight: 600; }
.demo-hint .el-icon { flex-shrink: 0; }

/* 底部链接 */
.form-footer {
  margin-top: 24px;
  text-align: center;
  font-size: 13.5px;
  color: var(--text-muted);
}

.link-btn {
  background: none;
  border: none;
  color: var(--color-primary);
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  padding: 0 4px;
  transition: color var(--transition-fast);
}

.link-btn:hover { color: var(--color-primary-dark); text-decoration: underline; }
</style>
