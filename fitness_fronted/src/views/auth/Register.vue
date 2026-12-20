<template>
  <div class="reg-page">
    <div class="reg-card">
      <div class="reg-head">
        <div class="reg-brand">
          <span class="reg-mark">
            <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
              <path d="M2 12h4l2.5-6 4 12 2.5-6H22" />
            </svg>
          </span>
          <div>
            <strong>康动康复</strong>
            <small>账号注册</small>
          </div>
        </div>
        <a class="reg-back" @click="$router.push('/login')">已有账号？返回登录</a>
      </div>

      <div class="reg-tabs">
        <button :class="{ active: role === 'patient' }" @click="switchRole('patient')">患者注册</button>
        <button :class="{ active: role === 'therapist' }" @click="switchRole('therapist')">康复师注册</button>
      </div>
      <p class="reg-tip">
        {{ role === 'patient'
          ? '注册成功后即可登录，记录康复情况并向康复师发起求助申请。'
          : '提交注册申请后需等待管理员审核，审核通过后方可登录康复师工作台。' }}
      </p>

      <el-form :model="form" label-position="top" @submit.prevent>
        <div class="reg-grid">
          <el-form-item label="登录用户名">
            <el-input v-model="form.username" placeholder="3-30位字母、数字或下划线" />
          </el-form-item>
          <el-form-item label="真实姓名">
            <el-input v-model="form.realName" placeholder="请输入真实姓名" />
          </el-form-item>
          <el-form-item label="登录密码">
            <el-input v-model="form.password" type="password" show-password placeholder="6-50位" />
          </el-form-item>
          <el-form-item label="确认密码">
            <el-input v-model="form.confirm" type="password" show-password placeholder="再次输入密码" />
          </el-form-item>
          <el-form-item label="手机号（选填）">
            <el-input v-model="form.phone" placeholder="请输入手机号" />
          </el-form-item>
          <template v-if="role === 'patient'">
            <el-form-item label="性别（选填）">
              <el-select v-model="form.gender" placeholder="请选择" clearable style="width:100%">
                <el-option v-for="g in options.genders" :key="g" :label="g" :value="g" />
              </el-select>
            </el-form-item>
          </template>
          <template v-else>
            <el-form-item label="专业方向">
              <el-select v-model="form.specialty" placeholder="请选择专业方向" style="width:100%">
                <el-option v-for="s in options.specialties" :key="s" :label="s" :value="s" />
              </el-select>
            </el-form-item>
            <el-form-item label="职称（选填）">
              <el-input v-model="form.title" placeholder="如：康复治疗师" />
            </el-form-item>
          </template>
        </div>
        <el-form-item v-if="role === 'patient'" label="既往病史（选填）">
          <el-input v-model="form.medicalHistory" type="textarea" :rows="2" placeholder="如有伤病或手术史请简要说明" />
        </el-form-item>
        <el-form-item v-else label="个人简介（选填）">
          <el-input v-model="form.introduction" type="textarea" :rows="3" placeholder="擅长方向、康复经验等" />
        </el-form-item>
        <el-button type="primary" class="reg-btn" :loading="loading" @click="submit">
          {{ role === 'patient' ? '注册患者账号' : '提交康复师注册申请' }}
        </el-button>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getRegisterOptions, registerPatient, registerTherapist } from '../../api/auth'

const router = useRouter()
const role = ref('patient')
const loading = ref(false)
const options = reactive({ specialties: [], genders: ['男', '女', '其他'] })
const form = reactive({
  username: '', password: '', confirm: '', realName: '', phone: '',
  gender: '', medicalHistory: '', specialty: '', title: '', introduction: ''
})

function switchRole(r) {
  role.value = r
}

function validate() {
  const username = form.username.trim()
  if (!username) return '请输入登录用户名'
  if (!/^[A-Za-z0-9_]{3,30}$/.test(username)) return '用户名需为3-30位字母、数字或下划线'
  if (!form.realName.trim()) return '请输入真实姓名'
  if (!form.password || form.password.length < 6) return '密码长度不能少于 6 位'
  if (form.password.length > 50) return '密码长度不能超过 50 位'
  if (form.password !== form.confirm) return '两次输入的密码不一致'
  if (role.value === 'therapist' && !form.specialty) return '请选择专业方向'
  return ''
}

async function submit() {
  const err = validate()
  if (err) return ElMessage.warning(err)
  loading.value = true
  try {
    if (role.value === 'patient') {
      await registerPatient({
        username: form.username.trim(),
        password: form.password,
        realName: form.realName.trim(),
        phone: form.phone.trim() || null,
        gender: form.gender || null,
        medicalHistory: form.medicalHistory.trim() || null
      })
      ElMessage.success('注册成功，请登录并完善康复档案')
    } else {
      await registerTherapist({
        username: form.username.trim(),
        password: form.password,
        realName: form.realName.trim(),
        phone: form.phone.trim() || null,
        specialty: form.specialty,
        title: form.title.trim() || null,
        introduction: form.introduction.trim() || null
      })
      ElMessage.success('注册申请已提交，请等待管理员审核')
    }
    router.push('/login')
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  document.body.className = ''
  try {
    const data = await getRegisterOptions()
    if (data?.specialties) options.specialties = data.specialties
    if (data?.genders) options.genders = data.genders
  } catch (e) { /* 忽略选项加载失败，使用默认值 */ }
})
</script>

<style scoped>
.reg-page { min-height: 100%; display: flex; align-items: center; justify-content: center; padding: 30px 16px; background: #f3f7f4; }
.reg-card { width: 100%; max-width: 640px; background: #fff; border: 1px solid var(--line); border-radius: 10px; padding: 26px 32px 30px; box-shadow: 0 10px 30px rgba(24, 60, 40, .08); }
.reg-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.reg-brand { display: flex; align-items: center; gap: 10px; }
.reg-mark { width: 34px; height: 34px; background: var(--g); color: #fff; display: flex; align-items: center; justify-content: center; border-radius: 6px; }
.reg-brand strong { display: block; font-size: 15px; color: var(--g-dark); }
.reg-brand small { font-size: 11px; color: var(--text-3); }
.reg-back { font-size: 12.5px; color: var(--g); cursor: pointer; }
.reg-tabs { display: flex; gap: 8px; margin-top: 22px; border-bottom: 1px solid var(--line); }
.reg-tabs button { border: 0; background: none; padding: 10px 16px; font-size: 14px; color: var(--text-2); cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; }
.reg-tabs button.active { color: var(--g); font-weight: 600; border-bottom-color: var(--g); }
.reg-tip { font-size: 12px; color: var(--text-3); margin: 12px 0 16px; line-height: 1.6; }
.reg-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0 16px; }
.reg-btn { width: 100%; height: 42px; margin-top: 6px; }
@media (max-width: 640px) { .reg-grid { grid-template-columns: 1fr; } }
</style>
