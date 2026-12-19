<template>
  <div class="pc-page">
    <!-- 面包屑 -->
    <div class="pc-crumb">
      <span @click="$router.push('/patient/home')">首页</span>
      <em>/</em>
      <span>个人中心</span>
      <em>/</em>
      <span class="cur">{{ tab === 'security' ? '账号安全' : '基本信息维护' }}</span>
    </div>

    <!-- 页头 + 选项卡 -->
    <div class="pc-head">
      <div>
        <h1>个人中心</h1>
        <p>管理您的基本信息与账号安全设置</p>
      </div>
      <div class="pc-tabs">
        <button :class="{ on: tab === 'basic' }" @click="tab = 'basic'">基本信息维护</button>
        <button :class="{ on: tab === 'security' }" @click="tab = 'security'">账号安全（修改密码）</button>
      </div>
    </div>

    <div class="pc-layout" :class="{ 'is-single': tab === 'security' }">
      <!-- 左：维护个人信息 -->
      <aside v-if="tab === 'basic'" class="pc-card pc-form">
        <div class="pc-card-title">维护个人信息</div>
        <p class="pc-card-sub">请保持个人基础信息及康复状态最新，以便康复师在您授权后准确评估您的情况</p>

        <div class="pc-avatar-row">
          <span class="pc-avatar">{{ (form.realName || '患').slice(0, 1) }}</span>
          <span class="pc-avatar-info">
            <strong>{{ form.realName || '未填写姓名' }}</strong>
            <small>登录账号：{{ profile.username }}</small>
          </span>
        </div>

        <div class="pc-field">
          <label>姓名 <i>*</i></label>
          <el-input v-model="form.realName" maxlength="50" placeholder="请输入姓名" />
        </div>
        <div class="pc-field">
          <label>联系电话</label>
          <el-input v-model="form.phone" maxlength="20" placeholder="请输入联系电话" />
        </div>
        <div class="pc-grid">
          <div class="pc-field">
            <label>性别</label>
            <el-select v-model="form.gender" placeholder="请选择" clearable style="width:100%">
              <el-option v-for="g in genders" :key="g" :label="g" :value="g" />
            </el-select>
          </div>
          <div class="pc-field">
            <label>出生日期</label>
            <el-date-picker v-model="form.birthDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" :disabled-date="d => d.getTime() > Date.now()" style="width:100%" />
          </div>
          <div class="pc-field">
            <label>身高（cm）</label>
            <el-input-number v-model="form.height" :min="50" :max="250" :precision="1" :controls="false" placeholder="50-250" style="width:100%" />
          </div>
          <div class="pc-field">
            <label>体重（kg）</label>
            <el-input-number v-model="form.weight" :min="20" :max="300" :precision="1" :controls="false" placeholder="20-300" style="width:100%" />
          </div>
        </div>
        <div class="pc-field">
          <label>既往病史</label>
          <el-input v-model="form.medicalHistory" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="如有伤病或手术史请简要说明" />
        </div>

        <div class="pc-tip">
          提示：上述信息将在您发起求助申请时，按授权范围向受理的康复师展示（基本资料默认授权）。
        </div>

        <div class="pc-actions">
          <button class="pc-save" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存修改' }}</button>
          <button class="pc-reset" @click="reset">重置</button>
        </div>
      </aside>

      <!-- 右：修改密码 -->
      <section v-else class="pc-card pc-security">
        <div class="pc-card-title">修改登录密码</div>
        <p class="pc-card-sub">为保障账号安全，建议定期更换登录密码（6-50 位，且不能与原密码相同）</p>
        <div class="pc-field">
          <label>原密码</label>
          <el-input v-model="pwd.old" type="password" show-password placeholder="请输入原密码" />
        </div>
        <div class="pc-field">
          <label>新密码</label>
          <el-input v-model="pwd.next" type="password" show-password placeholder="请输入新密码（6-50位）" />
        </div>
        <div class="pc-field">
          <label>确认新密码</label>
          <el-input v-model="pwd.confirm" type="password" show-password placeholder="请再次输入新密码" @keyup.enter="changePwd" />
        </div>
        <div class="pc-actions">
          <button class="pc-save" :disabled="changing" @click="changePwd">{{ changing ? '提交中…' : '保存修改' }}</button>
          <button class="pc-reset" @click="resetPwd">重置</button>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getPatientProfile, updatePatientProfile } from '../../api/patient'
import { useUserStore } from '../../store/user'

const store = useUserStore()
const tab = ref('basic')
const saving = ref(false)
const changing = ref(false)
const genders = ['男', '女', '其他']
const profile = reactive({ username: '' })
const form = reactive({
  realName: '', phone: '', gender: '', birthDate: '', height: null, weight: null, medicalHistory: ''
})
const original = ref(null)
const pwd = reactive({ old: '', next: '', confirm: '' })

function fill(data) {
  profile.username = data.username || ''
  form.realName = data.realName || ''
  form.phone = data.phone || ''
  form.gender = data.gender || ''
  form.birthDate = data.birthDate || ''
  form.height = data.height === null || data.height === undefined ? null : Number(data.height)
  form.weight = data.weight === null || data.weight === undefined ? null : Number(data.weight)
  form.medicalHistory = data.medicalHistory || ''
  original.value = { ...form }
}

