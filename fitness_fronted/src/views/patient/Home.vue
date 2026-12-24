<template>
  <div class="portal-full home-page">
    <div class="portal-inner home-shell">
      <!-- 页头 -->
      <section class="home-head">
        <div class="home-head-text">
          <span class="home-eyebrow">今日康复工作台</span>
          <h1>今天，从下一步开始</h1>
          <p>{{ todayText }} · 你好，{{ displayName }}。按优先顺序完成记录、总结和康复师协作。</p>
        </div>
        <div class="home-head-actions">
          <button type="button" class="home-btn home-btn--primary" @click="go('/patient/records')">记录今日康复</button>
          <button type="button" class="home-btn" @click="go('/patient/summary')">查看阶段总结</button>
        </div>
      </section>

      <!-- 档案提醒：仅在康复档案未完善时置顶显示 -->
      <section v-if="showProfileReminder" class="profile-reminder" aria-label="康复档案提醒">
        <span class="reminder-mark">档</span>
        <div class="reminder-main">
          <div class="reminder-title">
            <h2>完善康复档案</h2>
            <span class="home-tag home-tag--warn">待完善</span>
          </div>
          <p v-if="profileError" class="is-warn">康复档案暂未读取成功，请前往个人中心查看。</p>
          <p v-else-if="profileLoaded">
            当前档案完整度 {{ completeness.percent ?? 0 }}%（已填 {{ completeness.totalFilled ?? 0 }}/{{ completeness.totalCount ?? 9 }} 项）；
            核心必填还需完善：{{ missingCoreText }}。完善后首页提醒会自动消失，康复师也能在授权后看到档案摘要。
          </p>
          <p v-else>正在读取康复档案…</p>
        </div>
        <div class="reminder-actions">
          <button type="button" class="home-btn home-btn--primary home-btn--sm" @click="go('/patient/profile?tab=rehab')">完善康复档案</button>
          <button type="button" class="home-link" @click="go('/patient/profile?tab=rehab')">查看康复档案 →</button>
        </div>
      </section>

      <!-- 风险提醒：未处理的中高风险置顶，高风险优先；不遮挡下方正常记录入口 -->
      <section v-if="riskAlerts.length" class="risk-board" aria-label="风险提醒">
        <div class="risk-board-head">
          <div>
            <span class="home-eyebrow">风险提醒</span>
            <h2>{{ highAlerts.length ? '有高风险记录，请先按下一步处理' : '有中风险记录需要关注' }}</h2>
          </div>
          <span class="risk-board-count">高风险 {{ highAlerts.length }} · 中风险 {{ mediumAlerts.length }}</span>
        </div>

        <article v-for="a in highAlerts" :key="'high-' + a.id" class="risk-item high">
          <div class="risk-item-head">
            <span class="risk-level high">高风险</span>
            <span class="risk-item-time">{{ fmtDateTime(a.createdAt) }}</span>
          </div>
          <p class="risk-item-msg">{{ a.riskMessage || a.message }}</p>
          <p class="risk-item-sug"><em>下一步建议：</em>{{ a.suggestion }}</p>
          <p v-if="a.sourceSummary" class="risk-item-src"><em>关联记录：</em>{{ a.sourceSummary }}</p>
          <div class="risk-item-actions">
            <button v-if="a.status === 'pending'" type="button" class="home-btn home-btn--primary home-btn--sm"
              @click="openHelp(a)">一键求助</button>
            <button v-else-if="isChatting(a)" type="button" class="home-btn home-btn--sm"
              @click="goChat(a.helpRequestId)">进入在线沟通</button>
            <button v-else type="button" class="home-btn home-btn--sm"
              @click="goRequest(a)">查看求助进度</button>
            <span v-if="a.status === 'help_requested'" class="risk-status-note">已求助，等待康复师处理</span>
          </div>
        </article>

        <div v-if="mediumAlerts.length" class="risk-medium">
          <div class="risk-medium-title">中风险记录：可继续记录并观察，若加重请及时求助</div>
          <article v-for="a in mediumAlerts" :key="'medium-' + a.id" class="risk-item medium">
            <div class="risk-item-head">
              <span class="risk-level medium">中风险</span>
              <span class="risk-item-time">{{ fmtDateTime(a.createdAt) }}</span>
              <span v-if="a.sourceSummary" class="risk-item-src-inline">{{ a.sourceSummary }}</span>
            </div>
            <p class="risk-item-msg">{{ a.riskMessage || a.message }}</p>
            <div class="risk-item-actions">
              <button v-if="a.status === 'pending'" type="button" class="home-btn home-btn--sm"
                @click="openHelp(a)">一键求助</button>
              <button v-else-if="isChatting(a)" type="button" class="home-btn home-btn--sm"
                @click="goChat(a.helpRequestId)">进入在线沟通</button>
              <button v-else type="button" class="home-btn home-btn--sm"
                @click="goRequest(a)">查看求助进度</button>
              <span v-if="a.status === 'help_requested'" class="risk-status-note">已求助</span>
            </div>
          </article>
        </div>

        <p class="risk-boundary">
          高风险建议先暂停训练并联系康复师；若症状持续或加重，请及时就医。以上为基于记录规则的提示，不构成医学诊断或处方。
        </p>
      </section>

      <!-- 优先任务 -->
      <section class="task-grid" aria-label="今日优先事项">
        <!-- 今日记录 -->
        <article class="task-card">
          <div class="task-head">
            <span class="task-step">01</span>
            <span class="task-label">今日记录</span>
            <span class="task-status" :class="todayStatus.cls">{{ todayStatus.text }}</span>
          </div>
          <p v-if="recordsError" class="task-desc is-warn">今日记录暂未读取成功，请稍后重试。</p>
          <template v-else-if="recordsLoaded">
            <p v-if="todayTotal > 0" class="task-desc">
              运动 {{ todayExercises.length }} 条 · 不适 {{ todayDiscomforts.length }} 条。
            </p>
            <p v-else class="task-desc">今天还没有康复记录。记录运动或不适情况，方便后续总结和康复师评估。</p>
            <ul v-if="todayItems.length" class="today-list">
              <li v-for="item in todayItems" :key="item.key">
                <i class="today-dot" :class="item.type"></i>
                <span class="today-item-text">{{ item.label }}</span>
              </li>
            </ul>
          </template>
          <p v-else class="task-desc">正在读取今日记录…</p>
          <button type="button" class="task-link" @click="go('/patient/records')">
            {{ todayTotal > 0 ? '查看或补充今日记录' : '记录今日康复' }} →
          </button>
        </article>

        <!-- 阶段总结 -->
        <article class="task-card">
          <div class="task-head">
            <span class="task-step">02</span>
            <span class="task-label">阶段总结</span>
            <span class="task-status" :class="summaryStatus.cls">{{ summaryStatus.text }}</span>
          </div>
          <p v-if="summariesError" class="task-desc is-warn">阶段总结暂未读取成功，请稍后重试。</p>
          <template v-else-if="summariesLoaded">
            <template v-if="latestSummary">
              <p class="task-desc">
                最近一份周期：{{ fmtDate(latestSummary.periodStart) }} 至 {{ fmtDate(latestSummary.periodEnd) }}<span v-if="latestSummary.periodDays">（近 {{ latestSummary.periodDays }} 天）</span>
              </p>
              <p class="task-meta">生成于 {{ fmtDateTime(latestSummary.createdAt) }}</p>
            </template>
            <p v-else class="task-desc">还没有阶段总结。进入阶段总结页，可选择近 7 / 14 / 30 天生成总结。</p>
          </template>
          <p v-else class="task-desc">正在读取阶段总结…</p>
          <button type="button" class="task-link" @click="go('/patient/summary')">查看阶段总结 →</button>
        </article>

        <!-- 康复师服务 -->
        <article class="task-card">
          <div class="task-head">
            <span class="task-step">03</span>
            <span class="task-label">康复师服务</span>
            <span class="task-status" :class="serviceStatus.cls">{{ serviceStatus.text }}</span>
          </div>
          <p v-if="requestsError" class="task-desc is-warn">求助进度暂未读取成功，可进入“我的求助”重试。</p>
          <template v-else-if="requestsLoaded">
            <div v-if="servingRequests.length" class="ongoing-list">
              <div v-for="r in servingRequests" :key="r.id" class="ongoing-row">
                <div class="ongoing-text">
                  <strong>
                    {{ r.therapistName || '康复师' }}
                    <span class="ongoing-badge">{{ r.statusText || '服务中' }}</span>
                  </strong>
                  <small>{{ r.description || '已受理的求助申请' }}</small>
                </div>
                <button type="button" class="mini-btn" @click="goChat(r.id)">进入沟通</button>
              </div>
            </div>
            <p v-else-if="pendingRequests.length" class="task-desc">
              有 {{ pendingRequests.length }} 条求助申请等待康复师受理，受理后可进入在线沟通。
            </p>
            <p v-else class="task-desc">暂无进行中的求助申请。可先寻找康复师并提交求助。</p>
          </template>
          <p v-else class="task-desc">正在读取求助进度…</p>

          <div class="task-actions">
            <button type="button" class="task-link" @click="go('/patient/therapists')">找康复师 →</button>
            <button type="button" class="task-link" @click="go('/patient/requests')">我的求助 →</button>
          </div>

          <div class="chat-entry">
            <div class="chat-entry-info">
              <strong>
                在线沟通
                <span v-if="chatUnread > 0" class="chat-unread-badge">{{ chatUnread > 99 ? '99+' : chatUnread }} 条未读</span>
              </strong>
              <span v-if="chatError">会话列表暂未读取成功，可进入在线沟通重试。</span>
              <span v-else-if="chatLoaded && chatSessions.length">
                {{ activeChatCount ? `${activeChatCount} 个会话进行中` : `共 ${chatSessions.length} 个历史会话（只读）` }}
              </span>
              <span v-else-if="chatLoaded">暂无会话，康复师受理求助后可在线沟通。</span>
              <span v-else>正在读取会话…</span>
            </div>
            <button type="button" class="chat-entry-btn" @click="go('/patient/chat')">
              进入在线沟通<span v-if="chatUnread > 0" class="btn-badge">{{ chatUnread > 99 ? '99+' : chatUnread }}</span> →
            </button>
          </div>
        </article>
      </section>

      <!-- 知识与康复师 -->
      <section class="home-bottom">
        <article class="info-card">
          <div class="info-head">
            <div>
              <span class="info-kicker">康复知识</span>
              <h2>知识库</h2>
            </div>
            <button type="button" class="home-link" @click="go('/patient/knowledge')">查看全部 →</button>
          </div>
          <p v-if="homeError" class="info-empty is-warn">康复知识暂未读取成功，请稍后重试。</p>
          <p v-else-if="!homeLoaded" class="info-empty">正在读取康复知识…</p>
          <template v-else>
            <p v-if="knowledgeHint" class="info-empty knowledge-hint">{{ knowledgeHint }}</p>
            <div v-if="knowledge.length" class="knowledge-list">
              <button v-for="d in knowledge.slice(0, 3)" :key="d.id" type="button" class="knowledge-row"
                @click="go('/patient/knowledge/' + d.id)">
                <span class="knowledge-top">
                  <span class="knowledge-title">{{ d.title }}</span>
                  <span v-if="d.recommended" class="knowledge-rec-badge">为您推荐</span>
                </span>
                <span class="knowledge-meta">{{ d.category || '康复知识' }}{{ d.bodyPartText ? ' · ' + d.bodyPartText : '' }} · {{ fmtDate(d.updatedAt) }}</span>
                <span v-if="d.recommended && d.recommendReason" class="knowledge-reason">{{ d.recommendReason }}</span>
              </button>
            </div>
            <p v-else class="info-empty">暂无康复知识文档</p>
          </template>
        </article>

        <div class="bottom-col">
          <article class="info-card">
            <div class="info-head">
              <div>
                <span class="info-kicker">AI咨询</span>
                <h2>AI 咨询</h2>
              </div>
              <span class="home-tag home-tag--muted">演示模式</span>
            </div>
            <p class="info-desc">
              真实 RAG 问答服务尚未接入，当前页面内容仅用于界面预览，不能替代康复师或医生的专业意见。
            </p>
            <div class="info-actions">
              <button type="button" class="home-btn home-btn--primary" @click="go('/patient/ai')">进入 AI 咨询（演示） →</button>
              <button type="button" class="home-btn" @click="go('/patient/knowledge')">先看康复知识</button>
            </div>
          </article>

          <article class="info-card">
            <div class="info-head">
              <div>
                <span class="info-kicker">康复师服务</span>
                <h2>康复师列表</h2>
              </div>
              <button type="button" class="home-link" @click="go('/patient/therapists')">查看全部 →</button>
            </div>
            <p v-if="homeError" class="info-empty is-warn">康复师列表暂未读取成功，请稍后重试。</p>
            <p v-else-if="!homeLoaded" class="info-empty">正在读取康复师列表…</p>
            <div v-else-if="therapists.length" class="therapist-list">
              <div v-for="t in therapists.slice(0, 3)" :key="t.id" class="therapist-row">
                <div class="therapist-info">
                  <strong>{{ t.name || '康复师' }}</strong>
                  <small>{{ t.title || '康复师' }}{{ t.specialty ? ' · ' + t.specialty : '' }}</small>
                </div>
                <button type="button" class="home-link" @click="go('/patient/therapists/' + t.id)">查看 →</button>
              </div>
            </div>
            <p v-else class="info-empty">暂无可预约的康复师</p>
          </article>
        </div>
      </section>
    </div>

    <RiskHelpDialog v-model="helpVisible" :alert-id="helpAlertId" @submitted="onHelpSubmitted" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../../store/user'
