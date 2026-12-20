<template>
  <div class="pc-page">
    <!-- 面包屑 -->
    <div class="pc-crumb">
      <span @click="$router.push('/patient/home')">首页</span>
      <em>/</em>
      <span>个人中心</span>
      <em>/</em>
      <span class="cur">{{ tabLabel }}</span>
    </div>

    <!-- 页头 + 选项卡 -->
    <div class="pc-head">
      <div>
        <h1>个人中心</h1>
        <p>管理您的康复档案、基本信息与账号安全设置</p>
      </div>
      <div class="pc-tabs">
        <button :class="{ on: tab === 'rehab' }" @click="setTab('rehab')">康复档案</button>
        <button :class="{ on: tab === 'basic' }" @click="setTab('basic')">基本信息</button>
        <button :class="{ on: tab === 'security' }" @click="setTab('security')">账号安全</button>
      </div>
    </div>

    <div v-if="showGuide" class="pc-guide">
      <strong>首次登录引导：</strong>请先完善当前康复档案的核心必填项（受伤部位、损伤类型、康复阶段）。未完善时首页会置顶提醒，但不会限制您使用其他功能。
    </div>

    <div class="pc-layout" :class="{ 'is-single': tab !== 'basic' }">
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
          <p class="pc-hint">这里的既往病史会随基本资料一并授权；当前康复问题请在「康复档案」中单独填写。</p>
        </div>

        <div class="pc-tip">
          提示：基本资料与当前康复档案默认授权给受理您求助申请的康复师查看；运动记录、不适记录由您在提交申请时自主选择是否授权。
        </div>

        <div class="pc-actions">
          <button class="pc-save" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存修改' }}</button>
          <button class="pc-reset" @click="reset">重置</button>
        </div>
      </aside>

      <!-- 右：修改密码 -->
      <section v-else-if="tab === 'security'" class="pc-card pc-security">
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

      <!-- 康复档案 -->
      <section v-else class="pc-card pc-rehab">
        <div class="pc-rehab-head">
          <div>
            <div class="pc-card-title">当前康复档案</div>
            <p class="pc-card-sub">一名患者维护一份当前康复档案；受伤部位、损伤类型、康复阶段为核心必填项，其余信息用于提高完整度。</p>
          </div>
          <span class="pc-state" :class="profileCompleted ? 'is-ok' : 'is-todo'">
            {{ profileCompleted ? '核心必填已完善' : '待完善' }}
          </span>
        </div>

        <div v-if="!rehabLoaded" class="pc-loading">正在读取康复档案…</div>
        <template v-else>
          <div class="pc-complete" :class="{ 'is-ok': profileCompleted }">
            <div class="pc-complete-top">
              <strong>已保存档案完整度 {{ completeness.percent ?? 0 }}%</strong>
              <span>已填 {{ completeness.totalFilled ?? 0 }}/{{ completeness.totalCount ?? 9 }} 项（核心必填 {{ completeness.coreFilled ?? 0 }}/{{ completeness.coreTotal ?? 3 }}）</span>
            </div>
            <div class="pc-bar" role="progressbar" :aria-valuenow="completeness.percent ?? 0" aria-valuemin="0" aria-valuemax="100">
              <i :style="{ width: (completeness.percent ?? 0) + '%' }"></i>
            </div>
            <p v-if="!profileCompleted" class="pc-complete-tip is-todo">
              还需完善核心必填：{{ (completeness.missingCore || []).join('、') || '请检查核心必填项' }}。
            </p>
            <p v-else-if="(completeness.optionalFilled ?? 0) < (completeness.optionalTotal ?? 6)" class="pc-complete-tip">
              核心必填已完善。补充日期、目标、症状与禁忌等信息，方便康复师更全面地了解您的情况。
            </p>
            <p v-else class="pc-complete-tip is-ok">档案信息已全部填写完整。</p>
            <p class="pc-summary-line">
              <template v-if="profileData?.rehabSummary">当前档案摘要：{{ profileData.rehabSummary }}</template>
              <template v-else>填写核心必填后，将生成可供授权查看与求助展示的档案摘要。</template>
              <template v-if="profileData?.rehabWeekText"> · {{ profileData.rehabWeekText }}</template>
            </p>
            <p v-if="!profileData?.rehabStartDate" class="pc-summary-line">尚未填写受伤日期或手术日期，暂不计算康复周数。</p>
          </div>

          <div v-if="!profileCompleted" class="pc-tip pc-start-tip">
            完善康复档案后，首页的待完善提醒会自动消失，顶部也会根据受伤/手术日期显示康复周数与阶段。
          </div>

          <div class="pc-section-title">核心必填 <small>用于匹配康复知识与展示档案摘要</small></div>
          <div class="pc-grid">
            <div class="pc-field">
              <label>受伤部位 <i>*</i></label>
              <el-select v-model="rehabForm.injuryPart" placeholder="请选择受伤部位" filterable style="width:100%">
                <el-option v-for="o in injuryPartOptions" :key="o.code" :label="o.name" :value="o.code" />
              </el-select>
              <p class="pc-hint">例：膝关节、踝关节。用于匹配知识库分类。</p>
            </div>
            <div class="pc-field">
              <label>康复阶段 <i>*</i></label>
              <el-select v-model="rehabForm.rehabStage" placeholder="请选择康复阶段" style="width:100%">
                <el-option v-for="o in rehabStageOptions" :key="o.code" :label="o.name" :value="o.code" />
              </el-select>
              <p class="pc-hint">例：恢复期。按当前所处阶段选择，可随时更新。</p>
            </div>
          </div>
          <div class="pc-field">
            <label>损伤类型 <i>*</i></label>
            <el-input v-model="rehabForm.injuryType" maxlength="100" show-word-limit placeholder="例如：前交叉韧带重建术后、踝关节扭伤" />
            <p class="pc-hint">填写医生诊断或损伤名称即可，不需要填写复杂医学量表。</p>
          </div>

          <div class="pc-section-title">补充信息 <small>选填，用于提高档案完整度</small></div>
          <div class="pc-grid">
            <div class="pc-field">
              <label>受伤日期</label>
              <el-date-picker v-model="rehabForm.injuryDate" type="date" value-format="YYYY-MM-DD" placeholder="选择受伤日期"
                :disabled-date="isFutureDate" style="width:100%" />
              <p class="pc-hint">不确定可留空；不能晚于今天。</p>
            </div>
            <div class="pc-field">
              <label>手术日期</label>
              <el-date-picker v-model="rehabForm.surgeryDate" type="date" value-format="YYYY-MM-DD" placeholder="未手术可留空"
                :disabled-date="isFutureDate" style="width:100%" />
              <p class="pc-hint">如已手术请填写，不能晚于今天且不能早于受伤日期。</p>
            </div>
          </div>
          <div class="pc-field">
            <label>康复目标</label>
            <el-input v-model="rehabForm.rehabGoal" type="textarea" :rows="2" maxlength="500" show-word-limit
              placeholder="例如：恢复日常行走与上下楼梯，逐步重返慢跑" />
            <p class="pc-hint">用一两句话写下近期最想恢复的能力。</p>
          </div>
          <div class="pc-field">
            <label>当前主要症状</label>
            <el-input v-model="rehabForm.currentSymptoms" type="textarea" :rows="2" maxlength="500" show-word-limit
              placeholder="例如：训练后右膝偶有轻微酸胀，休息后缓解" />
            <p class="pc-hint">描述目前最主要的感受或不适即可。</p>
          </div>
          <div class="pc-field">
            <label>禁忌事项</label>
            <el-input v-model="rehabForm.contraindications" type="textarea" :rows="2" maxlength="500" show-word-limit
              placeholder="例如：避免深蹲超过90度、避免急停急转及负重跳跃" />
            <p class="pc-hint">医生或康复师明确提醒暂时不能做的动作。</p>
          </div>
          <div class="pc-field">
            <label>过敏史</label>
            <el-input v-model="rehabForm.allergyHistory" maxlength="255" show-word-limit
              placeholder="例如：无已知药物过敏；或填写具体过敏药物/物品" />
            <p class="pc-hint">如无过敏可填写“无已知药物过敏”。</p>
          </div>

          <div class="pc-tip">
            提示：保存后，受理您求助申请的康复师可在授权数据中查看当前康复档案；待处理或被拒绝的申请不会向康复师展示档案内容。
          </div>

          <div v-if="rehabDirty" class="pc-dirty">您有尚未保存的康复档案修改，请点击「保存康复档案」。</div>
          <div v-if="rehabSavedTip && !rehabDirty" class="pc-saved">康复档案已保存，刷新页面后仍会保留。</div>
          <div v-if="rehabError" class="pc-error">保存失败：{{ rehabError }}</div>

          <div class="pc-actions">
            <button class="pc-save" :disabled="rehabSaving" @click="saveRehab">{{ rehabSaving ? '保存中…' : '保存康复档案' }}</button>
            <button class="pc-reset" :disabled="rehabSaving" @click="resetRehab">撤销未保存修改</button>
          </div>
        </template>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted, onUnmounted, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getPatientProfile, updatePatientProfile, updatePatientRehabProfile } from '../../api/patient'
