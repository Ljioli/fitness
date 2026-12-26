<template>
  <div class="tp-page">
    <div class="page-header">
      <div>
        <div class="page-title">个人资料</div>
        <p class="page-sub">维护个人执业信息与登录密码；专业方向来自系统字典</p>
      </div>
    </div>

    <div class="tp-layout">
      <section class="panel">
        <div class="panel-head">执业信息</div>
        <div v-loading="loading" class="panel-body">
          <div class="tp-account">
            <img v-if="profile.avatarUrl" :src="profile.avatarUrl" class="avatar avatar-img" alt="头像或照片" />
            <span v-else class="avatar">{{ (form.realName || '康').slice(0, 1) }}</span>
            <div>
              <strong>{{ form.realName || '康复师' }}</strong>
              <p>登录账号：{{ profile.username }} · <el-tag size="small" type="success">{{ auditText }}</el-tag></p>
              <p class="source">来源：{{ profile.source === 'admin_created' ? '管理员创建' : '自主注册（审核通过）' }}</p>
            </div>
          </div>

          <div class="field"><label>姓名 <i>*</i></label><el-input v-model="form.realName" maxlength="50" placeholder="请输入姓名" /></div>
          <div class="field"><label>联系电话</label><el-input v-model="form.phone" maxlength="20" placeholder="请输入联系电话" /></div>
          <div class="field">
            <label>专业方向 <i>*</i></label>
            <el-select v-model="form.specialty" placeholder="请选择专业方向" style="width:100%">
              <el-option v-for="s in specialties" :key="s" :label="s" :value="s" />
            </el-select>
          </div>
          <div class="field"><label>职称</label><el-input v-model="form.title" maxlength="50" placeholder="如：主管康复治疗师" /></div>
          <div class="field"><label>个人简介</label><el-input v-model="form.introduction" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="擅长方向、康复经验等，将展示在患者端的康复师名录中" /></div>

          <div class="actions">
            <el-button type="primary" :loading="saving" @click="save">保存修改</el-button>
            <el-button @click="reset">重置</el-button>
          </div>
        </div>
      </section>

      <section class="panel">
        <div class="panel-head">修改登录密码</div>
        <div class="panel-body">
          <p class="tip">建议定期更换登录密码（6-50 位，且不能与原密码相同）</p>
          <div class="field"><label>原密码</label><el-input v-model="pwd.old" type="password" show-password placeholder="请输入原密码" /></div>
          <div class="field"><label>新密码</label><el-input v-model="pwd.next" type="password" show-password placeholder="请输入新密码" /></div>
          <div class="field"><label>确认新密码</label><el-input v-model="pwd.confirm" type="password" show-password placeholder="请再次输入新密码" @keyup.enter="changePwd" /></div>
          <div class="actions">
            <el-button type="primary" :loading="changing" @click="changePwd">保存修改</el-button>
            <el-button @click="resetPwd">重置</el-button>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getTherapistProfile, updateTherapistProfile, getTherapistSpecialties } from '../../api/therapist'
import { useUserStore } from '../../store/user'

const store = useUserStore()
const loading = ref(true)
const saving = ref(false)
const changing = ref(false)
const specialties = ref([])
const profile = reactive({ username: '', source: '', auditStatus: '', avatarUrl: '' })
const form = reactive({ realName: '', phone: '', specialty: '', title: '', introduction: '' })
const original = ref(null)
const pwd = reactive({ old: '', next: '', confirm: '' })

const auditText = computed(() => profile.auditStatus === 'approved' ? '审核通过' : (profile.auditStatus || '—'))

function fill(data) {
  profile.username = data.username || ''
  profile.source = data.source || ''
  profile.auditStatus = data.auditStatus || ''
  profile.avatarUrl = data.avatarUrl || ''
  form.realName = data.realName || ''
  form.phone = data.phone || ''
  form.specialty = data.specialty || ''
  form.title = data.title || ''
  form.introduction = data.introduction || ''
  original.value = { ...form }
}

async function load() {
  loading.value = true
  try {
    const [p, s] = await Promise.all([getTherapistProfile(), getTherapistSpecialties()])
    specialties.value = s || []
    fill(p || {})
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!form.realName.trim()) return ElMessage.warning('请填写姓名')
  if (!form.specialty) return ElMessage.warning('请选择专业方向')
  saving.value = true
  try {
    const data = await updateTherapistProfile({
      realName: form.realName.trim(),
      phone: form.phone?.trim() || null,
      specialty: form.specialty,
      title: form.title?.trim() || null,
      introduction: form.introduction?.trim() || null
    })
    fill(data || {})
    store.setRealName(data?.realName || form.realName.trim())
    ElMessage.success('个人资料已保存')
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
function resetPwd() { pwd.old = ''; pwd.next = ''; pwd.confirm = '' }

onMounted(load)
</script>

<style scoped>
.page-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; }
.page-sub { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.tp-layout { display: grid; grid-template-columns: minmax(0, 1fr) 360px; gap: 16px; align-items: start; }
.panel { background: #fff; border: 1px solid var(--line); }
.panel-head { padding: 14px 16px; border-bottom: 1px solid var(--line); font-size: 14px; font-weight: 600; }
.panel-body { padding: 16px; }
.tp-account { display: flex; align-items: center; gap: 12px; margin-bottom: 16px; padding-bottom: 14px; border-bottom: 1px solid var(--line); }
.avatar { width: 52px; height: 52px; border-radius: 50%; background: var(--g-light); color: var(--g-dark); display: flex; align-items: center; justify-content: center; font-size: 20px; font-weight: 600; flex-shrink: 0; }
.avatar-img { object-fit: cover; border: 1px solid var(--line); }
.tp-account strong { font-size: 15px; }
.tp-account p { font-size: 12px; color: var(--text-2); margin-top: 4px; }
.tp-account .source { color: var(--text-3); font-size: 11.5px; }
.field { margin-bottom: 14px; }
.field label { display: block; font-size: 12px; color: var(--text-2); margin-bottom: 6px; }
.field label i { color: #c0392b; font-style: normal; }
.tip { font-size: 12px; color: var(--text-3); line-height: 1.7; margin-bottom: 14px; }
.actions { display: flex; gap: 10px; margin-top: 16px; }
@media (max-width: 1000px) { .tp-layout { grid-template-columns: 1fr; } }
</style>
