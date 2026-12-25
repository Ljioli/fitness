<template>
  <div class="login-shell">
    <!-- 左侧品牌区 -->
    <div class="login-brand">
      <div class="login-brand-top">
        <span class="login-mark">
          <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
            <path d="M2 12h4l2.5-6 4 12 2.5-6H22" />
          </svg>
        </span>
        <span>康动康复</span>
      </div>
      <div class="login-brand-main">
        <h1>科学康复<br />就在身边</h1>
        <p>面向运动损伤康复场景的辅助服务平台，连接患者与康复师，让康复过程更清晰、更安心。</p>
        <ul class="login-features">
          <li><span>01</span>康复知识检索与智能问答</li>
          <li><span>02</span>患者与康复师在线协作</li>
          <li><span>03</span>康复记录与阶段性总结</li>
        </ul>
      </div>
      <div class="login-brand-foot">本科毕业设计 · 软件工程专业 · 2027届</div>
    </div>

    <!-- 右侧登录区 -->
    <div class="login-panel">
      <div class="login-box">
        <h2>账号登录</h2>
        <p class="login-sub">欢迎使用运动康复辅助系统</p>

        <el-form ref="formRef" :model="form" :rules="rules" label-width="0" class="login-form" size="large">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="请输入用户名" prefix-icon="User" />
          </el-form-item>
          <el-form-item prop="password">
            <el-input v-model="form.password" type="password" placeholder="请输入密码" prefix-icon="Lock" show-password @keyup.enter="handleLogin" />
          </el-form-item>
          <el-button type="primary" class="login-btn" :loading="loading" @click="handleLogin">登 录</el-button>
        </el-form>

        <div class="register-line">
          还没有账号？<a @click="$router.push('/register')">注册患者 / 康复师账号</a>
        </div>

        <div v-if="notices.length" class="login-notices">
          <div class="login-notices-title">系统公告</div>
          <div v-for="n in notices" :key="n.id" class="login-notice-item">
            <div class="login-notice-head">
              <strong>{{ n.title }}</strong>
              <span>{{ fmtDate(n.createdAt) }}</span>
            </div>
            <p>{{ n.content }}</p>
          </div>
        </div>

        <div class="demo-area">
          <div class="demo-title">体验账号一键登录</div>
          <div class="demo-buttons">
            <button class="demo-btn" :disabled="loading" @click="quickLogin('patient01')">患者端</button>
            <button class="demo-btn" :disabled="loading" @click="quickLogin('therapist01')">康复师端</button>
            <button class="demo-btn" :disabled="loading" @click="quickLogin('admin')">管理员端</button>
          </div>
          <p class="demo-note">体验账号初始密码均为 123456（登录由后端真实校验，康复师需审核通过）</p>
        </div>
        <div class="disclaimer">本系统为运动康复辅助工具，AI 生成内容仅供参考，不构成医疗诊断。</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../../store/user'
import { getPatientProfile } from '../../api/patient'
import { getPublishedNotices } from '../../api/auth'
import { fmtDate } from '../../utils/format'

const router = useRouter()
const store = useUserStore()
const formRef = ref()
const loading = ref(false)
const notices = ref([])
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function doLogin(username, password) {
  if (loading.value) return
  loading.value = true
  try {
    const data = await store.login(username, password)
    ElMessage.success(`欢迎，${data.realName}`)
    if (data.needChangePassword) {
      router.push('/change-password')
    } else if (data.role === 'patient') {
      // 首次登录且康复档案未完善时，引导先到康复档案页；不锁死其他功能
      let profile = null
      try {
        profile = await getPatientProfile()
      } catch (e) { /* 读取失败则按默认首页进入 */ }
      if (profile && profile.profileCompleted === false) {
        ElMessage.info('请先完善康复档案（核心必填：受伤部位、损伤类型、康复阶段）')
        router.push({ path: '/patient/profile', query: { tab: 'rehab', guide: '1' } })
      } else {
        router.push('/patient/home')
      }
    } else {
      router.push('/' + data.role + '/home')
    }
  } catch (e) {
    // 错误信息已由 axios 拦截器统一提示，这里避免未处理的 Promise rejection
  } finally {
    loading.value = false
  }
}

