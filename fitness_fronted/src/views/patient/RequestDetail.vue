<template>
  <div v-loading="loading" class="rd-page">
    <div v-if="detail" class="rd-wrap">
      <!-- 顶部：返回 + 标题 + 状态 -->
      <div class="rd-head">
        <div>
          <button type="button" class="rd-back" @click="$router.push('/patient/requests')">← 返回我的求助</button>
          <h1 class="rd-title">
            求助详情
            <span class="rd-no">#{{ String(detail.id || '').padStart(4, '0') }}</span>
            <span class="rd-status" :class="detail.status">{{ detail.statusText }}</span>
          </h1>
          <p class="rd-sub">
            康复师：{{ detail.therapistName }}（{{ detail.therapistTitle || '康复师' }}）
            · 问题类型：{{ detail.requestTypeText || '其他' }}
            · 紧急程度：{{ detail.urgencyText || '普通' }}
          </p>
        </div>
        <div class="rd-head-actions">
          <el-button v-if="hasAction('withdraw')" :loading="busy" @click="withdraw">撤回申请</el-button>
          <el-button v-if="hasAction('chat')" type="primary" @click="scrollTo('rd-chat')">在线沟通</el-button>
          <el-button v-if="hasAction('re_request')" type="primary" @click="$router.push('/patient/therapists')">再次求助</el-button>
          <el-button v-if="hasAction('choose_other_therapist')" type="primary" @click="$router.push('/patient/therapists')">换康复师</el-button>
        </div>
      </div>

      <!-- 状态进度与下一步提示 -->
      <section class="rd-card">
        <div class="rd-steps">
          <div v-for="(s, i) in stepList" :key="s.key" class="rd-step" :class="s.cls">
            <span class="rd-step-dot">{{ i + 1 }}</span>
            <div>
              <strong>{{ s.label }}</strong>
              <small>{{ s.time ? fmtDateTime(s.time) : s.desc }}</small>
            </div>
          </div>
        </div>
        <el-alert :closable="false" type="info" class="rd-hint" :title="detail.statusHint || '暂无状态说明'" />
        <div v-if="detail.status === 'rejected' && detail.rejectReason" class="rd-reject">
          拒绝原因：{{ detail.rejectReason }}
        </div>
      </section>

      <div class="rd-grid">
        <!-- 左列 -->
        <div class="rd-main">
          <!-- 问题描述 -->
          <section class="rd-card">
            <h2 class="rd-card-title">问题描述</h2>
            <p class="rd-desc">{{ detail.description || '暂无问题描述' }}</p>
            <div class="rd-meta">
              <span>提交时间：{{ fmtDateTime(detail.createdAt) || '—' }}</span>
              <span v-if="detail.acceptedAt">受理时间：{{ fmtDateTime(detail.acceptedAt) }}</span>
              <span v-if="detail.completedAt">完成时间：{{ fmtDateTime(detail.completedAt) }}</span>
              <span v-if="detail.withdrawnAt">撤回时间：{{ fmtDateTime(detail.withdrawnAt) }}</span>
            </div>
          </section>

          <!-- 康复档案摘要 -->
          <section class="rd-card">
            <h2 class="rd-card-title">康复档案摘要</h2>
            <p class="rd-profile">{{ detail.rehabSummary || '暂未完善康复档案' }}</p>
            <p class="rd-tip">康复档案属于基本资料（默认授权且不可撤销）；康复师仅在申请受理后可见摘要。</p>
          </section>

          <!-- 授权范围 -->
          <section class="rd-card">
            <div class="rd-card-head">
              <h2 class="rd-card-title">授权范围</h2>
              <el-tag size="small" :type="detail.authEditable ? 'success' : 'info'">
                {{ detail.authEditable ? '可调整' : '已锁定' }}
              </el-tag>
            </div>
            <p class="rd-rule">{{ detail.authRuleText }}</p>
            <div v-if="detail.authItems.length" class="rd-auth-list">
              <label v-for="item in detail.authItems" :key="item.authType" class="rd-auth-item"
                :class="{ disabled: !detail.authEditable || !item.revocable || savingAuth }">
                <input type="checkbox" :checked="authSelected.includes(item.authType)"
                  :disabled="!detail.authEditable || !item.revocable || savingAuth"
                  @change="onAuthToggle(item.authType, $event.target.checked)" />
                <span class="rd-auth-text">{{ item.authText || item.authType }}</span>
                <span v-if="!item.revocable" class="rd-auth-tag basic">默认授权 · 不可撤销</span>
                <span v-else-if="!item.active" class="rd-auth-tag revoked">
                  已撤销{{ item.revokedAt ? ' · ' + fmtDateTime(item.revokedAt) : '' }}
                </span>
                <span v-else class="rd-auth-tag active">已授权</span>
              </label>
            </div>
            <div v-else class="rd-empty">授权信息暂未返回，请稍后重试</div>
            <p class="rd-tip">
              授权包含申请提交前 30 天及服务期间持续更新的数据；服务完成后康复师默认不能查看完成后新增的数据。
              撤销仅标记撤销时间并保留授权记录用于审计，重新勾选可恢复。
            </p>
          </section>

          <!-- 关联风险预警 -->
          <section v-if="detail.riskAlert" class="rd-card">
            <h2 class="rd-card-title">关联风险预警</h2>
            <div class="rd-risk" :class="detail.riskAlert.riskLevel">
              <div class="rd-risk-head">
                <strong>{{ detail.riskAlert.riskLevelText || riskLevelFallback(detail.riskAlert.riskLevel) }} · {{ detail.riskAlert.sourceTypeText || '风险提示' }}</strong>
                <span>{{ detail.riskAlert.statusText || '状态未知' }} · {{ fmtDateTime(detail.riskAlert.createdAt) || '—' }}</span>
              </div>
              <p>{{ detail.riskAlert.message || '暂无风险说明' }}</p>
              <p class="rd-risk-sug">建议：{{ detail.riskAlert.suggestion || '请遵循康复师指导' }}</p>
            </div>
          </section>

          <!-- 关联阶段总结 -->
          <section v-if="detail.linkedSummary" class="rd-card">
            <div class="rd-card-head">
              <h2 class="rd-card-title">关联阶段总结</h2>
              <el-button size="small" link type="primary" @click="$router.push('/patient/summary')">前往阶段总结 →</el-button>
            </div>
            <div class="rd-summary">
              <div class="rd-summary-meta">
                近 {{ detail.linkedSummary.periodDays ?? '—' }} 天（{{ detail.linkedSummary.periodStart || '—' }} 至 {{ detail.linkedSummary.periodEnd || '—' }}）
                · 最高风险：{{ detail.linkedSummary.riskLevelText || '无风险事件' }}
                · 有效记录 {{ detail.linkedSummary.recordCount ?? 0 }} 条
                · {{ detail.linkedSummary.generatedTypeText || '旧版总结' }}
              </div>
              <p class="rd-summary-preview">{{ detail.linkedSummary.contentPreview || '暂无总结预览' }}</p>
            </div>
          </section>

          <!-- 关联康复记录 -->
          <section class="rd-card">
            <h2 class="rd-card-title">授权范围内的康复记录</h2>
            <template v-if="detail.records">
              <p class="rd-tip">
                数据窗口：{{ fmtDateTime(detail.records.windowStart) || '—' }} 至 {{ fmtDateTime(detail.records.windowEnd) || '—' }}
                · 运动 {{ recordExerciseCount }} 条、不适 {{ recordDiscomfortCount }} 条（最多展示最近 10 条）
              </p>
              <div v-if="!recordExercises.length && !recordDiscomforts.length" class="rd-empty">窗口内暂无康复记录</div>
              <div v-if="recordExercises.length" class="rd-record-group">
                <h3>运动记录</h3>
                <div v-for="e in recordExercises" :key="'ex' + (e.id ?? e.exerciseDate)" class="rd-record-row">
                  <span>{{ fmtDateTime(e.exerciseDate) || '—' }} · {{ e.exerciseType || '运动' }}</span>
                  <span>{{ e.duration ?? '—' }} 分钟 · 完成：{{ e.completionStatusText || '—' }} · 训练后疼痛：{{ e.painAfter ?? '—' }}</span>
                </div>
              </div>
              <div v-if="recordDiscomforts.length" class="rd-record-group">
                <h3>不适记录</h3>
                <div v-for="d in recordDiscomforts" :key="'dis' + (d.id ?? d.occurTime)" class="rd-record-row">
                  <span>{{ fmtDateTime(d.occurTime) || '—' }} · {{ d.bodyPart || '不适' }} · {{ d.severityText || '未分级' }}</span>
                  <span>疼痛评分：{{ d.painScore ?? '—' }} · {{ d.description || '无补充描述' }}</span>
                </div>
              </div>
            </template>
            <div v-else class="rd-empty">暂无授权范围内的康复记录</div>
          </section>
        </div>

        <!-- 右列 -->
        <div class="rd-side">
          <!-- 处理结果 -->
          <section class="rd-card">
            <h2 class="rd-card-title">处理结果</h2>
            <template v-if="detail.status === 'completed'">
              <p class="rd-ok">服务已于 {{ fmtDateTime(detail.completedAt) || '—' }} 完成。</p>
              <p v-if="detail.latestGuidance" class="rd-tip">
                最新指导建议：第 {{ detail.latestGuidance.versionNo ?? '—' }} 版 · 更新于 {{ fmtDateTime(detail.latestGuidance.updatedAt || detail.latestGuidance.createdAt) || '—' }}
              </p>
              <p v-else class="rd-tip">本次服务未填写指导建议。</p>
            </template>
            <template v-else-if="detail.status === 'rejected'">
              <p class="rd-warn">申请被拒绝：{{ detail.rejectReason || '康复师未填写拒绝原因' }}</p>
              <p class="rd-tip">您可以选择其他康复师重新提交申请。</p>
            </template>
            <template v-else-if="detail.status === 'withdrawn'">
              <p class="rd-tip">申请已撤回，申请与授权记录保留用于审计，默认列表不再展示。</p>
            </template>
            <template v-else-if="detail.status === 'serving'">
              <p class="rd-tip">康复师正在为您服务；服务完成后将在此展示处理结果与最终指导建议。</p>
            </template>
            <template v-else-if="detail.status === 'pending'">
              <p class="rd-tip">等待康复师受理，受理后可查看处理进展与指导建议。</p>
            </template>
            <template v-else>
              <p class="rd-tip">暂无法获取处理状态，请稍后刷新重试。</p>
            </template>
          </section>

          <!-- 最新指导与历史版本 -->
          <section class="rd-card">
            <div class="rd-card-head">
              <h2 class="rd-card-title">指导建议</h2>
              <span v-if="guidanceVersions.length" class="rd-version-count">共 {{ guidanceVersions.length }} 个版本</span>
            </div>
            <div v-if="!guidanceVersions.length" class="rd-empty">暂无指导建议</div>
            <div v-for="(g, idx) in guidanceVersions" :key="g.id ?? ('guidance-' + idx)" class="rd-guidance" :class="{ latest: isLatestGuidance(g, idx) }">
              <div class="rd-guidance-head">
                <strong>
                  第 {{ g.versionNo ?? (guidanceVersions.length - idx) }} 版
                  <span v-if="isLatestGuidance(g, idx)" class="rd-latest-tag">最新</span>
                </strong>
                <span>更新于 {{ fmtDateTime(g.updatedAt || g.createdAt) || '—' }}</span>
              </div>
              <p class="rd-guidance-content">{{ g.content || '暂无内容' }}</p>
            </div>
            <p class="rd-tip">每次保存均生成新版本并保留历史记录；服务完成后不可再修改指导建议。</p>
          </section>
        </div>
      </div>

      <!-- 在线沟通 -->
      <section id="rd-chat" ref="rdChat" class="rd-card rd-chat-section">
        <div class="rd-card-head">
          <h2 class="rd-card-title">在线沟通</h2>
          <el-tag v-if="detail.status === 'completed'" size="small" type="info">服务已完成 · 只读</el-tag>
          <el-tag v-else-if="detail.status === 'serving'" size="small" type="success">服务中 · 可发送消息</el-tag>
        </div>
        <template v-if="detail.chatAvailable">
          <div v-if="chatError" class="rd-chat-error">
            <span>{{ chatError }}</span>
            <el-button size="small" @click="retryChat">重试</el-button>
          </div>
          <div ref="msgBox" class="rd-msg-list">
            <div v-if="!chatMessages.length && !chatError" class="rd-empty">暂无消息，发送第一条消息与康复师沟通吧</div>
            <div v-if="!chatMessages.length && chatError" class="rd-empty">消息暂未加载成功，请点击上方“重试”</div>
            <div v-for="m in chatMessages" :key="m.id ?? (m.createdAt + '-' + m.content)" class="rd-msg" :class="m.senderRole === 'patient' ? 'me' : 'peer'">
              <div class="rd-msg-avatar">{{ (m.senderName || '用').slice(0, 1) }}</div>
              <div class="rd-msg-bubble">
                <div class="rd-msg-sender">{{ m.senderName || '用户' }} · {{ fmtDateTime(m.createdAt) || '—' }}</div>
                <div class="rd-msg-content">{{ m.content }}</div>
              </div>
            </div>
          </div>
          <div class="rd-chat-input">
            <el-input v-model="chatInput" :disabled="!chatCanSend" maxlength="1000"
              :placeholder="chatCanSend ? '输入消息，按 Enter 发送…' : '当前会话不可发送消息'"
              @keyup.enter="sendMessage" />
            <el-button type="primary" :disabled="!chatCanSend" :loading="chatSending" @click="sendMessage">发送</el-button>
          </div>
          <p class="rd-tip">
            {{ chatCanSend ? '仅服务中的申请可以发送消息；服务完成后会话转为只读，历史消息仍可查看。' : '当前会话为只读或尚未开启，无法发送消息。' }}
          </p>
        </template>
        <div v-else class="rd-empty">
          {{ detail.status === 'pending' ? '康复师受理申请后将开启在线沟通。' : '当前申请未开启在线沟通（已拒绝或已撤回）。' }}
        </div>
      </section>
    </div>

    <div v-else-if="!loading && loadError" class="rd-card rd-error">
      <p>{{ loadError }}</p>
      <el-button @click="loadDetail">重试</el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, onUnmounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getPatientRequestDetail,
  updatePatientRequestAuthorizations,
  withdrawHelpRequest,
  getPatientChatMessages,
  sendPatientChatMessage
} from '../../api/patient'
import { fmtDateTime } from '../../utils/format'

