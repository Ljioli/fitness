<template>
  <div>
    <div class="page-title">在线沟通（康复师端）</div>
    <el-alert type="info" :closable="false" style="margin-bottom:16px"
      :title="sessions.length === 0
        ? '受理患者求助申请后，会话将显示在此处。'
        : '与患者端共用同一套聊天业务。仅受理后的服务关系可发送消息；服务完成后转为只读。'" />
    <el-row :gutter="16">
      <el-col :span="7">
        <div class="page-card session-panel">
          <div class="panel-title">
            会话列表 <span class="count">{{ sessions.length }}</span>
            <el-button link type="primary" size="small" class="refresh-btn" :loading="loadingSessions" @click="retrySessions">刷新</el-button>
          </div>
          <div v-if="sessionLoadError" class="session-error">
            <span>{{ sessionLoadError }}</span>
            <el-button size="small" @click="retrySessions">重试</el-button>
          </div>
          <div v-loading="loadingSessions" class="session-list">
            <div v-for="s in sessions" :key="s.requestId" class="session-item" :class="{ active: current && current.requestId === s.requestId }" @click="selectSession(s)">
              <div class="session-name">
                {{ s.peerName }}
                <el-tag size="small" :type="s.readOnly ? 'info' : 'success'">{{ s.readOnly ? '已结束' : '服务中' }}</el-tag>
                <span v-if="s.unreadCount > 0" class="unread-badge">{{ s.unreadCount > 99 ? '99+' : s.unreadCount }}</span>
              </div>
              <div class="session-preview">{{ s.lastMessage || '暂无消息' }}</div>
              <div class="session-time">{{ fmtDateTime(s.lastTime) }}</div>
            </div>
            <div v-if="!loadingSessions && !sessionLoadError && sessions.length === 0" class="session-empty">暂无会话</div>
            <div v-if="!loadingSessions && sessionLoadError && sessions.length === 0" class="session-empty">会话列表加载失败，请点击上方“重试”</div>
          </div>
        </div>
      </el-col>
      <el-col :span="17">
        <div class="page-card chat-card">
          <template v-if="current">
            <div class="chat-header">
              <span>与 {{ current.peerName }} 的沟通</span>
              <span class="chat-header-actions">
                <el-tag size="small" :type="readOnly ? 'info' : 'success'">{{ readOnly ? '会话已结束（只读）' : '服务中' }}</el-tag>
                <el-button size="small" link type="primary" @click="$router.push({ path: '/therapist/requests', query: { requestId: current.requestId } })">查看申请详情</el-button>
              </span>
            </div>
            <div v-if="chatError" class="chat-error">
              <span>{{ chatError }}</span>
              <el-button size="small" @click="retryMessages">重试</el-button>
            </div>
            <div ref="msgBox" class="msg-list">
              <div v-if="messages.length === 0 && !chatError" class="msg-empty">暂无消息，发送第一条消息开始沟通吧</div>
              <div v-else-if="messages.length === 0 && chatError" class="msg-empty">消息暂未加载成功，请点击上方“重试”</div>
              <div class="msg" v-for="m in messages" :key="m.id" :class="m.senderRole === 'therapist' ? 'me' : 'peer'">
                <div class="avatar">{{ (m.senderName || '用').slice(0,1) }}</div>
                <div class="bubble">
                  <div class="sender">{{ m.senderName }} · {{ fmtDateTime(m.createdAt) }}</div>
                  <div class="content">{{ m.content }}</div>
                </div>
              </div>
            </div>
            <div class="input-area">
              <el-input v-model="input" :disabled="!canSend" :placeholder="canSend ? '输入回复，按 Enter 发送…' : (readOnly ? '服务已完成，当前会话为只读，无法发送消息' : '仅服务中的申请可以发送消息')" maxlength="1000" @keyup.enter="send" />
              <el-button type="primary" :disabled="!canSend" :loading="sending" @click="send">发送</el-button>
            </div>
          </template>
          <div v-else class="chat-empty">请选择左侧会话查看消息</div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getTherapistChatSessions, getTherapistChatMessages, sendTherapistChatMessage } from '../../api/therapist'