import {
  getPatientHome,
  getPatientProfile,
  getPatientRecords,
  getPatientSummaries,
  getPatientRequests,
  getPatientChatSessions,
  getPatientChatUnread
} from '../../api/patient'
import { fmtDate, fmtDateTime, todayStr } from '../../utils/format'
import RiskHelpDialog from '../../components/RiskHelpDialog.vue'

const router = useRouter()
const store = useUserStore()

const today = todayStr()
const now = new Date()
const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
const todayText = `${now.getFullYear()}年${now.getMonth() + 1}月${now.getDate()}日 ${weekdays[now.getDay()]}`

const homeLoaded = ref(false)
const homeError = ref(false)
const therapists = ref([])
const knowledge = ref([])

const riskAlerts = ref([])
const helpVisible = ref(false)
const helpAlertId = ref(null)

const highAlerts = computed(() => riskAlerts.value.filter(a => a.riskLevel === 'high'))
const mediumAlerts = computed(() => riskAlerts.value.filter(a => a.riskLevel === 'medium'))

const profile = ref(null)
const profileLoaded = ref(false)
const profileError = ref(false)

const records = ref({ exercise: [], discomfort: [] })
const recordsLoaded = ref(false)
const recordsError = ref(false)

const summaries = ref([])
const summariesLoaded = ref(false)
const summariesError = ref(false)

