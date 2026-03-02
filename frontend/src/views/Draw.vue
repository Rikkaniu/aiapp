<template>
  <div class="draw-page">
    <div class="draw-layout">

      <!-- 左侧：控制面板 -->
      <div class="control-panel">
        <h2 class="panel-title">🎨 AI 绘画</h2>

        <div class="control-section">
          <label class="control-label">提示词 <span class="tip">（支持中文）</span></label>
          <el-input v-model="form.prompt" type="textarea" :rows="4"
            placeholder="描述你想要的图片，例如：一只在樱花树下打盹的猫咪，日系插画风格"
            resize="none" />
        </div>

        <div class="control-section">
          <label class="control-label">画面风格</label>
          <div class="style-grid">
            <div v-for="s in styles" :key="s.value" class="style-item"
                 :class="{ active: form.style === s.value }" @click="form.style = s.value">
              <span class="style-emoji">{{ s.emoji }}</span>
              <span class="style-name">{{ s.label }}</span>
            </div>
          </div>
        </div>

        <div class="control-section">
          <label class="control-label">图片尺寸</label>
          <div class="size-grid">
            <div v-for="sz in sizes" :key="sz.value" class="size-item"
                 :class="{ active: currentSize === sz.value }" @click="setSize(sz)">
              {{ sz.label }}
            </div>
          </div>
        </div>

        <el-button type="primary" :loading="generating" @click="generateImage"
                   class="generate-btn" size="large">
          <el-icon v-if="!generating"><MagicStick /></el-icon>
          {{ generating ? 'AI生成中...' : '立即生成' }}
        </el-button>

        <div class="hint-box">
          <el-icon><InfoFilled /></el-icon>
          <span>图片由后端下载保存到本地，生成后直接展示，无需访问外网</span>
        </div>
      </div>

      <!-- 右侧：图片展示区 -->
      <div class="image-area">
        <div class="current-image-wrap">

          <!-- 空状态 -->
          <div v-if="!currentImage && !generating" class="image-placeholder">
            <div style="font-size:56px;margin-bottom:12px">🖼️</div>
            <p>在左侧输入提示词，点击生成</p>
          </div>

          <!-- 正在调用API + 后端下载图片 -->
          <div v-if="generating" class="image-loading">
            <el-skeleton animated>
              <template #template>
                <el-skeleton-item variant="image" style="width:100%;height:360px;border-radius:10px" />
              </template>
            </el-skeleton>
            <p class="loading-text">✨ AI正在创作并下载图片，请稍等 30~90 秒...</p>
          </div>

          <!-- 图片已生成，显示结果 -->
          <div v-if="currentImage && !generating" class="result-area">

            <!-- 图片本体：始终渲染，通过事件知道加载状态 -->
            <img
              :key="currentImage.imageUrl"
              :src="currentImage.imageUrl"
              class="result-img"
              :style="{ opacity: imgStatus === 'done' ? 1 : 0, transition: 'opacity 0.3s' }"
              @load="onImageLoad"
              @error="onImageError"
            />

            <!-- loading遮罩 -->
            <div v-if="imgStatus === 'loading'" class="img-mask">
              <el-icon class="spin"><Loading /></el-icon>
              <p>图片加载中...</p>
            </div>

            <!-- error遮罩 -->
            <div v-if="imgStatus === 'error'" class="img-mask error-mask">
              <div style="font-size:36px">😢</div>
              <p style="font-weight:600">图片加载失败</p>
              <p style="font-size:12px;color:#999">请检查后端是否正常运行</p>
              <div style="display:flex;gap:8px;margin-top:8px">
                <el-button size="small" type="primary" @click="retryShow">重试</el-button>
                <el-button size="small" @click="openDirect">浏览器直接打开</el-button>
              </div>
            </div>

            <!-- 操作按钮（图片加载成功后显示） -->
            <div v-if="imgStatus === 'done'" class="image-actions">
              <el-button size="small" type="primary" @click="downloadImage">⬇️ 下载</el-button>
              <el-button size="small" @click="openDirect">🌐 新窗口打开</el-button>
            </div>
            <p v-if="imgStatus === 'done'" class="prompt-show">{{ currentImage.prompt }}</p>
          </div>

        </div>

        <!-- 历史记录 -->
        <div v-if="history.length > 0" class="history-section">
          <h3 class="history-title">历史作品</h3>
          <div class="history-grid">
            <div v-for="item in history" :key="item.id"
                 class="history-item" @click="viewHistory(item)">
              <img :src="item.imageUrl" loading="lazy" />
              <div class="history-overlay"><p>{{ item.prompt }}</p></div>
            </div>
          </div>
          <div style="text-align:center;margin-top:12px">
            <el-button v-if="hasMore" text @click="loadMoreHistory">加载更多</el-button>
          </div>
        </div>

      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick, InfoFilled, Loading } from '@element-plus/icons-vue'