import { fmtDateTime } from '../../utils/format'

const route = useRoute()
const loadingSessions = ref(true)
const sessionLoadError = ref('')
const sending = ref(false)
const sessions = ref([])
const current = ref(null)
const messages = ref([])
const readOnly = ref(false)
const canSend = ref(false)
const chatError = ref('')
const input = ref('')
const msgBox = ref(null)
let timer = null
let loading = false
let loadingMessages = false
let loadedRequestId = null

function notifyUnread() {
  window.dispatchEvent(new CustomEvent('chat-unread-refresh'))
}

function scrollBottom() {
  nextTick(() => {
    if (msgBox.value) msgBox.value.scrollTop = msgBox.value.scrollHeight
  })
}

async function loadSessions(keepCurrent = false) {
  if (loading) return
  loading = true
  if (!keepCurrent) loadingSessions.value = true
  try {
    const data = await getTherapistChatSessions()
    sessions.value = Array.isArray(data) ? data : []
    sessionLoadError.value = ''
    if (current.value) {
      const updated = sessions.value.find(s => s.requestId === current.value.requestId)
      if (updated) current.value = updated
    }
  } catch (e) {
    // 保留已有会话列表，展示明确错误与重试入口
    sessionLoadError.value = e?.message ? `会话列表加载失败：${e.message}` : '会话列表加载失败，请检查网络后重试。'
  } finally {
    loading = false
    loadingSessions.value = false
  }
}

async function retrySessions() {
  await loadSessions(false)
}

async function loadMessages(session, silent = false) {
  if (!session || !session.requestId || loadingMessages) return
  const targetId = session.requestId
  loadingMessages = true
  try {
    const data = await getTherapistChatMessages(targetId)
    if (!current.value || current.value.requestId !== targetId) return
    chatError.value = ''
    const next = Array.isArray(data?.messages) ? data.messages : []
    const prev = messages.value
    const changed = next.length !== prev.length
      || (next.length > 0 && (!prev.length || next[next.length - 1]?.id !== prev[prev.length - 1]?.id))
    if (changed || loadedRequestId !== targetId) {
      messages.value = next
      loadedRequestId = targetId
      if (!silent || next.length > prev.length) scrollBottom()
    }
    readOnly.value = !!data?.readOnly
    canSend.value = !!data?.canSend
    if (current.value) current.value.unreadCount = 0
    notifyUnread()
  } catch (e) {
    // 加载失败不清空已有消息，展示明确错误与重试按钮
    if (!current.value || current.value.requestId !== targetId) return
    chatError.value = e?.message ? `聊天消息加载失败：${e.message}` : '聊天消息加载失败，请检查网络后重试。'
    if (loadedRequestId !== targetId) {
      messages.value = []
      canSend.value = false
    }
  } finally {
    loadingMessages = false
  }
}

async function retryMessages() {
  if (!current.value) return
  await loadMessages(current.value, false)
}

async function selectSession(s) {
  current.value = s
  chatError.value = ''
  if (loadedRequestId !== s.requestId) {
    // 切换到新会话时先载入新会话消息；失败时由错误提示+重试承接，不显示“暂无消息”
    messages.value = []
    canSend.value = false
    readOnly.value = !!s.readOnly
  }
  await loadMessages(s, false)
}

async function send() {
  if (!current.value || !canSend.value || sending.value) return
  const text = input.value.trim()
  if (!text) return ElMessage.warning('请输入消息内容')
  if (text.length > 1000) return ElMessage.warning('消息内容不能超过1000字')
  sending.value = true
  try {
    const msg = await sendTherapistChatMessage(current.value.requestId, text)
    messages.value.push(msg)
    input.value = ''
    chatError.value = ''
    scrollBottom()
    loadSessions(true)
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    sending.value = false
  }
}