async function load() {
  try {
    const data = await getPatientProfile()
    fill(data || {})
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function save() {
  if (!form.realName.trim()) return ElMessage.warning('请填写姓名')
  if (form.birthDate && form.birthDate > new Date().toISOString().slice(0, 10)) return ElMessage.warning('出生日期不能晚于今天')
  saving.value = true
  try {
    const data = await updatePatientProfile({
      realName: form.realName.trim(),
      phone: form.phone?.trim() || null,
      gender: form.gender || null,
      birthDate: form.birthDate || null,
      height: form.height === '' ? null : form.height,
      weight: form.weight === '' ? null : form.weight,
      medicalHistory: form.medicalHistory?.trim() || null
    })
    fill(data || {})
    store.setRealName(data?.realName || form.realName.trim())
    ElMessage.success('个人信息已保存')
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

function reset() {
  if (original.value) Object.assign(form, original.value)
  ElMessage.info('已重置为已保存的信息')
}

async function changePwd() {
  if (!pwd.old || !pwd.next || !pwd.confirm) return ElMessage.warning('请完整填写密码信息')
  if (pwd.next.length < 6) return ElMessage.warning('新密码长度不能少于 6 位')
  if (pwd.next.length > 50) return ElMessage.warning('新密码长度不能超过 50 位')
  if (pwd.next === pwd.old) return ElMessage.warning('新密码不能与原密码相同')
  if (pwd.next !== pwd.confirm) return ElMessage.warning('两次输入的新密码不一致')
  changing.value = true
  try {
    await store.changePassword(pwd.old, pwd.next)
    ElMessage.success('密码修改成功')
    resetPwd()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    changing.value = false
  }
}

function resetPwd() {
  pwd.old = ''
  pwd.next = ''
  pwd.confirm = ''
}

onMounted(load)
</script>

<style scoped>
.pc-crumb { display: flex; align-items: center; gap: 8px; font-size: 12.5px; color: var(--text-3); margin-bottom: 14px; }
.pc-crumb span { cursor: pointer; }
.pc-crumb span:first-child { color: var(--g); }
.pc-crumb span:hover { color: var(--g); }
.pc-crumb em { font-style: normal; color: #c3cec8; }
.pc-crumb .cur { color: var(--text-2); cursor: default; }

.pc-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 24px; margin-bottom: 18px; }
.pc-head h1 { font-size: 23px; font-weight: 600; color: var(--text); }
.pc-head p { font-size: 12.5px; color: var(--text-2); margin-top: 7px; }

.pc-tabs { display: flex; align-items: center; gap: 6px; border-bottom: 1px solid var(--line); }
.pc-tabs button { position: relative; padding: 9px 14px; border: 0; background: none; font-size: 12.5px; color: var(--text-2); cursor: pointer; }
.pc-tabs button:hover { color: var(--g); }
.pc-tabs button.on { color: var(--g-dark); font-weight: 600; }
.pc-tabs button.on::after { content: ''; position: absolute; left: 10px; right: 10px; bottom: -1px; height: 2px; background: var(--g); }

.pc-layout { display: grid; grid-template-columns: minmax(0, 560px); gap: 16px; align-items: start; }
.pc-card { background: #fff; border: 1px solid #e8ece9; border-radius: 8px; padding: 20px; }
.pc-card-title { display: flex; align-items: center; gap: 7px; font-size: 15px; font-weight: 600; color: var(--text); }
.pc-card-sub { font-size: 11.5px; color: var(--text-3); line-height: 1.7; margin-top: 7px; }

.pc-avatar-row { display: flex; align-items: center; gap: 13px; margin: 16px 0 18px; }
.pc-avatar { width: 54px; height: 54px; flex-shrink: 0; border-radius: 50%; background: var(--g-light); color: var(--g-dark); display: flex; align-items: center; justify-content: center; font-size: 20px; font-weight: 600; }
.pc-avatar-info { display: flex; flex-direction: column; gap: 5px; }
.pc-avatar-info strong { font-size: 15px; color: var(--text); }
.pc-avatar-info small { font-size: 11.5px; color: var(--text-3); }

.pc-field { margin-bottom: 14px; }
.pc-field label { display: block; font-size: 12px; color: var(--text-2); margin-bottom: 7px; }
.pc-field label i { color: #c0392b; font-style: normal; }
.pc-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0 14px; }

.pc-tip { display: flex; gap: 7px; margin-top: 4px; padding: 11px 13px; background: #eef8f2; border: 1px solid #d9eee2; border-radius: 6px; font-size: 11.5px; line-height: 1.7; color: var(--text-2); }

.pc-actions { display: flex; gap: 10px; margin-top: 18px; }
.pc-save { flex: 1; height: 38px; border: 0; border-radius: 5px; background: linear-gradient(90deg, #4cc38a, #1c8f5b); color: #fff; font-size: 13px; cursor: pointer; }
.pc-save:hover { opacity: .93; }
.pc-save:disabled { opacity: .6; cursor: not-allowed; }
.pc-reset { width: 82px; height: 38px; border: 1px solid var(--line); border-radius: 5px; background: #fff; color: var(--text-2); font-size: 13px; cursor: pointer; }
.pc-reset:hover { border-color: var(--g); color: var(--g); }

@media (max-width: 1000px) {
  .pc-head { flex-direction: column; align-items: flex-start; }
  .pc-grid { grid-template-columns: 1fr; }
}
</style>