const requests = ref([])
const requestsLoaded = ref(false)
const requestsError = ref(false)

const chatSessions = ref([])
const chatLoaded = ref(false)
const chatError = ref(false)
const chatUnread = ref(0)

const displayName = computed(() => store.realName || profile.value?.realName || '患者')

const completeness = computed(() => profile.value?.completeness || {})
const profileCompleted = computed(() => !!profile.value?.profileCompleted)
const missingCoreText = computed(() => {
  const list = completeness.value.missingCore || []
  return list.length ? list.join('、') : '核心必填项'
})
// 档案未完善（或仍在读取/读取失败）时置顶提醒；完善后提醒消失
const showProfileReminder = computed(() => {
  if (profileError.value) return true
  if (!profileLoaded.value) return true
  return !profileCompleted.value
})
// 知识相关提示：仅依据真实档案信息展示，不虚构推荐结果
const knowledgeHint = computed(() => {
  const p = profile.value
  if (!p || !p.rehabSummary) return ''
  return `当前康复档案：${p.rehabSummary}。知识库将优先展示与档案部位、损伤类型和康复阶段相关的知识，并说明推荐依据。`
})

const todayExercises = computed(() =>
  (records.value.exercise || []).filter(r => fmtDate(r.exerciseDate) === today)
)
const todayDiscomforts = computed(() =>
  (records.value.discomfort || []).filter(r => fmtDate(r.occurTime) === today)
)
const todayTotal = computed(() => todayExercises.value.length + todayDiscomforts.value.length)
const todayItems = computed(() => [
  ...todayExercises.value.map(r => {
    const intensity = r.intensityText || r.intensity
    return {
      key: 'exercise-' + r.id,
      type: 'exercise',
      label: `${r.exerciseType || '运动'} · ${r.duration ?? 0} 分钟${intensity ? ' · ' + intensity : ''}`
    }
  }),
  ...todayDiscomforts.value.map(r => {
    const part = r.bodyPartText || r.bodyPart || '不适'
    const extra = [r.severityText, r.description].filter(Boolean).join(' · ')
    return {
      key: 'discomfort-' + r.id,
      type: 'discomfort',
      label: extra ? `${part} · ${extra}` : part
    }
  })
].slice(0, 3))

