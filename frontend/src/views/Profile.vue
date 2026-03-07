<template>
  <div class="profile-page">
    <div class="page-header">
      <h2>👤 个人资料</h2>
    </div>

    <div class="profile-layout">
      <!-- 左：头像卡片 -->
      <div class="avatar-card">
        <div class="big-avatar">{{ currentAvatar }}</div>
        <h3>{{ profile.username }}</h3>
        <p class="role-badge">{{ profile.role === 'ADMIN' ? '👑 管理员' : '👤 普通用户' }}</p>
        <p class="join-date">注册于 {{ formatDate(profile.createdAt) }}</p>

        <div class="avatar-picker">
          <p class="picker-label">选择头像</p>
          <div class="avatars">
            <div v-for="a in avatarOptions" :key="a"
                 class="avatar-opt" :class="{ selected: tempAvatar === a }"
                 @click="tempAvatar = a">{{ a }}</div>
          </div>
          <el-button size="small" type="primary" @click="saveAvatar" :loading="savingAvatar">
            保存头像
          </el-button>
        </div>
      </div>

      <!-- 右：表单区 -->
      <div class="form-area">

        <!-- 基本信息 -->
        <div class="form-card">
          <h3 class="card-title">📋 基本信息</h3>
          <el-form :model="profileForm" label-width="80px">
            <el-form-item label="用户名">
              <el-input :value="profile.username" disabled />
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model="profileForm.email" placeholder="请输入邮箱" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="saveProfile" :loading="savingProfile">
                保存修改
              </el-button>
            </el-form-item>
          </el-form>
        </div>

        <!-- 修改密码 -->
        <div class="form-card">
          <h3 class="card-title">🔒 修改密码</h3>
          <el-form :model="pwdForm" :rules="pwdRules" ref="pwdFormRef" label-width="80px">
            <el-form-item label="原密码" prop="oldPassword">
              <el-input v-model="pwdForm.oldPassword" type="password" show-password
                        placeholder="请输入原密码" />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input v-model="pwdForm.newPassword" type="password" show-password
                        placeholder="至少6位" />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input v-model="pwdForm.confirmPassword" type="password" show-password
                        placeholder="再次输入新密码" @keyup.enter="savePassword" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="savePassword" :loading="savingPwd">
                修改密码
              </el-button>
            </el-form-item>
          </el-form>
        </div>

      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { userApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()
const profile = ref({})
const profileForm = reactive({ email: '' })
const pwdFormRef = ref()
const savingProfile = ref(false)
const savingPwd = ref(false)
const savingAvatar = ref(false)
const tempAvatar = ref('')

const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const avatarOptions = ['😀','🤖','🐱','🐶','🦊','🐼','🦁','🐸','🌟','🔥','💎','🎨','🚀','🌈','🎯']

const currentAvatar = computed(() => {
  return tempAvatar.value || profile.value.avatar ||
         profile.value.username?.charAt(0).toUpperCase() || '?'
})

const validateConfirmPwd = (rule, value, callback) => {
  if (value !== pwdForm.newPassword) callback(new Error('两次密码不一致'))
  else callback()
}

const pwdRules = {
  oldPassword:     [{ required: true, message: '请输入原密码' }],
  newPassword:     [{ required: true, message: '请输入新密码' }, { min: 6, message: '至少6位' }],
  confirmPassword: [{ required: true, message: '请确认密码' }, { validator: validateConfirmPwd }]
}

onMounted(async () => {
  const res = await userApi.getProfile()
  profile.value = res.data
  profileForm.email = res.data.email || ''
  tempAvatar.value = res.data.avatar || ''
})

async function saveProfile() {
  savingProfile.value = true
  try {
    await userApi.updateProfile({ email: profileForm.email })
    ElMessage.success('保存成功')
  } finally {
    savingProfile.value = false
  }
}

async function savePassword() {
  await pwdFormRef.value.validate(async (valid) => {
    if (!valid) return
    savingPwd.value = true
    try {
      const res = await userApi.changePassword({
        oldPassword: pwdForm.oldPassword,
        newPassword: pwdForm.newPassword
      })
      if (res.code === 200) {
        ElMessage.success('密码修改成功，请重新登录')
        pwdForm.oldPassword = ''
        pwdForm.newPassword = ''
        pwdForm.confirmPassword = ''
      } else {
        ElMessage.error(res.message)
      }
    } finally {
      savingPwd.value = false
    }
  })
}

async function saveAvatar() {
  savingAvatar.value = true
  try {
    await userApi.updateAvatar(tempAvatar.value)
    // 更新本地store
    if (authStore.user) authStore.user.avatar = tempAvatar.value
    ElMessage.success('头像更新成功')
  } finally {
    savingAvatar.value = false
  }
}

function formatDate(dateStr) {
  if (!dateStr) return '未知'
  return new Date(dateStr).toLocaleDateString('zh-CN')
}
</script>

<style scoped>
.profile-page { flex: 1; padding: 24px; overflow-y: auto; background: #f0f2f5; }
.page-header { margin-bottom: 24px; }
.page-header h2 { font-size: 22px; color: #1a1a2e; font-weight: 700; }

.profile-layout { display: grid; grid-template-columns: 260px 1fr; gap: 20px; }

/* 头像卡片 */
.avatar-card {
  background: white; border-radius: 14px; padding: 24px;
  text-align: center; box-shadow: 0 2px 8px rgba(0,0,0,0.06);
  height: fit-content;
}
.big-avatar {
  width: 80px; height: 80px; border-radius: 50%;
  background: linear-gradient(135deg,#667eea,#764ba2);
  display: flex; align-items: center; justify-content: center;
  font-size: 32px; margin: 0 auto 12px;
}
.avatar-card h3 { font-size: 18px; font-weight: 700; margin-bottom: 6px; }
.role-badge { color: #667eea; font-size: 13px; margin-bottom: 4px; }
.join-date { color: #bbb; font-size: 12px; margin-bottom: 20px; }

.picker-label { font-size: 13px; color: #888; margin-bottom: 10px; }
.avatars { display: flex; flex-wrap: wrap; gap: 8px; justify-content: center; margin-bottom: 12px; }
.avatar-opt {
  width: 36px; height: 36px; border-radius: 8px; border: 2px solid #f0f0f0;
  display: flex; align-items: center; justify-content: center;
  font-size: 18px; cursor: pointer; transition: all 0.2s;
}
.avatar-opt:hover { border-color: #667eea; }
.avatar-opt.selected { border-color: #667eea; background: #f0f0ff; }

/* 右侧表单 */
.form-area { display: flex; flex-direction: column; gap: 16px; }
.form-card {
  background: white; border-radius: 14px; padding: 24px;
  box-shadow: 0 2px 8px rgba(0,0,0,0.06);
}
.card-title { font-size: 15px; font-weight: 600; margin-bottom: 20px; color: #333; }
</style>