onMounted(async () => {
  await loadSessions(false)
  if (sessions.value.length === 0) return
  const wanted = Number(route.query.requestId || 0)
  const target = sessions.value.find(s => s.requestId === wanted) || sessions.value[0]
  await selectSession(target)
  timer = setInterval(async () => {
    if (!current.value || sending.value) return
    await loadSessions(true)
    if (current.value?.readOnly) {
      readOnly.value = true
      canSend.value = false
      return
    }
    // 仅在服务中且当前无未处理加载错误时轮询消息；保留输入内容与已有消息
    if (chatError.value || !canSend.value) return
    await loadMessages(current.value, true)
  }, 5000)
})
onUnmounted(() => { if (timer) clearInterval(timer) })
</script>

<style scoped>
.session-panel { padding: 0; }
.panel-title { padding: 14px 16px; font-size: 15px; font-weight: 600; border-bottom: 1px solid var(--line); display: flex; align-items: center; gap: 6px; }
.count { font-size: 12px; color: var(--text-3); font-weight: 400; margin-left: 4px; }
.refresh-btn { margin-left: auto; }
.session-list { padding: 8px; max-height: 560px; overflow-y: auto; }
.session-item { padding: 12px; border-radius: 6px; cursor: pointer; margin-bottom: 4px; }
.session-item:hover { background: #f7faf8; }
.session-item.active { background: var(--g-light); }
.session-name { font-size: 14px; font-weight: 600; display: flex; align-items: center; gap: 8px; }
.unread-badge { margin-left: auto; min-width: 18px; height: 18px; padding: 0 5px; border-radius: 9px; background: #d9534f; color: #fff; font-size: 11px; line-height: 18px; text-align: center; font-weight: 600; }
.chat-header-actions { display: flex; align-items: center; gap: 10px; }
.session-preview { font-size: 12px; color: #94a3b8; margin-top: 6px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.session-time { font-size: 11px; color: #b0bcc6; margin-top: 4px; }
.session-empty { padding: 30px 10px; text-align: center; font-size: 12px; color: var(--text-3); }
.session-error { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin: 10px 12px 0; padding: 9px 12px; border: 1px solid #f0cdc8; background: #fdf1ef; color: #a93226; font-size: 12.5px; line-height: 1.6; }
.chat-card { height: 600px; display: flex; flex-direction: column; }
.chat-header { font-size: 15px; font-weight: 600; padding-bottom: 12px; border-bottom: 1px solid #e2e8f0; display: flex; align-items: center; justify-content: space-between; }
.chat-error { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-top: 10px; padding: 9px 12px; border: 1px solid #f0cdc8; background: #fdf1ef; color: #a93226; font-size: 12.5px; line-height: 1.6; }
.msg-list { flex: 1; overflow-y: auto; padding-right: 4px; }
.msg-empty, .chat-empty { flex: 1; display: flex; align-items: center; justify-content: center; font-size: 13px; color: var(--text-3); }
.msg { display: flex; gap: 10px; margin-top: 16px; }
.msg.me { flex-direction: row-reverse; }
.avatar { width: 34px; height: 34px; border-radius: 2px; background: #64748b; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 13px; flex-shrink: 0; }
.msg.me .avatar { background: var(--g); }
.bubble { max-width: 70%; }
.sender { font-size: 11px; color: #94a3b8; margin-bottom: 4px; }
.msg.me .sender { text-align: right; }
.content { background: #f7f9f8; padding: 10px 13px; border-radius: 2px; font-size: 14px; line-height: 1.6; color: #1e293b; white-space: pre-wrap; word-break: break-word; }
.msg.me .content { background: #e4f3ea; }
.input-area { margin-top: 12px; display: flex; gap: 10px; }
</style>