const latestSummary = computed(() => summaries.value[0] || null)
const servingRequests = computed(() =>
  requests.value.filter(r => r.status === 'serving')
)
const pendingRequests = computed(() => requests.value.filter(r => r.status === 'pending'))
const activeChatCount = computed(() => chatSessions.value.filter(s => !s.readOnly).length)

const todayStatus = computed(() => {
  if (recordsError.value) return { text: '读取失败', cls: 'is-error' }
  if (!recordsLoaded.value) return { text: '读取中', cls: 'is-neutral' }
  if (todayTotal.value > 0) return { text: `已记录 ${todayTotal.value} 条`, cls: 'is-ok' }
  return { text: '今日待记录', cls: 'is-todo' }
})

const summaryStatus = computed(() => {
  if (summariesError.value) return { text: '读取失败', cls: 'is-error' }
  if (!summariesLoaded.value) return { text: '读取中', cls: 'is-neutral' }
  if (summaries.value.length > 0) return { text: `已有 ${summaries.value.length} 份`, cls: 'is-ok' }
  return { text: '暂无总结', cls: 'is-neutral' }
})

const serviceStatus = computed(() => {
  if (requestsError.value) return { text: '读取失败', cls: 'is-error' }
  if (!requestsLoaded.value) return { text: '读取中', cls: 'is-neutral' }
  if (servingRequests.value.length > 0) return { text: `${servingRequests.value.length} 个服务中`, cls: 'is-ok' }
  if (pendingRequests.value.length > 0) return { text: `${pendingRequests.value.length} 条待处理`, cls: 'is-todo' }
  return { text: '暂无进行中', cls: 'is-neutral' }
})