const route = useRoute()
const loading = ref(true)
const loadError = ref('')
const detail = ref(null)
const busy = ref(false)
const savingAuth = ref(false)
const authSelected = ref([])

const chatMessages = ref([])
const chatInput = ref('')
const chatSending = ref(false)
const chatError = ref('')
const msgBox = ref(null)
const rdChat = ref(null)

const STATUS_TEXT = {
  pending: '待处理',
  serving: '服务中',
  completed: '已完成',
  rejected: '已拒绝',
  withdrawn: '已撤回'
}
const DEFAULT_AUTH_RULE = '授权范围包含申请提交前 30 天及服务期间持续更新的数据；患者可随时撤销可选授权（基本资料默认授权且不可撤销）；服务完成后默认不能查看完成后新增的数据。'

let pollTimer = null
let refreshing = false
let chatLoading = false

const actionList = computed(() => Array.isArray(detail.value?.availableActions) ? detail.value.availableActions : [])
const authItems = computed(() => Array.isArray(detail.value?.authItems) ? detail.value.authItems : [])
const guidanceVersions = computed(() => Array.isArray(detail.value?.guidanceVersions) ? detail.value.guidanceVersions : [])
const recordExercises = computed(() => Array.isArray(detail.value?.records?.exercises) ? detail.value.records.exercises : [])
const recordDiscomforts = computed(() => Array.isArray(detail.value?.records?.discomforts) ? detail.value.records.discomforts : [])
const recordExerciseCount = computed(() => numberOrLength(detail.value?.records?.exerciseCount, recordExercises.value))
const recordDiscomfortCount = computed(() => numberOrLength(detail.value?.records?.discomfortCount, recordDiscomforts.value))
const chatCanSend = computed(() => detail.value?.status === 'serving' && detail.value?.chatAvailable === true && !detail.value?.chatReadOnly)

