<template>
  <div>
    <div class="page-title">在线沟通</div>
    <el-alert type="info" :closable="false" style="margin-bottom:16px"
      :title="sessions.length === 0
        ? '康复师受理您的求助申请后，会话将显示在此处；点击会话可进入对应求助详情进行沟通。'
        : '本页仅展示会话列表；点击会话进入对应求助详情，在详情内查看历史消息、发送消息与查看处理结果。服务完成后会话为只读。'" />
    <div class="page-card session-panel">
      <div class="panel-title">
        会话列表 <span class="count">{{ sessions.length }}</span>
        <el-button link type="primary" size="small" class="refresh-btn" :loading="loadingSessions" @click="retryLoad">刷新</el-button>
      </div>
      <div v-if="loadError" class="session-error">
        <span>{{ loadError }}</span>
        <el-button size="small" @click="retryLoad">重试</el-button>
      </div>
      <div v-loading="loadingSessions" class="session-list">
        <div v-for="s in sessions" :key="s.requestId" class="session-item" @click="openRequest(s)">
          <div class="session-name">
            {{ s.peerName || '康复师' }}
            <el-tag size="small" :type="s.readOnly ? 'info' : 'success'">{{ s.readOnly ? '已结束' : '服务中' }}</el-tag>
            <span v-if="s.unreadCount > 0" class="unread-badge">{{ s.unreadCount > 99 ? '99+' : s.unreadCount }}</span>
          </div>
          <div class="session-preview">{{ s.lastMessage || '暂无消息' }}</div>
          <div class="session-time">{{ fmtDateTime(s.lastTime) }}</div>
          <div class="session-go">进入求助详情沟通 →</div>
        </div>
        <div v-if="!loadingSessions && !loadError && sessions.length === 0" class="session-empty">暂无会话</div>
        <div v-if="!loadingSessions && loadError && sessions.length === 0" class="session-empty">会话列表加载失败，请点击上方“重试”</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { getPatientChatSessions } from '../../api/patient'
import { fmtDateTime } from '../../utils/format'

const router = useRouter()
const loadingSessions = ref(true)
const loadError = ref('')
const sessions = ref([])
let timer = null
let loading = false

async function loadSessions(silent = false) {
  if (loading) return
  loading = true
  if (!silent) loadingSessions.value = true
  try {
    const data = await getPatientChatSessions()
    sessions.value = Array.isArray(data) ? data : []
    loadError.value = ''
  } catch (e) {
    // 加载失败时保留已有会话列表，给出明确错误与重试入口，不伪装成“暂无会话”
    loadError.value = e?.message ? `会话列表加载失败：${e.message}` : '会话列表加载失败，请检查网络后重试。'
  } finally {
    loading = false
    loadingSessions.value = false
  }
}

async function retryLoad() {
  await loadSessions(false)
}

function openRequest(session) {
  if (session && session.requestId) {
    router.push(`/patient/requests/${session.requestId}`)
  }
}

onMounted(async () => {
  await loadSessions(false)
  timer = setInterval(() => loadSessions(true), 5000)
})
onUnmounted(() => { if (timer) clearInterval(timer) })
</script>

<style scoped>
.session-panel { padding: 0; }
.panel-title { padding: 14px 16px; font-size: 15px; font-weight: 600; border-bottom: 1px solid var(--line); display: flex; align-items: center; gap: 6px; }
.count { font-size: 12px; color: var(--text-3); font-weight: 400; margin-left: 4px; }
.refresh-btn { margin-left: auto; }
.session-list { padding: 8px; max-height: 560px; overflow-y: auto; min-height: 120px; }
.session-item { padding: 12px; border-radius: 6px; cursor: pointer; margin-bottom: 4px; border: 1px solid transparent; transition: background .15s, border-color .15s; }
.session-item:hover { background: #f7faf8; border-color: #dbe9e0; }
.session-name { font-size: 14px; font-weight: 600; color: #1e293b; display: flex; align-items: center; gap: 8px; }
.unread-badge { margin-left: auto; min-width: 18px; height: 18px; padding: 0 5px; border-radius: 9px; background: #d9534f; color: #fff; font-size: 11px; line-height: 18px; text-align: center; font-weight: 600; }
.session-preview { font-size: 12px; color: #94a3b8; margin-top: 6px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.session-time { font-size: 11px; color: #b0bcc6; margin-top: 4px; }
.session-go { margin-top: 8px; font-size: 12px; color: var(--g); }
.session-empty { padding: 30px 10px; text-align: center; font-size: 12px; color: var(--text-3); }
.session-error { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin: 10px 12px 0; padding: 9px 12px; border: 1px solid #f0cdc8; background: #fdf1ef; color: #a93226; font-size: 12.5px; line-height: 1.6; }
</style>