function go(path) {
  router.push(path)
}

// 模块6修复：求助相关入口统一进入求助详情（详情内嵌在线沟通与处理结果）
function goChat(requestId) {
  if (requestId) {
    router.push(`/patient/requests/${requestId}`)
  } else {
    router.push('/patient/requests')
  }
}

// 风险卡上的求助申请跳转：已关联申请则进入对应求助详情，否则进入求助列表
function goRequest(alert) {
  if (alert && alert.helpRequestId) {
    router.push(`/patient/requests/${alert.helpRequestId}`)
  } else {
    router.push('/patient/requests')
  }
}

async function loadHomeData() {
  try {
    const data = await getPatientHome()
    therapists.value = data?.therapists || []
    knowledge.value = data?.knowledge || []
    riskAlerts.value = data?.riskAlerts || []
    homeLoaded.value = true
  } catch (e) {
    homeError.value = true
  }
}

function openHelp(alert) {
  helpAlertId.value = alert.id
  helpVisible.value = true
}

/** 求助已受理（服务中）时可直接进入在线沟通，否则去“我的求助”看进度 */
function isChatting(alert) {
  return alert.helpRequestId && alert.helpRequestStatus === 'serving'
}

async function onHelpSubmitted() {
  await Promise.all([loadHomeData(), loadRequests()])
}

async function loadProfile() {
  try {
    profile.value = await getPatientProfile()
    profileLoaded.value = true
  } catch (e) {
    profileError.value = true
  }
}

async function loadRecords() {
  try {
    const data = await getPatientRecords({ startDate: today, endDate: today, page: 1, size: 100 })
    records.value = {
      exercise: data?.exercise || [],
      discomfort: data?.discomfort || []
    }
    recordsLoaded.value = true
  } catch (e) {
    recordsError.value = true
  }
}

async function loadSummaries() {
  try {
    summaries.value = (await getPatientSummaries()) || []
    summariesLoaded.value = true
  } catch (e) {
    summariesError.value = true
  }
}

async function loadRequests() {
  try {
    requests.value = (await getPatientRequests()) || []
    requestsLoaded.value = true
  } catch (e) {
    requestsError.value = true
  }
}

async function loadChatSessions() {
  try {
    chatSessions.value = (await getPatientChatSessions()) || []
    chatLoaded.value = true
  } catch (e) {
    chatError.value = true
  }
  try {
    const unread = await getPatientChatUnread()
    chatUnread.value = Number(unread?.unreadCount || 0)
  } catch (e) {
    // 未读数读取失败不影响首页
  }
}

