<template>
  <div class="draw-page">
    <!-- 左侧控制面板 -->
    <aside class="ctrl-panel">
      <div class="ctrl-header">
        <h2 class="ctrl-title">
          <span class="ctrl-title-icon">🎨</span>
          AI 绘画
        </h2>
        <span class="ctrl-subtitle">智谱 CogView · 文生图</span>
      </div>

      <div class="ctrl-body">
        <!-- 提示词 -->
        <div class="ctrl-section">
          <div class="section-label">
            <span>提示词描述</span>
            <span class="label-tip">支持中文</span>
          </div>
          <el-input
            v-model="form.prompt"
            type="textarea"
            :rows="4"
            resize="none"
            placeholder="描述你想要的图片，例如：一只在樱花树下打盹的猫咪，光影柔和，电影感"
            class="prompt-input"
          />
          <button
            class="optimize-btn"
            :class="{ loading: optimizing }"
            :disabled="!form.prompt.trim() || optimizing"
            @click="optimizePrompt"
          >
            <span v-if="!optimizing">✨ AI 优化提示词</span>
            <span v-else>⏳ 优化中...</span>
          </button>
          <div v-if="optimizedHint" class="optimized-toast">
            <el-icon><Check /></el-icon>
            <span>{{ optimizedHint }}</span>
          </div>
        </div>

        <!-- 画面风格 -->
        <div class="ctrl-section">
          <div class="section-label">画面风格</div>
          <div class="style-grid">
            <div
              v-for="s in styles" :key="s.value"
              class="style-chip"
              :class="{ active: form.style === s.value }"
              @click="form.style = s.value"
            >
              <span class="style-emoji">{{ s.emoji }}</span>
              <span>{{ s.label }}</span>
            </div>
          </div>
        </div>

        <!-- 图片尺寸 -->
        <div class="ctrl-section">
          <div class="section-label">图片尺寸</div>
          <div class="size-grid">
            <div
              v-for="sz in sizes" :key="sz.value"
              class="size-chip"
              :class="{ active: currentSize === sz.value }"
              @click="setSize(sz)"
            >
              <span class="size-label">{{ sz.label }}</span>
              <span class="size-ratio">{{ sz.ratio }}</span>
            </div>
          </div>
        </div>

        <!-- 生成按钮 -->
        <button
          class="generate-btn"
          :class="{ loading: generating }"
          :disabled="generating || !form.prompt.trim()"
          @click="generateImage"
        >
          <span v-if="!generating" class="btn-inner">
            <el-icon><MagicStick /></el-icon>
            立即生成
          </span>
          <span v-else class="btn-inner">
            <span class="btn-loader"></span>
            AI 绘制中...
          </span>
        </button>

        <div class="info-hint">
          <el-icon><InfoFilled /></el-icon>
          <span>约 10~30 秒出图，请耐心等待</span>
        </div>
      </div>
    </aside>

    <!-- 右侧展示区 -->
    <main class="result-area">
      <!-- 当前结果 -->
      <div class="current-wrap">
        <!-- 空态 -->
        <div v-if="!currentImage && !generating" class="empty-canvas">
          <div class="empty-canvas-deco">
            <div class="deco-ring ring-1"></div>
            <div class="deco-ring ring-2"></div>
            <div class="deco-ring ring-3"></div>
            <span class="empty-emoji">🖼️</span>
          </div>
          <p class="empty-title">在左侧输入描述，点击生成</p>
          <p class="empty-sub">支持中文描述，AI 将为你创作专属图像</p>
        </div>

        <!-- 生成中骨架 -->
        <div v-if="generating" class="generating-state">
          <el-skeleton animated>
            <template #template>
              <el-skeleton-item variant="image" style="width:100%;height:380px;border-radius:14px" />
            </template>
          </el-skeleton>
          <div class="gen-progress">
            <div class="progress-bar"><div class="progress-fill"></div></div>
            <p class="gen-text">✨ AI 正在绘制，请稍等...</p>
          </div>
        </div>

        <!-- 结果图 -->
        <div v-if="currentImage && !generating" class="image-result">
          <div class="image-frame" :class="imgStatus">
            <img
              :src="currentImage.imageUrl"
              class="result-img"
              :style="{ opacity: imgStatus === 'done' ? 1 : 0 }"
              @load="onImageLoad"
              @error="onImageError"
              alt="AI生成图像"
            />
            <div v-if="imgStatus === 'loading'" class="img-overlay">
              <el-icon class="spin"><Loading /></el-icon>
              <span>图片加载中...</span>
            </div>
            <div v-if="imgStatus === 'error'" class="img-overlay error">
              <span class="error-emoji">😢</span>
              <p>图片加载失败</p>
              <button class="retry-btn" @click="retryShow">重试</button>
            </div>
          </div>

          <!-- 操作栏 -->
          <div v-if="imgStatus === 'done'" class="image-actions">
            <button class="action-btn" @click="downloadImage">
              <el-icon><Download /></el-icon> 下载
            </button>
            <button
              class="action-btn"
              :class="{ favored: currentImage.favorite }"
              @click="toggleFavorite"
            >
              <el-icon><Star /></el-icon>
              {{ currentImage.favorite ? '已收藏' : '收藏' }}
            </button>
            <button class="action-btn" @click="generateImage" :disabled="generating">
              <el-icon><Refresh /></el-icon> 重新生成
            </button>
          </div>

          <!-- 提示词显示 -->
          <div class="prompt-tag" v-if="currentImage.prompt">
            <span class="prompt-icon">📝</span>
            <span class="prompt-text">{{ currentImage.prompt }}</span>
          </div>
        </div>
      </div>

      <!-- 历史记录 -->
      <div class="history-section" v-if="historyItems.length > 0">
        <div class="history-header">
          <span class="history-title">历史记录</span>
          <div class="history-tabs">
            <button class="tab-btn" :class="{ active: !showFavorite }" @click="loadHistory(false)">全部</button>
            <button class="tab-btn" :class="{ active: showFavorite }" @click="loadHistory(true)">⭐ 收藏</button>
          </div>
        </div>
        <div class="history-grid">
          <div
            v-for="item in historyItems"
            :key="item.id"
            class="history-card"
            :class="{ active: currentImage?.id === item.id }"
            @click="selectHistory(item)"
          >
            <img :src="item.imageUrl" :alt="item.prompt" loading="lazy" />
            <div v-if="item.favorite" class="fav-badge">⭐</div>
            <button class="del-btn" @click.stop="deleteHistory(item.id)">
              <el-icon><Delete /></el-icon>
            </button>
          </div>
        </div>

        <div v-if="hasMore" class="load-more">
          <button class="load-more-btn" @click="loadMoreHistory" :disabled="historyLoading">
            {{ historyLoading ? '加载中...' : '加载更多' }}
          </button>
        </div>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick, InfoFilled, Download, Star, Refresh, Delete, Loading, Check } from '@element-plus/icons-vue'
