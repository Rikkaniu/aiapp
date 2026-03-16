<template>
  <div class="kb-page">
    <!-- 页面头 -->
    <div class="page-header">
      <div class="header-info">
        <h1 class="page-title">
          <span class="page-icon">📚</span>
          知识库管理
        </h1>
        <p class="page-sub">上传文档，让 AI 基于你的内容精准回答</p>
      </div>
      <button class="create-btn" @click="showCreateDialog = true">
        <el-icon><Plus /></el-icon>
        新建知识库
      </button>
    </div>

    <!-- 知识库卡片列表 -->
    <div class="kb-grid" v-loading="loading">
      <div
        v-for="kb in knowledgeBases"
        :key="kb.id"
        class="kb-card"
      >
        <div class="kb-card-top">
          <div class="kb-icon-wrap">📖</div>
          <div class="kb-meta">
            <h3 class="kb-name">{{ kb.name }}</h3>
            <p class="kb-desc">{{ kb.description || '暂无描述' }}</p>
          </div>
          <button class="delete-btn" @click="deleteKb(kb.id)" title="删除">
            <el-icon><Delete /></el-icon>
          </button>
        </div>

        <div class="kb-stats">
          <div class="stat-pill">
            <el-icon><Document /></el-icon>
            <span>{{ kb.docCount || 0 }} 个文档块</span>
          </div>
          <span class="kb-date">{{ formatDate(kb.createdAt) }}</span>
        </div>

        <div class="kb-actions">
          <button class="kb-btn" @click="selectKb(kb)">
            <el-icon><View /></el-icon>
            查看文档
          </button>
          <button class="kb-btn primary" @click="openUpload(kb)">
            <el-icon><Upload /></el-icon>
            上传文档
          </button>
        </div>
      </div>

      <!-- 空状态 -->
      <div v-if="knowledgeBases.length === 0 && !loading" class="empty-state">
        <div class="empty-circle">📚</div>
        <h3>还没有知识库</h3>
        <p>创建知识库，上传文档，开始智能 RAG 问答</p>
        <button class="create-btn" @click="showCreateDialog = true">创建第一个知识库</button>
      </div>
    </div>

    <!-- 文档列表抽屉 -->
    <el-drawer
      v-model="showDocs"
      :title="`📖 ${currentKb?.name} · 文档列表`"
      size="440px"
      :close-on-click-modal="true"
    >
      <div v-if="docs.length > 0" class="docs-table-wrap">
        <el-table :data="docs" style="width:100%" size="small" stripe>
          <el-table-column label="文件名" prop="filename" show-overflow-tooltip />
          <el-table-column label="文档块数" prop="chunkCount" width="90" align="center" />
        </el-table>
      </div>
      <div v-else class="drawer-empty">
        <div style="font-size:40px;margin-bottom:10px">📄</div>
        <p>暂无文档，请先上传</p>
        <button class="kb-btn primary" @click="showDocs=false; openUpload(currentKb)">立即上传</button>
      </div>
    </el-drawer>

    <!-- 创建知识库对话框 -->
    <el-dialog v-model="showCreateDialog" title="✨ 新建知识库" width="440px">
      <el-form :model="createForm" ref="createFormRef" label-width="70px" class="create-form">
        <el-form-item label="名称" prop="name" :rules="[{required:true,message:'请输入名称'}]">
          <el-input v-model="createForm.name" placeholder="如：产品文档、技术规范" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="createForm.description" type="textarea" :rows="3" placeholder="知识库用途简介（可选）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateDialog = false">取消</el-button>
        <el-button type="primary" @click="createKb" :loading="creating">创建</el-button>
      </template>
    </el-dialog>

    <!-- 上传对话框 -->
    <el-dialog v-model="showUpload" :title="`上传文档 → 《${uploadKb?.name}》`" width="460px">
      <div class="upload-zone">
        <el-upload
          ref="uploadRef"
          :auto-upload="false"
          :limit="1"
          accept=".txt,.md"
          :on-change="onFileChange"
          drag
          class="file-uploader"
        >
          <div class="upload-inner">
            <el-icon class="upload-icon"><UploadFilled /></el-icon>
            <p class="upload-text">拖拽文件到此处，或 <em>点击选择</em></p>
            <p class="upload-hint">支持 .txt / .md 格式，最大 50MB</p>
          </div>
        </el-upload>
      </div>
      <template #footer>
        <el-button @click="showUpload = false">取消</el-button>
        <el-button type="primary" @click="uploadFile" :loading="uploading">上传并解析</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Delete, Document, Upload, UploadFilled, View } from '@element-plus/icons-vue'