import { useUserStore } from '../../store/user'
import { todayStr } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const tab = ref('rehab')
const TAB_VALUES = ['rehab', 'basic', 'security']
const TAB_LABELS = { rehab: '康复档案', basic: '基本信息', security: '账号安全' }
const tabLabel = computed(() => TAB_LABELS[tab.value] || '康复档案')
const saving = ref(false)
const changing = ref(false)
const genders = ['男', '女', '其他']
const profile = reactive({ username: '' })
const form = reactive({
  realName: '', phone: '', gender: '', birthDate: '', height: null, weight: null, medicalHistory: ''
})
const original = ref(null)
const pwd = reactive({ old: '', next: '', confirm: '' })

// ---------- 康复档案 ----------
const profileData = ref(null)
const rehabLoaded = ref(false)
const rehabSaving = ref(false)
const rehabDirty = ref(false)
const rehabSavedTip = ref(false)
const rehabError = ref('')
const rehabForm = reactive({
  injuryPart: '', injuryType: '', injuryDate: '', surgeryDate: '', rehabStage: '',
  rehabGoal: '', contraindications: '', currentSymptoms: '', allergyHistory: ''
})
const rehabOriginal = ref(null)

const injuryPartOptions = computed(() => profileData.value?.injuryPartOptions || [])
const rehabStageOptions = computed(() => profileData.value?.rehabStageOptions || [])
const completeness = computed(() => profileData.value?.completeness || {})
const profileCompleted = computed(() => !!profileData.value?.profileCompleted)
const showGuide = computed(() => route.query.guide === '1' && tab.value === 'rehab' && rehabLoaded.value && !profileCompleted.value)