onMounted(() => {
  Promise.all([
    loadHomeData(),
    loadProfile(),
    loadRecords(),
    loadSummaries(),
    loadRequests(),
    loadChatSessions()
  ])
})
</script>

<style scoped>
.home-page {
  background: transparent;
}

.home-shell {
  display: flex;
  flex-direction: column;
  gap: 18px;
  min-width: 0;
}

.home-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}

.home-eyebrow {
  display: inline-block;
  margin-bottom: 8px;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 1px;
  color: var(--g-dark);
}

.home-head h1 {
  font-size: 28px;
  line-height: 1.35;
  font-weight: 600;
  color: var(--text);
}

.home-head p {
  margin-top: 8px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--text-2);
}

.home-head-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.home-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 40px;
  padding: 0 18px;
  border: 1px solid var(--line);
  border-radius: 4px;
  background: #fff;
  color: var(--text);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  white-space: nowrap;
}

.home-btn:hover {
  border-color: var(--g);
  color: var(--g-dark);
}

.home-btn--primary {
  background: var(--g);
  border-color: var(--g);
  color: #fff;
}

.home-btn--primary:hover {
  background: var(--g-dark);
  border-color: var(--g-dark);
  color: #fff;
}

.home-btn--sm {
  min-height: 36px;
  padding: 0 14px;
  font-size: 12px;
}

.home-btn:focus-visible,
.home-link:focus-visible,
.task-link:focus-visible,
.mini-btn:focus-visible,
.chat-entry-btn:focus-visible,
.knowledge-row:focus-visible {
  outline: 2px solid var(--g-dark);
  outline-offset: 2px;
}

.home-link {
  min-height: 32px;
  padding: 0;
  border: 0;
  background: none;
  color: var(--g-dark);
  font-family: inherit;
  font-size: 12.5px;
  cursor: pointer;
  white-space: nowrap;
}

.home-link:hover {
  color: var(--g);
}

.home-tag {
  display: inline-flex;
  align-items: center;
  padding: 2px 8px;
  border: 1px solid transparent;
  border-radius: 2px;
  font-size: 11px;
  line-height: 1.5;
  white-space: nowrap;
}

.home-tag--warn {
  color: #a66a00;
  background: #fff7e6;
  border-color: #f0d39a;
}

.home-tag--muted {
  color: var(--text-2);
  background: #f5f7f6;
  border-color: var(--line);
}

.profile-reminder {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  padding: 16px 18px;
  background: #f2faf5;
  border: 1px solid #cfe6d7;
  border-radius: 6px;
}

.reminder-mark {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--g);
  color: #fff;
  border-radius: 4px;
  font-size: 15px;
  font-weight: 600;
}

.reminder-main {
  flex: 1;
  min-width: 220px;
}

.reminder-title {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.reminder-title h2 {
  font-size: 15px;
  font-weight: 600;
  color: var(--text);
}

.reminder-main p {
  margin-top: 5px;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-2);
  word-break: break-word;
}

.reminder-main p.is-warn {
  color: #a93226;
}

.reminder-actions {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.risk-board {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px 18px;
  background: #fff;
  border: 1px solid #f0cdc8;
  border-left: 4px solid #c0392b;
  border-radius: 6px;
}

.risk-board-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.risk-board-head h2 {
  font-size: 17px;
  font-weight: 600;
  color: var(--text);
}

.risk-board-count {
  font-size: 12px;
  color: #a93226;
}

.risk-item {
  padding: 12px 14px;
  border: 1px solid var(--line);
  border-radius: 4px;
  background: #fff;
}

.risk-item.high {
  background: #fdf3f1;
  border-color: #f0cdc8;
}

.risk-item.medium {
  background: #fffaf0;
  border-color: #f0d9b5;
}

.risk-item-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.risk-level {
  padding: 1px 8px;
  font-size: 11px;
  font-weight: 600;
  border: 1px solid transparent;
  white-space: nowrap;
}

.risk-level.high {
  color: #a93226;
  background: #fbe4e0;
  border-color: #e9b3ac;
}

.risk-level.medium {
  color: #a66a00;
  background: #fff1d6;
  border-color: #f0d39a;
}

.risk-item-time {
  font-size: 11.5px;
  color: var(--text-3);
}

.risk-item-src-inline {
  min-width: 0;
  max-width: 100%;
  overflow: hidden;
  font-size: 11.5px;
  color: var(--text-2);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.risk-item-msg {
  margin-top: 6px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--text);
  word-break: break-word;
}

.risk-item-sug,
.risk-item-src {
  margin-top: 4px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--text-2);
  word-break: break-word;
}