function numberOrLength(value, list) {
  const n = Number(value)
  return Number.isFinite(n) && n >= 0 ? n : list.length
}

function hasAction(action) {
  return actionList.value.includes(action)
}

function riskLevelFallback(level) {
  if (level === 'high') return '高风险'
  if (level === 'medium') return '中风险'
  if (level === 'low') return '低风险'
  return '风险提示'
}

function isLatestGuidance(g, idx) {
  const latest = detail.value?.latestGuidance
  if (latest && latest.id != null && g?.id != null) return latest.id === g.id
  if (latest && latest.versionNo != null && g?.versionNo != null) return latest.versionNo === g.versionNo
  return idx === 0
}

const stepList = computed(() => {
  const d = detail.value
  if (!d) return []
  if (d.status === 'rejected') {
    return [
      { key: 'submit', label: '提交申请', time: d.createdAt, cls: 'done' },
      { key: 'rejected', label: '已拒绝', time: d.updatedAt || d.createdAt, desc: '康复师拒绝本次申请', cls: 'error' }
    ]
  }
  if (d.status === 'withdrawn') {
    return [
      { key: 'submit', label: '提交申请', time: d.createdAt, cls: 'done' },
      { key: 'withdrawn', label: '已撤回', time: d.withdrawnAt, desc: '患者主动撤回申请', cls: 'muted' }
    ]
  }
  return [
    { key: 'submit', label: '提交申请', time: d.createdAt, cls: 'done' },
    {
      key: 'serving', label: '康复师受理',
      time: d.acceptedAt,
      desc: d.status === 'pending' ? '等待康复师受理' : '',
      cls: d.status === 'pending' ? 'current' : 'done'
    },
    {
      key: 'completed', label: '服务完成',
      time: d.completedAt,
      desc: d.status === 'completed' ? '已完成' : (d.status === 'serving' ? '服务中，完成后可查看结果' : '待开始'),
      cls: d.status === 'completed' ? 'done' : (d.status === 'serving' ? 'current' : '')
    }
  ]
})