import { knowledgeApi } from '@/api'

const loading = ref(false)
const knowledgeBases = ref([])
const docs = ref([])
const currentKb = ref(null)
const showDocs = ref(false)
const showCreateDialog = ref(false)
const showUpload = ref(false)
const uploadKb = ref(null)
const creating = ref(false)
const uploading = ref(false)
const selectedFile = ref(null)
const createForm = reactive({ name: '', description: '' })
const createFormRef = ref()

onMounted(loadKbs)

async function loadKbs() {
  loading.value = true
  try {
    const res = await knowledgeApi.list()
    knowledgeBases.value = res.data || []
  } finally { loading.value = false }
}

async function createKb() {
  await createFormRef.value.validate(async (valid) => {
    if (!valid) return
    creating.value = true
    try {
      await knowledgeApi.create(createForm.name, createForm.description)
      ElMessage.success('知识库创建成功')
      showCreateDialog.value = false
      Object.assign(createForm, { name: '', description: '' })
      await loadKbs()
    } finally { creating.value = false }
  })
}

async function deleteKb(id) {
  await ElMessageBox.confirm('删除后所有文档也将被清除，确定吗？', '删除确认', { type: 'warning' })
  await knowledgeApi.delete(id)
  ElMessage.success('已删除')
  await loadKbs()
}

async function selectKb(kb) {
  currentKb.value = kb
  const res = await knowledgeApi.getDocs(kb.id)
  docs.value = res.data || []
  showDocs.value = true
}

function openUpload(kb) {
  uploadKb.value = kb
  selectedFile.value = null
  showUpload.value = true
}

function onFileChange(file) { selectedFile.value = file.raw }

async function uploadFile() {
  if (!selectedFile.value) { ElMessage.warning('请先选择文件'); return }
  uploading.value = true
  try {
    const res = await knowledgeApi.upload(uploadKb.value.id, selectedFile.value)
    ElMessage.success(`上传成功！共 ${res.data?.chunkCount} 个文档块`)
    showUpload.value = false
    await loadKbs()
  } catch (e) {
    ElMessage.error('上传失败：' + e.message)
  } finally { uploading.value = false }
}

function formatDate(d) {
  if (!d) return ''
  return new Date(d).toLocaleDateString('zh-CN', { year: 'numeric', month: 'short', day: 'numeric' })
}
</script>

<style scoped>
.kb-page {
  flex: 1;
  padding: 28px 32px;
  overflow-y: auto;
  background: var(--bg-page);
  animation: fadeIn 0.3s ease;
}

/* ==================== 页头 ==================== */
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 24px;
}

.page-title {
  display: flex;
  align-items: center;
  gap: 9px;
  font-family: var(--font-serif);
  font-size: 22px;
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: 5px;
}

.page-icon { font-size: 22px; }
.page-sub { font-size: 13px; color: var(--text-muted); padding-left: 32px; }

.create-btn {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 9px 18px;
  border-radius: var(--radius-sm);
  border: none;
  background: var(--color-primary);
  color: white;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  transition: all var(--transition-fast);
  box-shadow: 0 2px 12px var(--color-primary-glow);
  white-space: nowrap;
}
.create-btn:hover { background: var(--color-primary-light); transform: translateY(-1px); box-shadow: var(--shadow-primary); }

/* ==================== 知识库网格 ==================== */
.kb-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
}

