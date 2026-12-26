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
          : '请完整填写执业信息并上传头像与1至5份证件材料，提交后需等待管理员审核，审核通过后方可登录康复师工作台。' }}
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
          <el-form-item :label="role === 'therapist' ? '手机号' : '手机号（选填）'">
            <el-input v-model="form.phone" maxlength="20" placeholder="请输入手机号" />
          </el-form-item>
          <template v-if="role === 'patient'">
            <el-form-item label="性别（选填）">
              <el-select v-model="form.gender" placeholder="请选择" clearable style="width:100%">
                <el-option v-for="g in options.genders" :key="g" :label="g" :value="g" />
              </el-select>
            </el-form-item>
          </template>
          <template v-else>
            <el-form-item label="擅长方向（专业方向）">
              <el-select v-model="form.specialty" placeholder="请选择专业方向" style="width:100%">
                <el-option v-for="s in options.specialties" :key="s" :label="s" :value="s" />
              </el-select>
            </el-form-item>
            <el-form-item label="职称">
              <el-input v-model="form.title" maxlength="50" placeholder="如：康复治疗师" />
            </el-form-item>
            <el-form-item label="所在机构">
              <el-input v-model="form.institution" maxlength="100" placeholder="如：市康复医院" />
            </el-form-item>
            <el-form-item label="从业年限">
              <el-input-number v-model="form.yearsOfExperience" :min="0" :max="80" :step="1" step-strictly controls-position="right" placeholder="0-80" style="width:100%" />
            </el-form-item>
          </template>
        </div>

        <template v-if="role === 'therapist'">
          <div class="reg-section">
            <div class="section-title">头像或照片 <i>*</i></div>
            <div class="avatar-upload">
              <div class="avatar-box">
                <img v-if="avatarPreview" :src="avatarPreview" alt="头像预览" @click="previewImage(avatarPreview)" />
                <span v-else>未选择</span>
              </div>
              <div class="avatar-actions">
                <el-button @click="triggerAvatar">{{ avatarFile ? '更换头像/照片' : '选择头像/照片' }}</el-button>
                <p class="hint">支持 JPG、PNG，单文件不超过 5MB，将展示在康复师名录与管理员详情中。</p>
              </div>
              <input ref="avatarInput" type="file" class="hidden-file" accept=".jpg,.jpeg,.png,image/jpeg,image/png" @change="onAvatarChange" />
            </div>
          </div>

          <el-form-item label="个人简介">
            <el-input v-model="form.introduction" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="擅长方向、康复经验等" />
          </el-form-item>

          <div class="reg-section">
            <div class="section-head">
              <div class="section-title">证件材料 <i>*</i> <small>（1-5份，支持 JPG、PNG、PDF，单文件不超过 5MB）</small></div>
              <el-button type="primary" plain size="small" :disabled="credentials.length >= 5" @click="addCredential">+ 添加证件</el-button>
            </div>
            <div v-if="credentials.length === 0" class="cred-empty">请至少添加并上传1份证件材料</div>
            <div v-for="(c, idx) in credentials" :key="c.key" class="cred-item">
              <div class="cred-head">
                <strong>证件 {{ idx + 1 }}</strong>
                <el-button type="danger" link size="small" @click="removeCredential(idx)">删除</el-button>
              </div>
              <div class="cred-grid">
                <el-form-item label="证件类型">
                  <el-select v-model="c.credentialType" filterable allow-create default-first-option placeholder="请选择或输入证件类型" style="width:100%">
                    <el-option v-for="t in CREDENTIAL_TYPES" :key="t" :label="t" :value="t" />
                  </el-select>
                </el-form-item>
                <el-form-item label="证件编号">
                  <el-input v-model="c.credentialNo" maxlength="100" placeholder="请输入证件编号" />
                </el-form-item>
                <el-form-item label="发证机构">
                  <el-input v-model="c.issuer" maxlength="100" placeholder="请输入发证机构" />
                </el-form-item>
                <el-form-item label="有效期（选填）">
                  <el-date-picker v-model="c.validUntil" type="date" value-format="YYYY-MM-DD" placeholder="长期有效可不填" style="width:100%" />
                </el-form-item>
              </div>
              <div class="cred-file-row">
                <input :id="'cred-file-' + c.key" type="file" class="hidden-file" accept=".jpg,.jpeg,.png,.pdf,image/jpeg,image/png,application/pdf" @change="e => onCredentialFileChange(c, e)" />
                <template v-if="!c.file">
                  <el-button size="small" @click="triggerCredInput(c.key)">选择文件</el-button>
                  <span class="hint">未选择文件（仅支持 JPG、PNG、PDF，≤5MB）</span>
                </template>
                <template v-else>
                  <div class="cred-preview">
                    <img v-if="!c.isPdf" :src="c.previewUrl" class="cred-thumb" alt="证件预览" @click="previewImage(c.previewUrl)" />
                    <div v-else class="pdf-chip">PDF</div>
                    <div class="cred-file-meta">
                      <span class="file-name" :title="c.file.name">{{ c.file.name }}</span>
                      <small>{{ formatSize(c.file.size) }}</small>
                    </div>
                  </div>
                  <div class="cred-file-actions">
                    <el-button v-if="c.isPdf" size="small" type="primary" plain @click="openPdf(c.previewUrl)">打开PDF预览</el-button>
                    <el-button v-else size="small" type="primary" plain @click="previewImage(c.previewUrl)">放大预览</el-button>
                    <el-button size="small" @click="triggerCredInput(c.key)">替换</el-button>
                    <el-button size="small" type="danger" plain @click="clearCredentialFile(c)">移除文件</el-button>
                  </div>
                </template>
              </div>
            </div>
          </div>
        </template>

        <template v-else>
          <el-form-item label="既往病史（选填）">
            <el-input v-model="form.medicalHistory" type="textarea" :rows="2" placeholder="如有伤病或手术史请简要说明" />
          </el-form-item>
        </template>

        <el-button type="primary" class="reg-btn" :loading="loading" @click="submit">
          {{ role === 'patient' ? '注册患者账号' : '提交康复师注册申请' }}
        </el-button>
      </el-form>
    </div>

    <el-dialog v-model="previewVisible" title="图片预览" width="720px" append-to-body>
      <img v-if="previewUrl" :src="previewUrl" class="preview-large" alt="图片预览" />
    </el-dialog>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getRegisterOptions, registerPatient, registerTherapist } from '../../api/auth'

