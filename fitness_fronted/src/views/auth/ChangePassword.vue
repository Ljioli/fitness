<template>
  <div class="cp-page">
    <div class="cp-card">
      <div class="cp-brand">
        <span class="cp-mark">
          <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
            <path d="M2 12h4l2.5-6 4 12 2.5-6H22" />
          </svg>
        </span>
        <div>
          <strong>康动康复</strong>
          <small>运动康复辅助系统</small>
        </div>
      </div>

      <h2>{{ forced ? '首次登录请修改密码' : '修改登录密码' }}</h2>
      <p class="cp-sub">当前账号：{{ store.realName }}（{{ store.username }}）· {{ roleText }}</p>

      <el-alert v-if="forced" type="warning" :closable="false" show-icon style="margin-bottom:18px"
        title="为保障账号安全，首次登录（或密码被管理员重置后）必须先设置新密码，完成后才能进入系统。" />

      <el-form :model="form" label-position="top" size="large" @submit.prevent>
        <el-form-item label="原密码">
          <el-input v-model="form.oldPassword" type="password" show-password placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="form.newPassword" type="password" show-password placeholder="请输入新密码（6-50位）" />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="form.confirmPassword" type="password" show-password placeholder="请再次输入新密码" @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" class="cp-btn" :loading="loading" @click="submit">确认修改</el-button>
      </el-form>

      <div class="cp-foot">
        <a v-if="!forced" @click="$router.back()">返回上一页</a>
        <a @click="logout">退出登录</a>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../../store/user'

const router = useRouter()
const store = useUserStore()
const loading = ref(false)
const form = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const forced = computed(() => store.needChangePassword)

const roleMap = { patient: '患者', therapist: '康复师', admin: '管理员' }
const roleText = computed(() => roleMap[store.role] || store.role)

function logout() {
  store.logout()
  router.replace('/login')
}

async function submit() {
  if (!form.oldPassword) return ElMessage.warning('请输入原密码')
  if (!form.newPassword || form.newPassword.length < 6) return ElMessage.warning('新密码长度不能少于 6 位')
  if (form.newPassword.length > 50) return ElMessage.warning('新密码长度不能超过 50 位')
  if (form.newPassword === form.oldPassword) return ElMessage.warning('新密码不能与原密码相同')
  if (form.newPassword !== form.confirmPassword) return ElMessage.warning('两次输入的新密码不一致')
  loading.value = true
  try {
    await store.changePassword(form.oldPassword, form.newPassword)
    ElMessage.success('密码修改成功')
    router.replace('/' + store.role + '/home')
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

onMounted(() => { document.body.className = '' })
</script>

<style scoped>
.cp-page { min-height: 100%; display: flex; align-items: center; justify-content: center; padding: 30px; background: #f3f7f4; }
.cp-card { width: 100%; max-width: 440px; background: #fff; border: 1px solid var(--line); border-radius: 10px; padding: 30px 34px; box-shadow: 0 10px 30px rgba(24, 60, 40, .08); }
.cp-brand { display: flex; align-items: center; gap: 10px; margin-bottom: 22px; }
.cp-mark { width: 36px; height: 36px; background: var(--g); color: #fff; display: flex; align-items: center; justify-content: center; border-radius: 6px; }
.cp-brand strong { display: block; font-size: 16px; color: var(--g-dark); }
.cp-brand small { font-size: 11px; color: var(--text-3); }
.cp-card h2 { font-size: 21px; color: var(--text); font-weight: 600; margin-bottom: 6px; }
.cp-sub { font-size: 12.5px; color: var(--text-3); margin-bottom: 20px; }
.cp-btn { width: 100%; height: 42px; margin-top: 4px; }
.cp-foot { display: flex; justify-content: space-between; margin-top: 18px; font-size: 12.5px; }
.cp-foot a { color: var(--g); cursor: pointer; }
.cp-foot a:hover { text-decoration: underline; }
</style>