function rehabSnapshot() {
  return {
    injuryPart: rehabForm.injuryPart || '',
    injuryType: (rehabForm.injuryType || '').trim(),
    injuryDate: rehabForm.injuryDate || '',
    surgeryDate: rehabForm.surgeryDate || '',
    rehabStage: rehabForm.rehabStage || '',
    rehabGoal: (rehabForm.rehabGoal || '').trim(),
    contraindications: (rehabForm.contraindications || '').trim(),
    currentSymptoms: (rehabForm.currentSymptoms || '').trim(),
    allergyHistory: (rehabForm.allergyHistory || '').trim()
  }
}

function computeRehabDirty() {
  if (!rehabOriginal.value) return false
  rehabDirty.value = JSON.stringify(rehabSnapshot()) !== JSON.stringify(rehabOriginal.value)
}

watch(rehabForm, () => {
  computeRehabDirty()
  if (rehabDirty.value) {
    rehabSavedTip.value = false
    rehabError.value = ''
  }
})

function setTab(next, syncRoute = true) {
  const value = TAB_VALUES.includes(next) ? next : 'rehab'
  tab.value = value
  if (syncRoute && route.query.tab !== value) {
    router.replace({ path: '/patient/profile', query: { ...route.query, tab: value } })
  }
}

watch(() => route.query.tab, value => {
  setTab(typeof value === 'string' ? value : 'rehab', false)
}, { immediate: true })