import { drawApi } from '@/api'

const form = ref({ prompt: '', style: 'realistic', width: 1024, height: 1024 })
const currentSize = ref('1:1')
const generating = ref(false)
const optimizing = ref(false)
const optimizedHint = ref('')
const currentImage = ref(null)
const imgStatus = ref('loading') // loading | done | error
const historyItems = ref([])
const historyLoading = ref(false)
const hasMore = ref(false)
const showFavorite = ref(false)
const historyPage = ref(0)

const styles = [
  { value: 'realistic', label: '写实',   emoji: '📸' },
  { value: 'anime',     label: '动漫',   emoji: '✨' },
  { value: 'oil',       label: '油画',   emoji: '🖌️' },
  { value: 'sketch',    label: '素描',   emoji: '✏️' },
  { value: 'pixel',     label: '像素',   emoji: '🎮' },
  { value: 'fantasy',   label: '奇幻',   emoji: '🌟' },
]

const sizes = [
  { value: '1:1',  label: '方形',  ratio: '1:1',  w: 1024, h: 1024 },
  { value: '16:9', label: '横版',  ratio: '16:9', w: 1344, h: 768  },
  { value: '9:16', label: '竖版',  ratio: '9:16', w: 768,  h: 1344 },
]

onMounted(() => loadHistory())

function setSize(sz) {
  currentSize.value = sz.value
  form.value.width = sz.w
  form.value.height = sz.h
}

async function optimizePrompt() {
  if (!form.value.prompt.trim()) return
  optimizing.value = true
  optimizedHint.value = ''
  try {
    const res = await drawApi.optimize(form.value.prompt)
    if (res.code === 200) {
      form.value.prompt = res.data
      optimizedHint.value = '提示词已优化！'
      setTimeout(() => { optimizedHint.value = '' }, 3000)
    }
  } catch { ElMessage.error('优化失败') }
  finally { optimizing.value = false }
}