.risk-item-sug em,
.risk-item-src em {
  font-style: normal;
  color: var(--text-3);
}

.risk-item-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-top: 10px;
}

.risk-status-note {
  font-size: 12px;
  color: #a93226;
}

.risk-medium {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.risk-medium-title {
  font-size: 12.5px;
  font-weight: 600;
  color: #a66a00;
}

.risk-boundary {
  padding-top: 10px;
  border-top: 1px dashed #f0cdc8;
  font-size: 11.5px;
  line-height: 1.7;
  color: var(--text-3);
}

.task-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  align-items: stretch;
}

.task-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
  padding: 18px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 6px;
}

.task-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  min-width: 0;
}

.task-step {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  flex-shrink: 0;
  background: var(--g-light);
  color: var(--g-dark);
  border-radius: 2px;
  font-size: 12px;
  font-weight: 600;
}

.task-label {
  font-size: 15px;
  font-weight: 600;
  color: var(--text);
}

.task-status {
  margin-left: auto;
  padding: 2px 8px;
  border: 1px solid transparent;
  border-radius: 2px;
  font-size: 11px;
  white-space: nowrap;
}

.task-status.is-ok {
  color: var(--g-dark);
  background: var(--g-light);
  border-color: #cfe6d7;
}

.task-status.is-todo {
  color: #a66a00;
  background: #fff7e6;
  border-color: #f0d39a;
}

.task-status.is-neutral {
  color: var(--text-2);
  background: #f5f7f6;
  border-color: var(--line);
}

.task-status.is-error {
  color: #a93226;
  background: #fdf1ef;
  border-color: #f0cdc8;
}

.task-desc {
  font-size: 13px;
  line-height: 1.75;
  color: var(--text-2);
  word-break: break-word;
}

.task-desc.is-warn {
  color: #a93226;
}

.task-meta {
  margin-top: -6px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-3);
}

.today-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.today-list li {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  min-width: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-2);
}

.today-dot {
  width: 6px;
  height: 6px;
  margin-top: 6px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--g);
}

.today-dot.discomfort {
  background: #d98a2b;
}

.today-item-text {
  min-width: 0;
  word-break: break-word;
}

.task-card > .task-link {
  margin-top: auto;
}

.task-link {
  align-self: flex-start;
  min-height: 36px;
  padding: 0;
  border: 0;
  background: none;
  color: var(--g-dark);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  text-align: left;
  cursor: pointer;
}

.task-link:hover {
  color: var(--g);
}

.task-actions {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
  margin-top: auto;
}

.ongoing-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.ongoing-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  background: #f7faf8;
  border: 1px solid var(--line);
  border-radius: 4px;
}

.ongoing-text {
  min-width: 0;
}

.ongoing-text strong {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  font-size: 13px;
  color: var(--text);
}

.ongoing-text small {
  display: -webkit-box;
  margin-top: 4px;
  overflow: hidden;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-2);
  word-break: break-word;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.ongoing-badge {
  padding: 1px 6px;
  border: 1px solid #cfe6d7;
  border-radius: 2px;
  background: var(--g-light);
  color: var(--g-dark);
  font-size: 10px;
  font-weight: 400;
  white-space: nowrap;
}

.mini-btn {
  flex-shrink: 0;
  min-height: 34px;
  padding: 0 12px;
  border: 1px solid var(--g);
  border-radius: 3px;
  background: var(--g);
  color: #fff;
  font-family: inherit;
  font-size: 12px;
  cursor: pointer;
  white-space: nowrap;
}

.mini-btn:hover {
  background: var(--g-dark);
  border-color: var(--g-dark);
}

.chat-entry {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 14px;
  background: #f7faf8;
  border: 1px solid var(--line);
  border-left: 3px solid var(--g);
  border-radius: 4px;
}

.chat-entry-info {
  flex: 1;
  min-width: 180px;
}

.chat-unread-badge {
  display: inline-block;
  margin-left: 6px;
  padding: 1px 7px;
  border-radius: 9px;
  background: #d9534f;
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  vertical-align: middle;
}

.chat-unread-badge,
.btn-badge {
  line-height: 16px;
}