const router = useRouter()
const role = ref('patient')
const loading = ref(false)
const options = reactive({ specialties: [], genders: ['男', '女', '其他'] })
const form = reactive({
  username: '', password: '', confirm: '', realName: '', phone: '',
  gender: '', medicalHistory: '', specialty: '', title: '', institution: '',
  yearsOfExperience: null, introduction: ''
})

const MAX_FILE_SIZE = 5 * 1024 * 1024
const CREDENTIAL_TYPES = ['医师资格证书', '医师执业证书', '康复治疗师资格证书', '职称证书', '毕业证书', '其他']
const CREDENTIAL_EXTS = ['jpg', 'jpeg', 'png', 'pdf']
const IMAGE_EXTS = ['jpg', 'jpeg', 'png']

const avatarInput = ref(null)
const avatarFile = ref(null)
const avatarPreview = ref('')
const credentials = ref([])
let credSeq = 0

const previewVisible = ref(false)
const previewUrl = ref('')

function extOf(name) {
  const i = String(name || '').lastIndexOf('.')
  return i >= 0 ? String(name).slice(i + 1).toLowerCase() : ''
}

function formatSize(size) {
  if (size >= 1024 * 1024) return (size / 1024 / 1024).toFixed(2) + ' MB'
  return Math.max(1, Math.round(size / 1024)) + ' KB'
}