async function generateImage() {
  if (!form.value.prompt.trim() || generating.value) return
  generating.value = true
  currentImage.value = null
  try {
    const res = await drawApi.generate(form.value)
    if (res.code === 200) {
      currentImage.value = res.data
      imgStatus.value = 'loading'
      await loadHistory(showFavorite.value)
    } else { ElMessage.error(res.message || '生成失败') }
  } catch (e) { ElMessage.error('生成失败：' + e.message) }
  finally { generating.value = false }
}

function onImageLoad()  { imgStatus.value = 'done'  }
function onImageError() { imgStatus.value = 'error' }
function retryShow()    {
  if (currentImage.value) {
    imgStatus.value = 'loading'
    const url = currentImage.value.imageUrl
    currentImage.value = null
    nextTick(() => { currentImage.value = { ...currentImage.value, imageUrl: url + '?t=' + Date.now() } })
  }
}

async function downloadImage() {
  if (!currentImage.value) return
  const a = document.createElement('a')
  a.href = currentImage.value.imageUrl
  a.download = `ai-draw-${Date.now()}.png`
  a.click()
}

async function toggleFavorite() {
  if (!currentImage.value) return
  const res = await drawApi.toggleFavorite(currentImage.value.id)
  if (res.code === 200) {
    currentImage.value.favorite = !currentImage.value.favorite
    const h = historyItems.value.find(i => i.id === currentImage.value.id)
    if (h) h.favorite = currentImage.value.favorite
  }
}

async function loadHistory(fav = false) {
  showFavorite.value = fav
  historyPage.value = 0
  historyLoading.value = true
  try {
    const res = await drawApi.history(0, 12, fav)
    if (res.code === 200) {
      historyItems.value = res.data?.content || []
      hasMore.value = !res.data?.last
    }
  } finally { historyLoading.value = false }
}

async function loadMoreHistory() {
  historyPage.value++
  historyLoading.value = true
  try {
    const res = await drawApi.history(historyPage.value, 12, showFavorite.value)
    if (res.code === 200) {
      historyItems.value.push(...(res.data?.content || []))
      hasMore.value = !res.data?.last
    }
  } finally { historyLoading.value = false }
}

function selectHistory(item) {
  currentImage.value = item
  imgStatus.value = 'loading'
}

async function deleteHistory(id) {
  await drawApi.delete(id)
  historyItems.value = historyItems.value.filter(i => i.id !== id)
  if (currentImage.value?.id === id) { currentImage.value = null }
  ElMessage.success('已删除')
}
</script>

<script>
import { nextTick } from 'vue'
</script>

<style scoped>
.draw-page { flex: 1; display: flex; overflow: hidden; }

/* ==================== 控制面板 ==================== */
.ctrl-panel {
  width: 280px;
  flex-shrink: 0;
  background: var(--bg-card);
  border-right: 1px solid var(--border-color);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.ctrl-header {
  padding: 18px 18px 12px;
  border-bottom: 1px solid var(--border-color);
}

.ctrl-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: 3px;
}

.ctrl-title-icon { font-size: 18px; }

.ctrl-subtitle {
  font-size: 11.5px;
  color: var(--text-muted);
}

.ctrl-body { flex: 1; overflow-y: auto; padding: 14px; display: flex; flex-direction: column; gap: 16px; }

.ctrl-section { display: flex; flex-direction: column; gap: 8px; }

.section-label {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--text-secondary);
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.label-tip {
  font-size: 11px;
  color: var(--text-placeholder);
  font-weight: 400;
}

.prompt-input :deep(.el-textarea__inner) {
  font-size: 13px !important;
  line-height: 1.6 !important;
  min-height: 80px !important;
}

.optimize-btn {
  width: 100%;
  padding: 8px;
  border-radius: 7px;
  border: 1px dashed var(--color-primary);
  background: var(--color-primary-bg);
  color: var(--color-primary);
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  transition: all var(--transition-fast);
}
.optimize-btn:hover:not(:disabled) { background: var(--color-primary); color: white; box-shadow: var(--shadow-primary); }
.optimize-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.optimize-btn.loading { opacity: 0.7; }

.optimized-toast {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 10px;
  background: rgba(6,200,168,0.08);
  border: 1px solid rgba(6,200,168,0.2);
  border-radius: 6px;
  font-size: 12px;
  color: var(--color-accent);
  animation: fadeIn 0.2s ease;
}