.btn-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  margin: 0 4px;
  border-radius: 8px;
  background: #fff;
  color: #d9534f;
  font-size: 10px;
  font-weight: 700;
}

.chat-entry-info strong {
  display: block;
  font-size: 13px;
  color: var(--text);
}

.chat-entry-info span {
  display: block;
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-2);
  word-break: break-word;
}

.chat-entry-btn {
  flex-shrink: 0;
  min-height: 38px;
  padding: 0 13px;
  border: 1px solid var(--g);
  border-radius: 3px;
  background: #fff;
  color: var(--g-dark);
  font-family: inherit;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
}

.chat-entry-btn:hover {
  background: var(--g-light);
}

.home-bottom {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.bottom-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.info-card {
  min-width: 0;
  padding: 18px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 6px;
}

.info-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.info-kicker {
  display: block;
  margin-bottom: 3px;
  font-size: 11px;
  color: var(--text-3);
}

.info-head h2 {
  font-size: 16px;
  font-weight: 600;
  color: var(--text);
}

.knowledge-list {
  display: flex;
  flex-direction: column;
}

.knowledge-row {
  display: flex;
  flex-direction: column;
  gap: 5px;
  width: 100%;
  padding: 12px 0;
  border: 0;
  border-top: 1px solid var(--line);
  background: none;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}

.knowledge-row:first-child {
  padding-top: 0;
  border-top: 0;
}

.knowledge-row:last-child {
  padding-bottom: 0;
}

.knowledge-row:hover .knowledge-title {
  color: var(--g-dark);
}

.knowledge-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.knowledge-title {
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.6;
  color: var(--text);
  word-break: break-word;
}

.knowledge-rec-badge {
  flex-shrink: 0;
  padding: 1px 7px;
  background: var(--g);
  border-radius: 3px;
  font-size: 10.5px;
  line-height: 1.7;
  color: #fff;
}

.knowledge-meta {
  font-size: 12px;
  color: var(--text-3);
}

.knowledge-reason {
  font-size: 11.5px;
  line-height: 1.65;
  color: var(--text-2);
  word-break: break-word;
}

.knowledge-hint {
  margin: -4px 0 10px;
  padding: 8px 10px;
  background: #f4faf6;
  border: 1px solid #d9eee2;
  border-radius: 4px;
  color: var(--text-2);
}

.info-empty {
  padding: 8px 0 2px;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-3);
}

.info-empty.is-warn {
  color: #a93226;
}

.info-desc {
  font-size: 12.5px;
  line-height: 1.75;
  color: var(--text-2);
  word-break: break-word;
}

.info-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 14px;
}

.therapist-list {
  display: flex;
  flex-direction: column;
}

.therapist-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 11px 0;
  border-top: 1px solid var(--line);
}

.therapist-row:first-child {
  padding-top: 0;
  border-top: 0;
}

.therapist-row:last-child {
  padding-bottom: 0;
}

.therapist-info {
  min-width: 0;
}

.therapist-info strong {
  display: block;
  font-size: 13.5px;
  color: var(--text);
}

.therapist-info small {
  display: block;
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--text-2);
  word-break: break-word;
}

@media (max-width: 1000px) {
  .task-grid,
  .home-bottom {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 600px) {
  .home-shell {
    gap: 14px;
  }

  .home-head h1 {
    font-size: 23px;
  }

  .home-head-actions {
    width: 100%;
  }

  .home-head-actions .home-btn {
    flex: 1;
  }

  .profile-reminder {
    align-items: flex-start;
    padding: 14px;
  }

  .reminder-main {
    flex: 1 1 calc(100% - 52px);
    min-width: 0;
  }

  .reminder-actions {
    width: 100%;
    padding-left: 52px;
  }

  .reminder-actions .home-btn,
  .reminder-actions .home-link {
    flex: 1;
    justify-content: center;
  }

  .task-card,
  .info-card {
    padding: 15px;
  }

  .home-btn,
  .home-link,
  .task-link,
  .mini-btn,
  .chat-entry-btn {
    min-height: 44px;
  }

  .home-link,
  .task-link {
    display: inline-flex;
    align-items: center;
  }

  .chat-entry {
    align-items: stretch;
  }

  .chat-entry-btn {
    width: 100%;
  }

  .ongoing-row {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .mini-btn {
    width: 100%;
  }

  .info-actions .home-btn {
    flex: 1 1 100%;
  }
}
</style>