function scrollTo(id) {
  const el = document.getElementById(id)
  if (el && el.scrollIntoView) el.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function scrollChatBottom() {
  nextTick(() => {
    if (msgBox.value) msgBox.value.scrollTop = msgBox.value.scrollHeight
  })
}

function notifyUnread() {
  window.dispatchEvent(new CustomEvent('chat-unread-refresh'))
}

function normalizeDetail(raw) {
  if (!raw || typeof raw !== 'object') {
    throw new Error('返回数据格式异常')
  }
  const status = typeof raw.status === 'string' ? raw.status : ''
  const latestGuidance = raw.latestGuidance && typeof raw.latestGuidance === 'object' ? raw.latestGuidance : null
  let versions = Array.isArray(raw.guidanceVersions) ? raw.guidanceVersions.filter(g => g && typeof g === 'object') : []
  if (!Array.isArray(raw.guidanceVersions) && latestGuidance) versions = [latestGuidance]
  let records = null
  if (raw.records && typeof raw.records === 'object') {
    const exercises = Array.isArray(raw.records.exercises) ? raw.records.exercises.filter(e => e && typeof e === 'object') : []
    const discomforts = Array.isArray(raw.records.discomforts) ? raw.records.discomforts.filter(d => d && typeof d === 'object') : []
    records = {
      ...raw.records,
      exercises,
      discomforts,
      exerciseCount: numberOrLength(raw.records.exerciseCount, exercises),
      discomfortCount: numberOrLength(raw.records.discomfortCount, discomforts)
    }
  }
  const chatAvailable = typeof raw.chatAvailable === 'boolean'
    ? raw.chatAvailable
    : (status === 'serving' || status === 'completed')
  const chatReadOnly = typeof raw.chatReadOnly === 'boolean'
    ? raw.chatReadOnly
    : status === 'completed'
  return {
    ...raw,
    id: raw.id ?? route.params.id,
    status,
    statusText: raw.statusText || STATUS_TEXT[status] || '状态未知',
    statusHint: raw.statusHint || '',
    description: raw.description || '',
    therapistName: raw.therapistName || '康复师',
    therapistTitle: raw.therapistTitle || '',
    requestTypeText: raw.requestTypeText || '其他',
    urgencyText: raw.urgencyText || '普通',
    availableActions: Array.isArray(raw.availableActions) ? raw.availableActions : [],
    authItems: Array.isArray(raw.authItems) ? raw.authItems.filter(i => i && typeof i === 'object') : [],
    authEditable: !!raw.authEditable,
    authRuleText: raw.authRuleText || DEFAULT_AUTH_RULE,
    guidanceVersions: versions,
    latestGuidance,
    records,
    chatAvailable,
    chatReadOnly,
    rejectReason: raw.rejectReason || '',
    linkedSummary: raw.linkedSummary && typeof raw.linkedSummary === 'object' ? raw.linkedSummary : null,
    riskAlert: raw.riskAlert && typeof raw.riskAlert === 'object' ? raw.riskAlert : null,
    rehabSummary: raw.rehabSummary || ''
  }
}

function applyDetail(raw, { syncAuth = true } = {}) {
  const normalized = normalizeDetail(raw)
  detail.value = normalized
  if (syncAuth && !savingAuth.value) {
    const next = normalized.authItems
      .filter(i => i.active && i.authType)
      .map(i => i.authType)
    if (!next.includes('basic')) next.unshift('basic')
    authSelected.value = next
  }
}

async function loadChat({ silent = false, forceScroll = false } = {}) {
  if (!detail.value?.chatAvailable) {
    if (!silent) {
      chatMessages.value = []
      chatError.value = ''
    }
    return
  }
  if (chatLoading) return
  chatLoading = true
  try {
    const data = await getPatientChatMessages(detail.value.id)
    if (!detail.value) return
    chatError.value = ''
    const next = Array.isArray(data?.messages) ? data.messages : []
    const prev = chatMessages.value
    const changed = forceScroll
      || next.length !== prev.length
      || (next.length > 0 && (!prev.length || next[next.length - 1]?.id !== prev[prev.length - 1]?.id))
    if (changed) {
      chatMessages.value = next
      if (forceScroll || next.length > prev.length) scrollChatBottom()
    }
    if (typeof data?.readOnly === 'boolean') detail.value.chatReadOnly = data.readOnly
    notifyUnread()
  } catch (e) {
    // 加载失败时保留已有消息，只显示明确错误与重试入口，不伪装成“暂无消息”
    chatError.value = e?.message ? `聊天消息加载失败：${e.message}` : '聊天消息加载失败，请检查网络后重试。'
  } finally {
    chatLoading = false
  }
}

async function retryChat() {
  await loadChat({ silent: false, forceScroll: false })
}

async function loadDetail() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await getPatientRequestDetail(route.params.id)
    applyDetail(data)
    chatError.value = ''
    await loadChat({ silent: false, forceScroll: true })
  } catch (e) {
    detail.value = null
    loadError.value = e?.message ? `求助详情加载失败：${e.message}` : '求助详情加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

/** 轮询静默刷新：状态、处理结果、最新指导与历史版本、授权范围、康复记录和聊天消息；不打断输入、不闪屏 */
async function refreshLiveData() {
  if (refreshing || loading.value || !detail.value) return
  refreshing = true
  const targetId = detail.value.id
  try {
    let data
    try {
      data = await getPatientRequestDetail(targetId)
    } catch (e) {
      return
    }
    if (!detail.value || String(detail.value.id) !== String(targetId)) return
    applyDetail(data, { syncAuth: !savingAuth.value })
    if (detail.value.chatAvailable && !chatSending.value) {
      await loadChat({ silent: true })
    }
  } finally {
    refreshing = false
  }
}

async function onAuthToggle(type, checked) {
  if (!detail.value?.authEditable || savingAuth.value) return
  const next = checked
    ? Array.from(new Set([...authSelected.value.filter(t => t !== 'basic'), type]))
    : authSelected.value.filter(t => t !== type && t !== 'basic')
  savingAuth.value = true
  try {
    const res = await updatePatientRequestAuthorizations(detail.value.id, next)
    authSelected.value = Array.isArray(res?.authTypes) ? res.authTypes : ['basic', ...next]
    ElMessage.success(checked ? '已恢复授权' : '已撤销该授权（授权记录保留用于审计）')
    await loadDetail()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    savingAuth.value = false
  }
}

async function withdraw() {
  try {
    await ElMessageBox.confirm(
      '确认撤回该求助申请吗？撤回后申请状态变为“已撤回”，申请与授权记录保留用于审计，默认列表不再展示。',
      '撤回申请',
      { type: 'warning', confirmButtonText: '确认撤回', cancelButtonText: '再想想' }
    )
  } catch (e) { return }
  busy.value = true
  try {
    await withdrawHelpRequest(detail.value.id)
    ElMessage.success('申请已撤回')
    await loadDetail()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busy.value = false
  }
}

async function sendMessage() {
  if (!chatCanSend.value || chatSending.value) return
  const text = chatInput.value.trim()
  if (!text) return ElMessage.warning('请输入消息内容')
  if (text.length > 1000) return ElMessage.warning('消息内容不能超过1000字')
  chatSending.value = true
  try {
    const msg = await sendPatientChatMessage(detail.value.id, text)
    chatError.value = ''
    chatMessages.value.push(msg)
    chatInput.value = ''
    scrollChatBottom()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    chatSending.value = false
  }
}

watch(() => route.params.id, (next, prev) => {
  if (next && next !== prev) {
    chatMessages.value = []
    chatInput.value = ''
    chatError.value = ''
    loadDetail()
  }
})

onMounted(async () => {
  await loadDetail()
  pollTimer = setInterval(() => {
    refreshLiveData()
  }, 5000)
})

onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer)
})
</script>