/* 风格选择 */
.style-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 6px; }
.style-chip {
  padding: 7px 6px;
  border-radius: 8px;
  border: 1px solid var(--border-color);
  background: var(--bg-subtle);
  text-align: center;
  cursor: pointer;
  transition: all var(--transition-fast);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  font-size: 11.5px;
  color: var(--text-secondary);
}
.style-emoji { font-size: 18px; }
.style-chip:hover { border-color: var(--color-primary); color: var(--color-primary); }
.style-chip.active { border-color: var(--color-primary); background: var(--color-primary-bg); color: var(--color-primary); font-weight: 600; }

/* 尺寸选择 */
.size-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 6px; }
.size-chip {
  padding: 9px 6px;
  border-radius: 8px;
  border: 1px solid var(--border-color);
  background: var(--bg-subtle);
  text-align: center;
  cursor: pointer;
  transition: all var(--transition-fast);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
}
.size-label { font-size: 12px; font-weight: 600; color: var(--text-primary); }
.size-ratio { font-size: 10px; color: var(--text-muted); font-family: var(--font-mono); }
.size-chip:hover { border-color: var(--color-primary); }
.size-chip.active { border-color: var(--color-primary); background: var(--color-primary-bg); }
.size-chip.active .size-label { color: var(--color-primary); }