function validateFile(file, kind) {
  const allowed = kind === 'avatar' ? IMAGE_EXTS : CREDENTIAL_EXTS
  if (!allowed.includes(extOf(file.name))) {
    return kind === 'avatar' ? '头像仅支持 JPG、PNG 格式' : '证件仅支持 JPG、PNG、PDF 格式'
  }
  if (file.size > MAX_FILE_SIZE) return '单个文件大小不能超过 5MB'
  if (file.size === 0) return '文件内容为空，请重新选择'
  return ''
}

function switchRole(r) {
  role.value = r
}

function triggerAvatar() {
  avatarInput.value?.click()
}

function onAvatarChange(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  const err = validateFile(file, 'avatar')
  if (err) return ElMessage.warning(err)
  if (avatarPreview.value) URL.revokeObjectURL(avatarPreview.value)
  avatarFile.value = file
  avatarPreview.value = URL.createObjectURL(file)
}

function addCredential() {
  if (credentials.value.length >= 5) return ElMessage.warning('证件材料最多上传5份')
  credentials.value.push({
    key: ++credSeq, credentialType: '', credentialNo: '', issuer: '', validUntil: '',
    file: null, previewUrl: '', isPdf: false
  })
}

function removeCredential(index) {
  const c = credentials.value[index]
  if (c?.previewUrl) URL.revokeObjectURL(c.previewUrl)
  credentials.value.splice(index, 1)
}

function triggerCredInput(key) {
  document.getElementById('cred-file-' + key)?.click()
}

function onCredentialFileChange(c, e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  const err = validateFile(file, 'credential')
  if (err) return ElMessage.warning(err)
  if (c.previewUrl) URL.revokeObjectURL(c.previewUrl)
  c.file = file
  c.isPdf = extOf(file.name) === 'pdf'
  c.previewUrl = URL.createObjectURL(file)
}

function clearCredentialFile(c) {
  if (c.previewUrl) URL.revokeObjectURL(c.previewUrl)
  c.file = null
  c.previewUrl = ''
  c.isPdf = false
}

function previewImage(url) {
  previewUrl.value = url
  previewVisible.value = true
}

function openPdf(url) {
  const w = window.open(url, '_blank')
  if (w) w.opener = null
}