.kb-card {
  background: var(--bg-card);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  padding: 18px;
  box-shadow: var(--shadow-sm);
  transition: all var(--transition-normal);
  animation: fadeInUp 0.35s ease both;
}

.kb-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-md);
  border-color: var(--border-color-dark);
}

.kb-card-top {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 12px;
}

.kb-icon-wrap { font-size: 28px; flex-shrink: 0; margin-top: 2px; }

.kb-meta { flex: 1; min-width: 0; }
.kb-name { font-size: 15px; font-weight: 600; color: var(--text-primary); margin-bottom: 4px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.kb-desc { font-size: 12px; color: var(--text-muted); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

.delete-btn {
  width: 28px; height: 28px;
  border-radius: 7px;
  border: none;
  background: transparent;
  color: var(--text-placeholder);
  display: flex; align-items: center; justify-content: center;
  cursor: pointer;
  font-size: 14px;
  transition: all var(--transition-fast);
  flex-shrink: 0;
}
.delete-btn:hover { background: rgba(246,78,96,0.1); color: #f64e60; }

.kb-stats {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 0;
  border-top: 1px solid var(--border-color);
  border-bottom: 1px solid var(--border-color);
  margin-bottom: 12px;
}

.stat-pill {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--text-secondary);
}

.kb-date { font-size: 11.5px; color: var(--text-muted); }

.kb-actions { display: flex; gap: 8px; }

.kb-btn {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 7px 10px;
  border-radius: 7px;
  border: 1px solid var(--border-color);
  background: var(--bg-subtle);
  font-size: 12.5px;
  color: var(--text-secondary);
  cursor: pointer;
  transition: all var(--transition-fast);
  font-weight: 500;
}
.kb-btn:hover { border-color: var(--color-primary); color: var(--color-primary); background: var(--color-primary-bg); }
.kb-btn.primary { background: var(--color-primary); border-color: var(--color-primary); color: white; }
.kb-btn.primary:hover { background: var(--color-primary-light); box-shadow: var(--shadow-primary); }

/* ==================== 空状态 ==================== */
.empty-state {
  grid-column: 1 / -1;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 64px 32px;
  background: var(--bg-card);
  border: 1px dashed var(--border-color);
  border-radius: var(--radius-lg);
  text-align: center;
}
.empty-circle {
  font-size: 52px;
  width: 90px; height: 90px;
  background: var(--bg-subtle);
  border-radius: 50%;
  display: flex; align-items: center; justify-content: center;
  margin-bottom: 16px;
}
.empty-state h3 { font-size: 17px; font-weight: 600; color: var(--text-primary); margin-bottom: 6px; }
.empty-state p { font-size: 13.5px; color: var(--text-muted); margin-bottom: 20px; }

/* ==================== 抽屉 ==================== */
.docs-table-wrap { animation: fadeIn 0.25s ease; }
.drawer-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 40px;
  text-align: center;
  color: var(--text-muted);
  font-size: 13px;
}

/* ==================== 上传 ==================== */
.upload-zone { padding: 4px 0; }
.file-uploader :deep(.el-upload-dragger) {
  border-radius: var(--radius-md) !important;
  border-color: var(--border-color) !important;
  background: var(--bg-subtle) !important;
  padding: 30px !important;
  transition: all var(--transition-fast) !important;
}
.file-uploader :deep(.el-upload-dragger:hover),
.file-uploader :deep(.el-upload-dragger.is-dragover) {
  border-color: var(--color-primary) !important;
  background: var(--color-primary-bg) !important;
}

.upload-inner { display: flex; flex-direction: column; align-items: center; gap: 8px; }
.upload-icon { font-size: 36px; color: var(--text-muted); }
.upload-text { font-size: 14px; color: var(--text-secondary); }
.upload-text em { color: var(--color-primary); font-style: normal; font-weight: 600; }
.upload-hint { font-size: 12px; color: var(--text-muted); }

.create-form { padding: 4px 0; }
</style>