function fillBasic(data) {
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

function fillRehab(data) {
  rehabForm.injuryPart = data.injuryPart || ''
  rehabForm.injuryType = data.injuryType || ''
  rehabForm.injuryDate = data.injuryDate || ''
  rehabForm.surgeryDate = data.surgeryDate || ''
  rehabForm.rehabStage = data.rehabStage || ''
  rehabForm.rehabGoal = data.rehabGoal || ''
  rehabForm.contraindications = data.contraindications || ''
  rehabForm.currentSymptoms = data.currentSymptoms || ''
  rehabForm.allergyHistory = data.allergyHistory || ''
  rehabOriginal.value = rehabSnapshot()
  rehabDirty.value = false
}

function fill(data) {
  profileData.value = data || {}
  fillBasic(data || {})
  fillRehab(data || {})
  rehabLoaded.value = true
}

async function load() {
  try {
    const data = await getPatientProfile()
    fill(data || {})
  } catch (e) {
    // 错误提示由拦截器统一处理
    rehabLoaded.value = true
  }
}

function isFutureDate(date) {
  return date.getTime() > Date.now()
}

function normalizePayload() {
  const s = rehabSnapshot()
  return {
    injuryPart: s.injuryPart || null,
    injuryType: s.injuryType || null,
    injuryDate: s.injuryDate || null,
    surgeryDate: s.surgeryDate || null,
    rehabStage: s.rehabStage || null,
    rehabGoal: s.rehabGoal || null,
    contraindications: s.contraindications || null,
    currentSymptoms: s.currentSymptoms || null,
    allergyHistory: s.allergyHistory || null
  }
}

async function saveRehab() {
  const s = rehabSnapshot()
  if (!s.injuryPart) return ElMessage.warning('请选择受伤部位')
  if (!s.injuryType) return ElMessage.warning('请填写损伤类型')
  if (!s.rehabStage) return ElMessage.warning('请选择康复阶段')
  const today = todayStr()
  if (s.injuryDate && s.injuryDate > today) return ElMessage.warning('受伤日期不能晚于今天')
  if (s.surgeryDate && s.surgeryDate > today) return ElMessage.warning('手术日期不能晚于今天')
  if (s.injuryDate && s.surgeryDate && s.surgeryDate < s.injuryDate) return ElMessage.warning('手术日期不能早于受伤日期')
  rehabSaving.value = true
  rehabError.value = ''
  try {
    const data = await updatePatientRehabProfile(normalizePayload())
    profileData.value = data || profileData.value
    fillRehab(data || {})
    rehabSavedTip.value = true
    ElMessage.success('康复档案已保存')
    window.dispatchEvent(new Event('patient-profile-updated'))
  } catch (e) {
    rehabError.value = e?.message || '保存失败，请稍后重试'
  } finally {
    rehabSaving.value = false
  }
}

function resetRehab() {
  if (!rehabDirty.value) {
    ElMessage.info('当前没有未保存的修改')
    return
  }
  if (rehabOriginal.value) Object.assign(rehabForm, rehabOriginal.value)
  rehabDirty.value = false
  rehabError.value = ''
  rehabSavedTip.value = false
  ElMessage.info('已撤销未保存的修改')
}

async function save() {
  if (!form.realName.trim()) return ElMessage.warning('请填写姓名')
  if (form.birthDate && form.birthDate > todayStr()) return ElMessage.warning('出生日期不能晚于今天')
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
    const wasRehabDirty = rehabDirty.value
    profileData.value = data || profileData.value
    fillBasic(data || {})
    if (wasRehabDirty) {
      // 保留尚未保存的康复档案草稿，避免被基本信息接口返回覆盖
      computeRehabDirty()
    } else {
      fillRehab(data || {})
    }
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

function handleBeforeUnload(e) {
  if (rehabDirty.value) {
    e.preventDefault()
    e.returnValue = ''
  }
}

onBeforeRouteLeave(async () => {
  if (!rehabDirty.value) return true
  try {
    await ElMessageBox.confirm('康复档案有尚未保存的修改，离开后这些修改将丢失。确定离开吗？', '未保存的修改', {
      type: 'warning', confirmButtonText: '离开页面', cancelButtonText: '继续编辑'
    })
    return true
  } catch (e) {
    return false
  }
})

onMounted(() => {
  load()
  window.addEventListener('beforeunload', handleBeforeUnload)
})
onUnmounted(() => {
  window.removeEventListener('beforeunload', handleBeforeUnload)
})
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

.pc-tabs { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; border-bottom: 1px solid var(--line); }
.pc-tabs button { position: relative; padding: 9px 14px; border: 0; background: none; font-size: 12.5px; color: var(--text-2); cursor: pointer; }
.pc-tabs button:hover { color: var(--g); }
.pc-tabs button.on { color: var(--g-dark); font-weight: 600; }
.pc-tabs button.on::after { content: ''; position: absolute; left: 10px; right: 10px; bottom: -1px; height: 2px; background: var(--g); }

.pc-guide { margin-bottom: 16px; padding: 11px 14px; background: #fff7e6; border: 1px solid #f0d39a; border-radius: 6px; font-size: 12.5px; line-height: 1.7; color: #8a5a00; }
.pc-guide strong { font-weight: 600; }

.pc-layout { display: grid; grid-template-columns: minmax(0, 560px); gap: 16px; align-items: start; }
.pc-layout.is-single { grid-template-columns: minmax(0, 820px); }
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
.pc-hint { margin-top: 6px; font-size: 11.5px; line-height: 1.65; color: var(--text-3); }

.pc-tip { display: flex; gap: 7px; margin-top: 4px; padding: 11px 13px; background: #eef8f2; border: 1px solid #d9eee2; border-radius: 6px; font-size: 11.5px; line-height: 1.7; color: var(--text-2); }
.pc-start-tip { margin-top: 14px; }

.pc-actions { display: flex; gap: 10px; margin-top: 18px; }
.pc-save { flex: 1; height: 38px; border: 0; border-radius: 5px; background: linear-gradient(90deg, #4cc38a, #1c8f5b); color: #fff; font-size: 13px; cursor: pointer; }
.pc-save:hover { opacity: .93; }
.pc-save:disabled { opacity: .6; cursor: not-allowed; }
.pc-reset { width: 82px; height: 38px; border: 1px solid var(--line); border-radius: 5px; background: #fff; color: var(--text-2); font-size: 13px; cursor: pointer; }
.pc-reset:hover { border-color: var(--g); color: var(--g); }
.pc-reset:disabled { opacity: .6; cursor: not-allowed; }

.pc-rehab-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; }
.pc-state { flex-shrink: 0; padding: 3px 9px; border-radius: 3px; font-size: 11px; white-space: nowrap; }
.pc-state.is-ok { color: var(--g-dark); background: var(--g-light); border: 1px solid #cfe6d7; }
.pc-state.is-todo { color: #a66a00; background: #fff7e6; border: 1px solid #f0d39a; }
.pc-loading { padding: 28px 0; text-align: center; color: var(--text-3); font-size: 13px; }

.pc-complete { margin-top: 16px; padding: 14px 16px; background: #f7faf8; border: 1px solid var(--line); border-radius: 6px; }
.pc-complete.is-ok { border-color: #cfe6d7; background: #f4faf6; }
.pc-complete-top { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.pc-complete-top strong { font-size: 13.5px; color: var(--text); }
.pc-complete-top span { font-size: 11.5px; color: var(--text-3); }
.pc-bar { height: 7px; margin-top: 10px; background: #e6ede9; border-radius: 4px; overflow: hidden; }
.pc-bar i { display: block; height: 100%; background: linear-gradient(90deg, #4cc38a, #1c8f5b); border-radius: 4px; transition: width .2s; }
.pc-complete-tip { margin-top: 8px; font-size: 12px; line-height: 1.7; color: var(--text-2); }
.pc-complete-tip.is-todo { color: #a66a00; }
.pc-complete-tip.is-ok { color: var(--g-dark); }
.pc-summary-line { margin-top: 5px; font-size: 11.5px; line-height: 1.7; color: var(--text-3); word-break: break-word; }

.pc-section-title { display: flex; align-items: baseline; gap: 8px; margin: 20px 0 12px; padding-left: 9px; border-left: 3px solid var(--g); font-size: 13.5px; font-weight: 600; color: var(--text); }
.pc-section-title small { font-size: 11.5px; font-weight: 400; color: var(--text-3); }

.pc-dirty { margin-top: 14px; padding: 10px 12px; background: #fff7e6; border: 1px solid #f0d39a; border-radius: 5px; color: #a66a00; font-size: 12.5px; line-height: 1.7; }
.pc-saved { margin-top: 14px; padding: 10px 12px; background: #eef8f2; border: 1px solid #cfe6d7; border-radius: 5px; color: var(--g-dark); font-size: 12.5px; line-height: 1.7; }
.pc-error { margin-top: 14px; padding: 10px 12px; background: #fdf1ef; border: 1px solid #f0cdc8; border-radius: 5px; color: #a93226; font-size: 12.5px; line-height: 1.7; word-break: break-word; }

@media (max-width: 1000px) {
  .pc-head { flex-direction: column; align-items: flex-start; }
  .pc-grid { grid-template-columns: 1fr; }
  .pc-save, .pc-reset { min-height: 44px; }
  .pc-tabs button { min-height: 44px; }
}

@media (max-width: 600px) {
  .pc-card { padding: 16px; }
  .pc-rehab-head { flex-direction: column; gap: 8px; }
  .pc-actions { flex-wrap: wrap; }
  .pc-actions .pc-save { flex: 1 1 100%; }
  .pc-actions .pc-reset { width: 100%; }
  .pc-complete-top { flex-direction: column; gap: 4px; }
}
</style>