function validate() {
  const username = form.username.trim()
  if (!username) return '请输入登录用户名'
  if (!/^[A-Za-z0-9_]{3,30}$/.test(username)) return '用户名需为3-30位字母、数字或下划线'
  if (!form.realName.trim()) return '请输入真实姓名'
  if (!form.password || form.password.length < 6) return '密码长度不能少于 6 位'
  if (form.password.length > 50) return '密码长度不能超过 50 位'
  if (form.password !== form.confirm) return '两次输入的密码不一致'
  if (role.value === 'patient') return ''

  if (!form.phone.trim()) return '请输入手机号'
  if (!form.specialty) return '请选择擅长方向（专业方向）'
  if (!form.title.trim()) return '请输入职称'
  if (!form.institution.trim()) return '请输入所在机构'
  const years = form.yearsOfExperience
  if (years === null || years === undefined || years === '' || !Number.isInteger(Number(years)) || Number(years) < 0 || Number(years) > 80) {
    return '从业年限需为0-80的整数'
  }
  if (!form.introduction.trim()) return '请输入个人简介'
  if (!avatarFile.value) return '请上传头像或照片'
  if (credentials.value.length < 1) return '请至少上传1份证件材料'
  if (credentials.value.length > 5) return '证件材料最多上传5份'
  for (let i = 0; i < credentials.value.length; i++) {
    const c = credentials.value[i]
    const label = `第${i + 1}份证件材料`
    if (!c.credentialType) return `${label}请选择或填写证件类型`
    if (!c.credentialNo.trim()) return `${label}请填写证件编号`
    if (!c.issuer.trim()) return `${label}请填写发证机构`
    if (!c.file) return `${label}请选择文件`
    const fileErr = validateFile(c.file, 'credential')
    if (fileErr) return `${label}：${fileErr}`
  }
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
      const payload = {
        username: form.username.trim(),
        password: form.password,
        realName: form.realName.trim(),
        phone: form.phone.trim(),
        specialty: form.specialty,
        title: form.title.trim(),
        institution: form.institution.trim(),
        yearsOfExperience: Number(form.yearsOfExperience),
        introduction: form.introduction.trim(),
        credentials: credentials.value.map(c => ({
          credentialType: c.credentialType,
          credentialNo: c.credentialNo.trim(),
          issuer: c.issuer.trim(),
          validUntil: c.validUntil || null
        }))
      }
      const fd = new FormData()
      fd.append('data', new Blob([JSON.stringify(payload)], { type: 'application/json' }))
      fd.append('avatar', avatarFile.value)
      credentials.value.forEach(c => fd.append('credentialFiles', c.file))
      await registerTherapist(fd)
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

onBeforeUnmount(() => {
  if (avatarPreview.value) URL.revokeObjectURL(avatarPreview.value)
  credentials.value.forEach(c => { if (c.previewUrl) URL.revokeObjectURL(c.previewUrl) })
})
</script>

<style scoped>
.reg-page { min-height: 100%; display: flex; align-items: center; justify-content: center; padding: 30px 16px; background: #f3f7f4; }
.reg-card { width: 100%; max-width: 760px; background: #fff; border: 1px solid var(--line); border-radius: 10px; padding: 26px 32px 30px; box-shadow: 0 10px 30px rgba(24, 60, 40, .08); }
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
.reg-section { margin: 4px 0 16px; padding: 14px 16px; border: 1px solid var(--line); border-radius: 8px; background: #fafcfb; }
.section-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 10px; }
.section-title { font-size: 13.5px; font-weight: 600; color: var(--text-1); margin-bottom: 8px; }
.section-head .section-title { margin-bottom: 0; }
.section-title i { color: #e5484d; font-style: normal; }
.section-title small { font-weight: 400; font-size: 12px; color: var(--text-3); }
.hint { font-size: 12px; color: var(--text-3); line-height: 1.6; margin: 0; }
.hidden-file { display: none; }
.avatar-upload { display: flex; align-items: center; gap: 16px; }
.avatar-box { width: 84px; height: 84px; border-radius: 8px; border: 1px dashed #c9d6cd; background: #fff; display: flex; align-items: center; justify-content: center; overflow: hidden; color: var(--text-3); font-size: 12px; flex-shrink: 0; }
.avatar-box img { width: 100%; height: 100%; object-fit: cover; cursor: zoom-in; }
.avatar-actions { display: flex; flex-direction: column; gap: 8px; align-items: flex-start; }
.cred-empty { font-size: 12.5px; color: #b26a00; padding: 8px 0; }
.cred-item { border: 1px solid var(--line); border-radius: 8px; background: #fff; padding: 12px 14px; margin-bottom: 10px; }
.cred-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 6px; }
.cred-head strong { font-size: 13px; color: var(--text-1); }
.cred-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0 14px; }
.cred-file-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; padding-top: 4px; border-top: 1px dashed var(--line); margin-top: 2px; }
.cred-preview { display: flex; align-items: center; gap: 10px; min-width: 0; }
.cred-thumb { width: 56px; height: 56px; object-fit: cover; border-radius: 6px; border: 1px solid var(--line); cursor: zoom-in; }
.pdf-chip { width: 56px; height: 56px; border-radius: 6px; background: #fdecec; color: #c0392b; display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: 13px; }
.cred-file-meta { display: flex; flex-direction: column; min-width: 0; max-width: 220px; }
.file-name { font-size: 12.5px; color: var(--text-1); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.cred-file-meta small { font-size: 11.5px; color: var(--text-3); }
.cred-file-actions { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.preview-large { display: block; max-width: 100%; max-height: 70vh; margin: 0 auto; object-fit: contain; }
@media (max-width: 640px) {
  .reg-grid, .cred-grid { grid-template-columns: 1fr; }
  .reg-card { padding: 20px 18px 24px; }
}
</style>