import { drawApi } from '@/api'

const form = reactive({ prompt: '', style: 'realistic', width: 512, height: 512 })
const generating = ref(false)
const currentImage = ref(null)

/**
 * 图片加载状态：
 * idle    = 还没有图片
 * loading = img标签正在加载
 * done    = 加载成功
 * error   = 加载失败
 */
const imgStatus = ref('idle')

const history = ref([])
const historyPage = ref(0)
const hasMore = ref(true)
const currentSize = ref('512x512')

const styles = [
  { value: 'realistic', label: '写实', emoji: '📷' },
  { value: 'anime',     label: '动漫', emoji: '🌸' },
  { value: 'artistic',  label: '艺术', emoji: '🎭' },
  { value: 'sketch',    label: '素描', emoji: '✏️' }
]

const sizes = [
  { value: '512x512',  label: '512×512',      w: 512,  h: 512  },
  { value: '768x512',  label: '768×512 横版',  w: 768,  h: 512  },
  { value: '512x768',  label: '512×768 竖版',  w: 512,  h: 768  },
  { value: '1024x768', label: '1024×768 高清', w: 1024, h: 768  }
]

function setSize(sz) {
  currentSize.value = sz.value
  form.width = sz.w
  form.height = sz.h
}

onMounted(() => loadHistory())

// ===== 核心：生成图片 =====
async function generateImage() {
  if (!form.prompt.trim()) { ElMessage.warning('请输入提示词'); return }

  generating.value = true
  currentImage.value = null
  imgStatus.value = 'idle'

  try {
    const res = await drawApi.generate({
      prompt: form.prompt,
      style: form.style,
      width: form.width,
      height: form.height
    })

    if (res.code === 200) {
      // 关键：后端返回的 imageUrl 是 http://localhost:8080/api/draw/image/xxx.jpg
      // 浏览器可以直接访问，不需要走Vite代理
      imgStatus.value = 'loading'
      currentImage.value = res.data
      history.value.unshift(res.data)
    } else {
      ElMessage.error(res.message || '生成失败')
    }
  } catch (e) {
    ElMessage.error('生成失败：' + (e.message || '网络错误'))
  } finally {
    generating.value = false
  }
}

// img标签加载成功时触发
function onImageLoad() {
  imgStatus.value = 'done'
  ElMessage.success('🎉 图片生成成功！')
}

// img标签加载失败时触发
function onImageError() {
  imgStatus.value = 'error'
  console.error('图片加载失败，URL:', currentImage.value?.imageUrl)
}

// 重试：改变key强制img重新加载
function retryShow() {
  if (!currentImage.value) return
  const url = currentImage.value.imageUrl
  imgStatus.value = 'loading'
  currentImage.value = null
  setTimeout(() => {
    currentImage.value = { imageUrl: url + '?t=' + Date.now(), prompt: '重试中...' }
  }, 50)
}

function openDirect() {
  if (currentImage.value?.imageUrl) {
    window.open(currentImage.value.imageUrl, '_blank')
  }
}

function downloadImage() {
  if (!currentImage.value) return
  const a = document.createElement('a')
  a.href = currentImage.value.imageUrl
  a.target = '_blank'
  a.download = `ai-draw-${Date.now()}.jpg`
  a.click()
}

function viewHistory(item) {
  currentImage.value = item
  imgStatus.value = 'loading'
}

// ===== 历史记录 =====
async function loadHistory(append = false) {
  try {
    const res = await drawApi.history(historyPage.value)
    const items = res.data?.content || []
    if (append) history.value.push(...items)
    else history.value = items
    hasMore.value = !res.data?.last
  } catch (e) {
    // 忽略
  }
}

async function loadMoreHistory() {
  historyPage.value++
  await loadHistory(true)
}
</script>

<style scoped>
.draw-page { flex: 1; overflow: hidden; display: flex; }
.draw-layout { display: flex; width: 100%; height: 100%; overflow: hidden; }