<style scoped>
.rd-page { min-height: 300px; }
.rd-wrap { max-width: 1180px; margin: 0 auto; display: flex; flex-direction: column; gap: 16px; }
.rd-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.rd-back { border: 0; background: none; color: var(--g); cursor: pointer; padding: 0; font-size: 13px; margin-bottom: 8px; }
.rd-title { margin: 0; font-size: 24px; font-weight: 700; color: #1e2a24; display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.rd-no { font-size: 14px; color: var(--text-3); font-weight: 500; }
.rd-sub { margin: 8px 0 0; font-size: 13px; color: var(--text-2); }
.rd-status { font-size: 12px; padding: 2px 10px; border: 1px solid; font-weight: 500; }
.rd-status.pending { color: #b8860b; border-color: #e5c76b; background: #fdf9ec; }
.rd-status.serving { color: var(--g); border-color: var(--g); background: var(--g-light); }
.rd-status.completed { color: var(--text-2); border-color: var(--line); background: #f5f7f6; }
.rd-status.rejected { color: #c0392b; border-color: #e9b3ac; background: #fdf1ef; }
.rd-status.withdrawn { color: #64748b; border-color: #cbd5e1; background: #f1f5f9; }
.rd-head-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.rd-card { background: #fff; border: 1px solid var(--line); padding: 18px 20px; }
.rd-card-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 10px; }
.rd-card-title { margin: 0 0 12px; font-size: 16px; font-weight: 600; color: #1e2a24; padding-left: 10px; border-left: 3px solid var(--g); line-height: 1.2; }
.rd-card-head .rd-card-title { margin-bottom: 0; }
.rd-steps { display: flex; gap: 18px; flex-wrap: wrap; margin-bottom: 14px; }
.rd-step { display: flex; align-items: flex-start; gap: 10px; flex: 1; min-width: 180px; color: var(--text-3); }
.rd-step-dot { width: 26px; height: 26px; border-radius: 50%; border: 1px solid #cbd5e1; display: inline-flex; align-items: center; justify-content: center; font-size: 12px; background: #fff; flex-shrink: 0; }
.rd-step strong { display: block; font-size: 13.5px; color: var(--text-2); }
.rd-step small { display: block; font-size: 11.5px; color: var(--text-3); margin-top: 3px; }
.rd-step.done .rd-step-dot { background: var(--g); border-color: var(--g); color: #fff; }
.rd-step.done strong { color: var(--text); }
.rd-step.current .rd-step-dot { border-color: var(--g); color: var(--g); font-weight: 700; }
.rd-step.current strong { color: var(--g-dark); }
.rd-step.error .rd-step-dot { background: #c0392b; border-color: #c0392b; color: #fff; }
.rd-step.error strong { color: #a93226; }
.rd-step.muted .rd-step-dot { background: #64748b; border-color: #64748b; color: #fff; }
.rd-hint { margin-top: 6px; }
.rd-reject { margin-top: 12px; padding: 10px 12px; background: #fdf1ef; border: 1px solid #f0cdc8; color: #a93226; font-size: 13px; line-height: 1.7; }
.rd-grid { display: grid; grid-template-columns: 1.35fr 1fr; gap: 16px; align-items: start; }
.rd-main, .rd-side { display: flex; flex-direction: column; gap: 16px; min-width: 0; }
.rd-desc { font-size: 14px; line-height: 1.8; white-space: pre-wrap; word-break: break-word; margin: 0; }
.rd-meta { display: flex; gap: 8px 20px; flex-wrap: wrap; margin-top: 12px; font-size: 12px; color: var(--text-2); }
.rd-profile { font-size: 14px; line-height: 1.8; margin: 0; color: #1e2a24; }
.rd-tip { font-size: 12px; color: var(--text-3); line-height: 1.7; margin: 8px 0 0; }
.rd-rule { font-size: 12.5px; line-height: 1.7; color: var(--text-2); background: #f7faf8; border: 1px solid #e3efe7; padding: 8px 10px; margin: 0 0 10px; }
.rd-auth-list { display: flex; flex-direction: column; gap: 8px; }
.rd-auth-item { display: flex; align-items: center; gap: 8px; font-size: 13.5px; cursor: pointer; padding: 8px 10px; border: 1px solid var(--line); background: #fff; }
.rd-auth-item.disabled { cursor: not-allowed; background: #fafcfb; }
.rd-auth-text { color: var(--text); }
.rd-auth-tag { margin-left: auto; font-size: 11px; padding: 2px 8px; border: 1px solid var(--line); color: var(--text-2); white-space: nowrap; }
.rd-auth-tag.basic { color: #64748b; background: #f1f5f9; }
.rd-auth-tag.revoked { color: #a93226; background: #fdf1ef; border-color: #f0cdc8; }
.rd-auth-tag.active { color: var(--g-dark); background: var(--g-light); border-color: #cfe6d7; }
.rd-risk { padding: 12px 14px; border: 1px solid var(--line); background: #fafcfb; }
.rd-risk.high { border-color: #e9b3ac; background: #fdf1ef; }
.rd-risk.medium { border-color: #f0d39a; background: #fdf9ec; }
.rd-risk-head { display: flex; justify-content: space-between; gap: 10px; font-size: 12.5px; margin-bottom: 6px; flex-wrap: wrap; }
.rd-risk p { margin: 4px 0 0; font-size: 13px; line-height: 1.7; }
.rd-risk-sug { color: var(--text-2); }
.rd-summary { background: #f7faf8; border: 1px solid #e3efe7; padding: 12px 14px; }
.rd-summary-meta { font-size: 12px; color: var(--text-2); line-height: 1.7; }
.rd-summary-preview { margin: 8px 0 0; font-size: 13px; line-height: 1.8; white-space: pre-wrap; color: var(--text); }
.rd-record-group { margin-top: 12px; }
.rd-record-group h3 { margin: 0 0 6px; font-size: 13px; color: var(--g-dark); }
.rd-record-row { display: flex; flex-direction: column; gap: 2px; padding: 7px 10px; border: 1px solid var(--line); margin-bottom: 6px; font-size: 12.5px; color: var(--text-2); }
.rd-record-row span:first-child { color: var(--text); font-weight: 500; }
.rd-empty { padding: 18px 10px; text-align: center; font-size: 13px; color: var(--text-3); }
.rd-ok { font-size: 13.5px; color: var(--g-dark); font-weight: 500; margin: 0 0 6px; line-height: 1.7; }
.rd-warn { font-size: 13.5px; color: #a93226; margin: 0 0 6px; line-height: 1.7; }
.rd-version-count { font-size: 12px; color: var(--text-3); }
.rd-guidance { border: 1px solid var(--line); padding: 10px 12px; margin-bottom: 10px; background: #fafcfb; }
.rd-guidance.latest { border-color: #cfe6d7; background: #f2f8f4; }
.rd-guidance-head { display: flex; justify-content: space-between; gap: 10px; font-size: 12px; color: var(--text-2); margin-bottom: 6px; flex-wrap: wrap; }
.rd-guidance-head strong { color: var(--g-dark); }
.rd-latest-tag { font-size: 10.5px; color: #fff; background: var(--g); padding: 1px 6px; margin-left: 6px; font-weight: 500; }
.rd-guidance-content { margin: 0; font-size: 13px; line-height: 1.8; white-space: pre-wrap; word-break: break-word; color: var(--text); }
.rd-chat-section { scroll-margin-top: 16px; }
.rd-chat-error { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 10px; padding: 9px 12px; border: 1px solid #f0cdc8; background: #fdf1ef; color: #a93226; font-size: 12.5px; line-height: 1.6; }
.rd-msg-list { height: 320px; overflow-y: auto; padding: 6px 4px; border: 1px solid var(--line); background: #fafcfb; margin-bottom: 10px; }
.rd-msg { display: flex; gap: 10px; margin: 12px 8px; }
.rd-msg.me { flex-direction: row-reverse; }
.rd-msg-avatar { width: 32px; height: 32px; flex-shrink: 0; background: var(--g); color: #fff; display: flex; align-items: center; justify-content: center; font-size: 12px; }
.rd-msg.me .rd-msg-avatar { background: var(--g-dark); }
.rd-msg-bubble { max-width: 72%; }
.rd-msg-sender { font-size: 11px; color: #94a3b8; margin-bottom: 4px; }
.rd-msg.me .rd-msg-sender { text-align: right; }
.rd-msg-content { background: #fff; border: 1px solid var(--line); padding: 8px 12px; font-size: 13.5px; line-height: 1.6; white-space: pre-wrap; word-break: break-word; }
.rd-msg.me .rd-msg-content { background: var(--g-light); border-color: #cfe6d7; }
.rd-chat-input { display: flex; gap: 10px; }
.rd-error { text-align: center; padding: 40px; }
@media (max-width: 960px) {
  .rd-grid { grid-template-columns: 1fr; }
}
</style>