/* 生成按钮 */
.generate-btn {
  width: 100%;
  height: 44px;
  border-radius: 10px;
  border: none;
  background: linear-gradient(135deg, var(--color-primary), var(--color-primary-dark));
  color: white;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: all var(--transition-normal);
  box-shadow: 0 4px 16px var(--color-primary-glow);
  display: flex;
  align-items: center;
  justify-content: center;
}
.generate-btn:hover:not(:disabled) { transform: translateY(-2px); box-shadow: 0 8px 24px var(--color-primary-glow); }
.generate-btn:disabled { opacity: 0.6; cursor: not-allowed; transform: none; }
.generate-btn.loading { background: linear-gradient(135deg, #4b5cc4, #2e3a99); }

.btn-inner { display: flex; align-items: center; gap: 7px; }
.btn-loader {
  width: 16px; height: 16px;
  border: 2px solid rgba(255,255,255,0.4);
  border-top-color: white;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

.info-hint {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 10px;
  background: var(--bg-subtle);
  border-radius: 7px;
  font-size: 11.5px;
  color: var(--text-muted);
}

/* ==================== 结果区 ==================== */
.result-area {
  flex: 1;
  overflow-y: auto;
  padding: 20px;
  background: var(--bg-page);
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.current-wrap { min-height: 200px; }

/* 空态 */
.empty-canvas {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 300px;
  padding: 40px;
}

.empty-canvas-deco {
  position: relative;
  width: 100px; height: 100px;
  display: flex; align-items: center; justify-content: center;
  margin-bottom: 20px;
}

.deco-ring {
  position: absolute;
  border-radius: 50%;
  border: 1px solid var(--border-color);
  animation: pulse-ring 3s ease-in-out infinite;
}
.ring-1 { width: 60px; height: 60px; }
.ring-2 { width: 80px; height: 80px; animation-delay: 0.5s; opacity: 0.6; }
.ring-3 { width: 100px; height: 100px; animation-delay: 1s; opacity: 0.3; }
.empty-emoji { font-size: 40px; position: relative; z-index: 1; }

@keyframes pulse-ring {
  0%, 100% { transform: scale(1); opacity: var(--opacity, 1); }
  50% { transform: scale(1.05); opacity: calc(var(--opacity, 1) * 0.7); }
}

.empty-title { font-size: 15px; font-weight: 600; color: var(--text-secondary); margin-bottom: 6px; }
.empty-sub { font-size: 13px; color: var(--text-muted); }

/* 生成中 */
.generating-state { display: flex; flex-direction: column; gap: 12px; }

.gen-progress { display: flex; flex-direction: column; align-items: center; gap: 8px; }
.progress-bar {
  width: 200px; height: 3px;
  background: var(--border-color);
  border-radius: 2px;
  overflow: hidden;
}
.progress-fill {
  height: 100%;
  background: linear-gradient(90deg, var(--color-primary), var(--color-accent));
  border-radius: 2px;
  animation: progress 20s linear forwards;
}
@keyframes progress { from { width: 0; } to { width: 90%; } }
.gen-text { font-size: 13px; color: var(--text-muted); }

/* 结果图 */
.image-result { display: flex; flex-direction: column; gap: 12px; }

.image-frame {
  position: relative;
  border-radius: 14px;
  overflow: hidden;
  background: var(--border-color);
  box-shadow: var(--shadow-md);
  transition: box-shadow var(--transition-normal);
}
.image-frame.done:hover { box-shadow: var(--shadow-lg); }

.result-img {
  display: block;
  width: 100%;
  max-height: 500px;
  object-fit: contain;
  transition: opacity 0.4s ease;
}

.img-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background: rgba(255,255,255,0.9);
  font-size: 13px;
  color: var(--text-muted);
}
.img-overlay.error { background: rgba(255,240,240,0.95); color: #e74c3c; }
.error-emoji { font-size: 32px; }

.spin { animation: spin 1s linear infinite; font-size: 22px; color: var(--color-primary); }

.retry-btn {
  padding: 6px 16px;
  border-radius: 6px;
  border: none;
  background: var(--color-primary);
  color: white;
  font-size: 12px;
  cursor: pointer;
}

/* 操作栏 */
.image-actions { display: flex; gap: 8px; flex-wrap: wrap; }

.action-btn {
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 7px 14px;
  border-radius: 8px;
  border: 1px solid var(--border-color);
  background: var(--bg-card);
  font-size: 13px;
  color: var(--text-secondary);
  cursor: pointer;
  transition: all var(--transition-fast);
  font-weight: 500;
}
.action-btn:hover { border-color: var(--color-primary); color: var(--color-primary); background: var(--color-primary-bg); }
.action-btn.favored { border-color: #f59e0b; color: #f59e0b; background: rgba(245,158,11,0.08); }
.action-btn:disabled { opacity: 0.5; cursor: not-allowed; }

/* 提示词展示 */
.prompt-tag {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  padding: 10px 12px;
  background: var(--bg-subtle);
  border: 1px solid var(--border-color);
  border-radius: 8px;
  font-size: 12.5px;
  color: var(--text-secondary);
}
.prompt-icon { flex-shrink: 0; }
.prompt-text { flex: 1; line-height: 1.5; }

/* ==================== 历史记录 ==================== */
.history-section {
  border-top: 1px solid var(--border-color);
  padding-top: 16px;
}

.history-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.history-title { font-size: 13.5px; font-weight: 600; color: var(--text-primary); }

.history-tabs { display: flex; gap: 4px; }

.tab-btn {
  padding: 4px 12px;
  border-radius: var(--radius-full);
  border: 1px solid var(--border-color);
  background: transparent;
  font-size: 12px;
  color: var(--text-muted);
  cursor: pointer;
  transition: all var(--transition-fast);
}
.tab-btn.active { background: var(--color-primary); border-color: var(--color-primary); color: white; }
.tab-btn:hover:not(.active) { border-color: var(--color-primary); color: var(--color-primary); }

.history-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(110px, 1fr));
  gap: 8px;
}

.history-card {
  position: relative;
  border-radius: 10px;
  overflow: hidden;
  aspect-ratio: 1;
  cursor: pointer;
  border: 2px solid transparent;
  transition: all var(--transition-fast);
}
.history-card img {
  width: 100%; height: 100%;
  object-fit: cover;
  display: block;
  transition: transform var(--transition-normal);
}
.history-card:hover { border-color: var(--color-primary); }
.history-card:hover img { transform: scale(1.05); }
.history-card.active { border-color: var(--color-primary); box-shadow: 0 0 0 2px var(--color-primary-glow); }

.fav-badge {
  position: absolute;
  top: 4px; right: 4px;
  font-size: 13px;
  filter: drop-shadow(0 1px 2px rgba(0,0,0,0.4));
}

.del-btn {
  position: absolute;
  bottom: 4px; right: 4px;
  width: 22px; height: 22px;
  border-radius: 5px;
  border: none;
  background: rgba(0,0,0,0.6);
  color: white;
  display: flex; align-items: center; justify-content: center;
  font-size: 12px;
  cursor: pointer;
  opacity: 0;
  transition: opacity var(--transition-fast);
}
.history-card:hover .del-btn { opacity: 1; }

.load-more { text-align: center; margin-top: 12px; }
.load-more-btn {
  padding: 7px 24px;
  border-radius: var(--radius-full);
  border: 1px solid var(--border-color);
  background: transparent;
  font-size: 13px;
  color: var(--text-secondary);
  cursor: pointer;
  transition: all var(--transition-fast);
}
.load-more-btn:hover { border-color: var(--color-primary); color: var(--color-primary); }
</style>