function handleLogin() {
  formRef.value.validate(valid => {
    if (valid) doLogin(form.username.trim(), form.password)
  })
}
function quickLogin(username) {
  doLogin(username, '123456')
}

async function loadNotices() {
  try {
    notices.value = (await getPublishedNotices()) || []
  } catch (e) {
    // 公告读取失败不影响登录
  }
}

onMounted(() => {
  document.body.className = ''
  loadNotices()
})
onUnmounted(() => { document.body.className = '' })
</script>

<style>
.login-shell { height: 100%; display: flex; background: #fff; }
.login-brand { width: 46%; background: var(--g-dark); color: #fff; display: flex; flex-direction: column; padding: 38px 52px; }
.login-brand-top { display: flex; align-items: center; gap: 10px; font-size: 18px; font-weight: 600; letter-spacing: 1px; }
.login-mark { width: 36px; height: 36px; background: #fff; color: var(--g-dark); display: flex; align-items: center; justify-content: center; }
.login-brand-main { margin: auto 0; }
.login-brand-main h1 { font-size: 44px; line-height: 1.35; font-weight: 600; letter-spacing: 2px; }
.login-brand-main p { margin-top: 22px; max-width: 380px; font-size: 14px; line-height: 1.9; color: #cfe7d8; }
.login-features { margin-top: 36px; }
.login-features li { display: flex; align-items: center; gap: 14px; padding: 11px 0; border-top: 1px solid rgba(255,255,255,.18); font-size: 14px; color: #e4f2ea; }
.login-features li span { font-size: 12px; color: #94c8a8; letter-spacing: 1px; }
.login-brand-foot { font-size: 12px; color: #a8d2b8; }
.login-panel { flex: 1; display: flex; align-items: center; justify-content: center; padding: 40px; }
.login-box { width: 100%; max-width: 380px; }
.login-box h2 { font-size: 26px; color: var(--text); font-weight: 600; }
.login-sub { font-size: 13px; color: var(--text-3); margin: 8px 0 30px; }
.login-form .el-form-item { margin-bottom: 22px; }
.login-btn { width: 100%; height: 44px; font-size: 15px; }
.register-line { margin-top: 16px; font-size: 12.5px; color: var(--text-2); }
.register-line a { color: var(--g); cursor: pointer; margin-left: 4px; }
.register-line a:hover { text-decoration: underline; }
.login-notices { margin-top: 16px; padding: 10px 12px; background: #f4faf6; border: 1px solid #d5ecdf; max-height: 150px; overflow-y: auto; }
.login-notices-title { font-size: 12px; font-weight: 600; color: var(--g-dark); margin-bottom: 6px; }
.login-notice-item { padding: 6px 0; border-top: 1px dashed #cfe6d7; }
.login-notice-item:first-of-type { border-top: 0; padding-top: 0; }
.login-notice-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; font-size: 12px; color: var(--text-2); }
.login-notice-head strong { color: var(--text); font-weight: 600; word-break: break-word; }
.login-notice-head span { flex-shrink: 0; font-size: 11px; color: var(--text-3); }
.login-notice-item p { margin-top: 3px; font-size: 12px; line-height: 1.65; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
.demo-area { margin-top: 26px; padding-top: 20px; border-top: 1px solid var(--line); }
.demo-title { font-size: 13px; color: var(--text-2); margin-bottom: 14px; }
.demo-buttons { display: flex; gap: 10px; }
.demo-btn { flex: 1; height: 36px; border: 1px solid var(--g); background: #fff; color: var(--g); cursor: pointer; font-size: 13px; }
.demo-btn:hover { background: var(--g-light); }
.demo-btn:disabled { opacity: .6; cursor: not-allowed; }
.demo-note { font-size: 11px; color: var(--text-3); margin-top: 10px; line-height: 1.6; }
.disclaimer { font-size: 11px; color: var(--text-3); line-height: 1.7; margin-top: 22px; }
@media (max-width: 900px) { .login-brand { display: none; } }
</style>
