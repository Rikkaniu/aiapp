<template>
  <div class="kb-page">
    <div class="page-header">
      <div>
        <h2>📚 知识库管理</h2>
        <p class="subtitle">上传文档，让AI基于你的内容精准回答</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="showCreateDialog = true">
        新建知识库
      </el-button>
    </div>

    <!-- 知识库列表 -->
    <div class="kb-grid" v-loading="loading">
      <div v-for="kb in knowledgeBases" :key="kb.id" class="kb-card">
        <div class="kb-card-header">
          <div class="kb-icon">📖</div>
          <div class="kb-info">
            <h3>{{ kb.name }}</h3>
            <p>{{ kb.description || '暂无描述' }}</p>
          </div>
          <el-button text type="danger" :icon="Delete" @click="deleteKb(kb.id)" />
        </div>
        <div class="kb-stats">
          <span>{{ kb.docCount || 0 }} 个文档块</span>
          <span>{{ formatDate(kb.createdAt) }}</span>
        </div>
        <div class="kb-actions">
          <el-button size="small" @click="selectKb(kb)">
            <el-icon><Document /></el-icon> 查看文档
          </el-button>
          <el-button size="small" type="primary" @click="openUpload(kb)">
            <el-icon><Upload /></el-icon> 上传文档
          </el-button>
        </div>
      </div>

      <!-- 空状态 -->
      <div v-if="knowledgeBases.length === 0" class="empty-state">
        <div class="empty-icon">📚</div>
        <h3>还没有知识库</h3>
        <p>创建知识库，上传文档，开始RAG智能问答</p>
        <el-button type="primary" @click="showCreateDialog = true">创建第一个知识库</el-button>
      </div>
    </div>

    <!-- 文档列表抽屉 -->
    <el-drawer v-model="showDocs" :title="`📖 ${currentKb?.name} - 文档列表`" size="400px">
      <div v-if="docs.length > 0">
        <el-table :data="docs" style="width: 100%">
          <el-table-column label="文件名" prop="filename" />
          <el-table-column label="文档块数" prop="chunkCount" width="90" align="center" />
        </el-table>
      </div>
      <el-empty v-else description="暂无文档，请先上传" />
    </el-drawer>

    <!-- 创建知识库对话框 -->
    <el-dialog v-model="showCreateDialog" title="新建知识库" width="420px">
      <el-form :model="createForm" ref="createFormRef" label-width="80px">
        <el-form-item label="名称" prop="name" :rules="[{required:true,message:'请输入名称'}]">
          <el-input v-model="createForm.name" placeholder="如：产品文档、技术规范" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="createForm.description" type="textarea" :rows="3"
                    placeholder="知识库用途（可选）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateDialog = false">取消</el-button>
        <el-button type="primary" @click="createKb" :loading="creating">创建</el-button>
      </template>
    </el-dialog>

    <!-- 上传文档对话框 -->
    <el-dialog v-model="showUpload" :title="`上传文档到《${uploadKb?.name}》`" width="440px">
      <div class="upload-area">
        <el-upload
          ref="uploadRef"
          :auto-upload="false"
          :limit="1"
          accept=".txt,.md"
          :on-change="onFileChange"
          drag
        >
          <el-icon class="upload-icon"><UploadFilled /></el-icon>
          <div class="upload-text">
            拖拽文件到此处，或
            <em>点击选择文件</em>
          </div>
          <template #tip>
            <div class="upload-tip">支持 .txt / .md 格式，最大50MB</div>
          </template>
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
import { Plus, Delete, Document, Upload, UploadFilled } from '@element-plus/icons-vue'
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
  } finally {
    loading.value = false
  }
}

async function createKb() {
  await createFormRef.value.validate(async (valid) => {
    if (!valid) return
    creating.value = true
    try {
      await knowledgeApi.create(createForm.name, createForm.description)
      ElMessage.success('知识库创建成功')
      showCreateDialog.value = false
      createForm.name = ''
      createForm.description = ''
      await loadKbs()
    } catch (e) {
      ElMessage.error(e.message)
    } finally {
      creating.value = false
    }
  })
}

async function deleteKb(id) {
  await ElMessageBox.confirm('删除后所有文档也将被清除，确定吗？', '警告', { type: 'warning' })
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

function onFileChange(file) {
  selectedFile.value = file.raw
}

async function uploadFile() {
  if (!selectedFile.value) {
    ElMessage.warning('请先选择文件')
    return
  }
  uploading.value = true
  try {
    const res = await knowledgeApi.upload(uploadKb.value.id, selectedFile.value)
    ElMessage.success(`上传成功！文档被分成 ${res.data.chunkCount} 个块`)
    showUpload.value = false
    await loadKbs()
  } catch (e) {
    ElMessage.error('上传失败：' + e.message)
  } finally {
    uploading.value = false
  }
}

function formatDate(dateStr) {
  if (!dateStr) return ''
  return new Date(dateStr).toLocaleDateString('zh-CN')
}
</script>

<style scoped>
.kb-page {
  flex: 1;
  padding: 24px;
  overflow-y: auto;
  background: #f0f2f5;
}

.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 24px;
}

.page-header h2 { font-size: 22px; color: #1a1a2e; }
.subtitle { color: #888; font-size: 13px; margin-top: 4px; }

.kb-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 16px;
}

.kb-card {
  background: white;
  border-radius: 12px;
  padding: 20px;
  box-shadow: 0 2px 8px rgba(0,0,0,0.06);
  transition: transform 0.2s, box-shadow 0.2s;
}

.kb-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 24px rgba(0,0,0,0.1);
}

.kb-card-header {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 12px;
}

.kb-icon { font-size: 28px; }

.kb-info {
  flex: 1;
  overflow: hidden;
}

.kb-info h3 { font-size: 15px; font-weight: 600; margin-bottom: 4px; }
.kb-info p { font-size: 12px; color: #999; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.kb-stats {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: #aaa;
  margin-bottom: 12px;
  padding: 8px 0;
  border-top: 1px solid #f5f5f5;
}

.kb-actions {
  display: flex;
  gap: 8px;
}

.empty-state {
  grid-column: 1 / -1;
  text-align: center;
  padding: 60px;
  background: white;
  border-radius: 12px;
}
.empty-icon { font-size: 56px; margin-bottom: 16px; }
.empty-state h3 { font-size: 18px; margin-bottom: 8px; }
.empty-state p { color: #999; margin-bottom: 20px; }

.upload-icon { font-size: 40px; color: #aaa; }
.upload-text { margin-top: 8px; font-size: 14px; color: #666; }
.upload-text em { color: #667eea; font-style: normal; }
.upload-tip { color: #aaa; font-size: 12px; margin-top: 4px; }
</style>