/* 控制面板 */
.control-panel {
  width: 300px; background: white; padding: 24px;
  overflow-y: auto; border-right: 1px solid #f0f0f0; flex-shrink: 0;
}
.panel-title { font-size: 18px; font-weight: 700; margin-bottom: 20px; color: #1a1a2e; }
.control-section { margin-bottom: 20px; }
.control-label { display: block; font-size: 13px; font-weight: 600; color: #555; margin-bottom: 8px; }
.tip { color: #aaa; font-weight: 400; }

.style-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.style-item {
  border: 2px solid #f0f0f0; border-radius: 10px; padding: 10px;
  text-align: center; cursor: pointer; transition: all 0.2s;
}
.style-item:hover { border-color: #667eea; }
.style-item.active { border-color: #667eea; background: #f0f0ff; }
.style-emoji { display: block; font-size: 20px; margin-bottom: 4px; }
.style-name { font-size: 12px; color: #555; }

.size-grid { display: flex; flex-direction: column; gap: 6px; }
.size-item {
  border: 2px solid #f0f0f0; border-radius: 8px; padding: 8px 12px;
  font-size: 13px; cursor: pointer; text-align: center; transition: all 0.2s;
}
.size-item:hover { border-color: #667eea; }
.size-item.active { border-color: #667eea; background: #f0f0ff; color: #667eea; font-weight: 600; }

.generate-btn {
  width: 100%; height: 48px; font-size: 16px; border-radius: 10px;
  margin-bottom: 12px; background: linear-gradient(135deg,#667eea,#764ba2); border: none;
}
.hint-box {
  display: flex; align-items: flex-start; gap: 6px;
  padding: 10px; background: #f0f9ff; border-radius: 8px;
  font-size: 12px; color: #666; line-height: 1.5;
}

/* 图片展示区 */
.image-area { flex: 1; padding: 24px; overflow-y: auto; background: #f0f2f5; }

.current-image-wrap {
  background: white; border-radius: 12px; min-height: 320px;
  display: flex; align-items: center; justify-content: center;
  overflow: hidden; margin-bottom: 24px; position: relative;
  box-shadow: 0 2px 8px rgba(0,0,0,0.06);
}

.image-placeholder { text-align: center; color: #bbb; padding: 60px; }
.image-loading { text-align: center; padding: 20px; width: 100%; }
.loading-text { color: #888; font-size: 14px; margin-top: 16px; }

/* 结果区 */
.result-area { position: relative; width: 100%; min-height: 200px; }

.result-img {
  display: block; max-width: 100%; max-height: 520px;
  margin: 0 auto; border-radius: 8px;
}

/* 遮罩 */
.img-mask {
  position: absolute; inset: 0;
  background: rgba(255,255,255,0.95);
  display: flex; flex-direction: column;
  align-items: center; justify-content: center; gap: 10px;
  border-radius: 8px; z-index: 10; font-size: 14px; color: #666;
}
.error-mask { background: rgba(255,248,248,0.97); }

.spin { font-size: 32px; animation: spin 1s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }

.image-actions {
  display: flex; gap: 8px; justify-content: center; padding: 12px;
}
.prompt-show {
  text-align: center; font-size: 12px; color: #aaa;
  padding: 0 16px 12px; overflow: hidden;
  text-overflow: ellipsis; white-space: nowrap;
}

/* 历史记录 */
.history-section { margin-top: 4px; }
.history-title { font-size: 15px; font-weight: 600; margin-bottom: 12px; color: #555; }
.history-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
  gap: 10px; margin-bottom: 12px;
}
.history-item {
  aspect-ratio: 1; border-radius: 8px; overflow: hidden;
  cursor: pointer; position: relative; background: #f0f0f0;
  box-shadow: 0 2px 6px rgba(0,0,0,0.08); transition: transform 0.2s;
}
.history-item:hover { transform: scale(1.03); }
.history-item img { width: 100%; height: 100%; object-fit: cover; }
.history-overlay {
  position: absolute; inset: 0; background: rgba(0,0,0,0.6);
  display: flex; align-items: flex-end; padding: 8px;
  opacity: 0; transition: opacity 0.2s;
}
.history-item:hover .history-overlay { opacity: 1; }
.history-overlay p {
  color: white; font-size: 11px; line-height: 1.4;
  overflow: hidden; display: -webkit-box;
  -webkit-box-orient: vertical; -webkit-line-clamp: 2;
}
</style>
