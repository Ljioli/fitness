<template>
  <div>
    <div class="page-title">在线沟通</div>
    <el-alert type="info" :closable="false" style="margin-bottom:16px"
      :title="sessions.length === 0
        ? '康复师受理您的求助申请后，会话将显示在此处。'
        : '仅康复师受理后的服务关系可发送消息；服务完成后会话为只读，历史消息仍可查看。'" />
    <el-row :gutter="16">
      <el-col :span="7">
        <div class="page-card session-panel">
          <div class="panel-title">会话列表 <span class="count">{{ sessions.length }}</span></div>
          <div v-loading="loadingSessions" class="session-list">
            <div v-for="s in sessions" :key="s.requestId" class="session-item" :class="{ active: current && current.requestId === s.requestId }" @click="selectSession(s)">
              <div class="session-name">
                {{ s.peerName }}
                <el-tag size="small" :type="s.readOnly ? 'info' : 'success'">{{ s.readOnly ? '已结束' : '服务中' }}</el-tag>
              </div>
              <div class="session-preview">{{ s.lastMessage || '暂无消息' }}</div>
              <div class="session-time">{{ fmtDateTime(s.lastTime) }}</div>
            </div>
            <div v-if="!loadingSessions && sessions.length === 0" class="session-empty">暂无会话</div>
          </div>
        </div>
      </el-col>
      <el-col :span="17">
        <div class="page-card chat-card">
          <template v-if="current">
            <div class="chat-header">
              <span>与 {{ current.peerName }} 的沟通</span>
              <el-tag size="small" :type="readOnly ? 'info' : 'success'">{{ readOnly ? '会话已结束（只读）' : '服务中' }}</el-tag>
            </div>
            <div ref="msgBox" class="msg-list">
              <div v-if="messages.length === 0" class="msg-empty">暂无消息，发送第一条消息开始沟通吧</div>
              <div class="msg" v-for="m in messages" :key="m.id" :class="m.senderRole === 'patient' ? 'me' : 'peer'">
                <div class="avatar">{{ (m.senderName || '用').slice(0,1) }}</div>
                <div class="bubble">
                  <div class="sender">{{ m.senderName }} · {{ fmtDateTime(m.createdAt) }}</div>
                  <div class="content">{{ m.content }}</div>
                </div>
              </div>
            </div>
            <div class="input-area">
              <el-input v-model="input" :disabled="readOnly" :placeholder="readOnly ? '服务已完成，当前会话为只读，无法发送消息' : '输入消息，按 Enter 发送…'" maxlength="1000" @keyup.enter="send" />
              <el-button type="primary" :disabled="readOnly" :loading="sending" @click="send">发送</el-button>
            </div>
          </template>
          <div v-else class="chat-empty">请选择左侧会话查看消息</div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted, onUnmounted } from 'vue' // [冗余清理 2026-12-22] 已移除未使用的 computed
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getPatientChatSessions, getPatientChatMessages, sendPatientChatMessage } from '../../api/patient'
import { fmtDateTime } from '../../utils/format'

const route = useRoute()
const loadingSessions = ref(true)
const sending = ref(false)
const sessions = ref([])
const current = ref(null)
const messages = ref([])
const readOnly = ref(false)
const input = ref('')
const msgBox = ref(null)
let timer = null

function scrollBottom() {
  nextTick(() => {
    if (msgBox.value) msgBox.value.scrollTop = msgBox.value.scrollHeight
  })
}

async function loadSessions(keepCurrent = false) {
  if (!keepCurrent) loadingSessions.value = true
  try {
    sessions.value = (await getPatientChatSessions()) || []
    if (current.value) {
      const updated = sessions.value.find(s => s.requestId === current.value.requestId)
      if (updated) current.value = updated
    }
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loadingSessions.value = false
  }
}

async function selectSession(s) {
  current.value = s
  try {
    const data = await getPatientChatMessages(s.requestId)
    messages.value = data.messages || []
    readOnly.value = !!data.readOnly
    scrollBottom()
  } catch (e) {
    messages.value = []
  }
}

async function send() {
  if (!current.value || readOnly.value || sending.value) return
  const text = input.value.trim()
  if (!text) return ElMessage.warning('请输入消息内容')
  if (text.length > 1000) return ElMessage.warning('消息内容不能超过1000字')
  sending.value = true
  try {
    const msg = await sendPatientChatMessage(current.value.requestId, text)
    messages.value.push(msg)
    input.value = ''
    scrollBottom()
    loadSessions(true)
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    sending.value = false
  }
}

onMounted(async () => {
  await loadSessions()
  if (sessions.value.length === 0) return
  const wanted = Number(route.query.requestId || 0)
  const target = sessions.value.find(s => s.requestId === wanted) || sessions.value[0]
  await selectSession(target)
  // 轮询刷新（仅在服务中时刷新消息）
  timer = setInterval(async () => {
    if (!current.value || readOnly.value || sending.value) return
    try {
      const data = await getPatientChatMessages(current.value.requestId)
      if (data.messages && data.messages.length !== messages.value.length) {
        messages.value = data.messages
        scrollBottom()
      }
      readOnly.value = !!data.readOnly
    } catch (e) { /* 忽略轮询错误 */ }
  }, 5000)
})
onUnmounted(() => { if (timer) clearInterval(timer) })
</script>

<style scoped>
.session-panel { padding: 0; }
.panel-title { padding: 14px 16px; font-size: 15px; font-weight: 600; border-bottom: 1px solid var(--line); }
.count { font-size: 12px; color: var(--text-3); font-weight: 400; margin-left: 4px; }
.session-list { padding: 8px; max-height: 560px; overflow-y: auto; }
.session-item { padding: 12px; border-radius: 6px; cursor: pointer; margin-bottom: 4px; }
.session-item:hover { background: #f7faf8; }
.session-item.active { background: var(--g-light); }
.session-name { font-size: 14px; font-weight: 600; color: #1e293b; display: flex; align-items: center; gap: 8px; }
.session-preview { font-size: 12px; color: #94a3b8; margin-top: 6px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.session-time { font-size: 11px; color: #b0bcc6; margin-top: 4px; }
.session-empty { padding: 30px 10px; text-align: center; font-size: 12px; color: var(--text-3); }
.chat-card { height: 600px; display: flex; flex-direction: column; }
.chat-header { font-size: 15px; font-weight: 600; padding-bottom: 12px; border-bottom: 1px solid #e2e8f0; display: flex; align-items: center; justify-content: space-between; }
.msg-list { flex: 1; overflow-y: auto; padding-right: 4px; }
.msg-empty, .chat-empty { flex: 1; display: flex; align-items: center; justify-content: center; font-size: 13px; color: var(--text-3); }
.msg { display: flex; gap: 10px; margin-top: 16px; }
.msg.me { flex-direction: row-reverse; }
.avatar { width: 34px; height: 34px; border-radius: 2px; background: var(--g); color: #fff; display: flex; align-items: center; justify-content: center; font-size: 13px; flex-shrink: 0; }
.msg.me .avatar { background: var(--g-dark); }
.bubble { max-width: 70%; }
.sender { font-size: 11px; color: #94a3b8; margin-bottom: 4px; }
.msg.me .sender { text-align: right; }
.content { background: #f7f9f8; padding: 10px 13px; border-radius: 2px; font-size: 14px; line-height: 1.6; color: #1e293b; white-space: pre-wrap; word-break: break-word; }
.msg.me .content { background: #e4f3ea; }
.input-area { margin-top: 12px; display: flex; gap: 10px; }
</style>
