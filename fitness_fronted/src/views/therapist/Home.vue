<template>
  <div class="therapist-home">
    <div class="ws-page-head">
      <div>
        <div class="page-title">工作台</div>
        <p>您好，{{ store.realName }}。今天有 {{ stats.pending }} 项求助申请待处理。</p>
      </div>
      <el-button type="primary" @click="$router.push('/therapist/requests')">处理待办申请</el-button>
    </div>

    <div class="stat-strip">
      <div class="stat-strip-item" v-for="s in statsList" :key="s.label">
        <strong>{{ s.value }}</strong><span>{{ s.label }}</span>
      </div>
    </div>

    <div v-if="riskList.length" class="page-card risk-panel">
      <div class="card-title">风险待办（本人关联）</div>
      <el-table v-loading="loading" :data="riskList" border stripe size="small" empty-text="暂无风险待办">
        <el-table-column label="等级" width="86">
          <template #default="{ row }">
            <span class="risk-tag" :class="row.riskLevel">{{ row.riskLevelText || row.riskLevel }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="patientName" label="患者" width="110" />
        <el-table-column label="风险原因" min-width="240" show-overflow-tooltip>
          <template #default="{ row }">{{ row.riskMessage || row.message }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">{{ row.statusText }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button
              type="primary"
              link
              size="small"
              @click="$router.push(row.helpRequestId ? { path: '/therapist/requests', query: { requestId: row.helpRequestId } } : '/therapist/requests')"
            >进入处理</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">仅展示与本人求助申请关联的风险预警，高风险优先；患者尚未一键求助的记录只在患者端提醒，不进入康复师公共池。</div>
    </div>

    <div class="ws-grid">
      <div class="page-card">
        <div class="card-title">待处理申请</div>
        <el-table v-loading="loading" :data="pending" border stripe size="small" empty-text="暂无待处理申请">
          <el-table-column prop="patientName" label="患者" width="110" />
          <el-table-column prop="description" label="求助描述" show-overflow-tooltip />
          <el-table-column prop="authScope" label="授权范围" width="150" show-overflow-tooltip />
          <el-table-column label="提交时间" width="150">
            <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="80">
            <template #default="{ row }">
              <el-button
                type="primary"
                link
                size="small"
                @click="$router.push({ path: '/therapist/requests', query: { requestId: row.id } })"
              >处理</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="page-card">
        <div class="card-title">快捷入口</div>
        <div class="entry-list">
          <button v-for="e in entries" :key="e.title" @click="$router.push(e.path)">
            <span>
              {{ e.title }}
              <em v-if="e.badge" class="unread-tag">{{ e.badge }}</em>
            </span><i>→</i>
          </button>
        </div>
        <div class="demo-tip">康复师只能查看本次申请授权范围内的患者资料；服务完成后会话转为只读。</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useUserStore } from '../../store/user'
import { getTherapistHome, getTherapistChatUnread } from '../../api/therapist'
import { fmtDateTime } from '../../utils/format'

const store = useUserStore()
const loading = ref(true)
const stats = ref({ pending: 0, serving: 0, completed: 0, rejected: 0, withdrawn: 0, patients: 0, total: 0, riskOpen: 0, riskHigh: 0 })
const pending = ref([])
const riskList = ref([])
const chatUnread = ref(0)

const statsList = computed(() => [
  { label: '待处理申请', value: stats.value.pending },
  { label: '服务中', value: stats.value.serving },
  { label: '已完成服务', value: stats.value.completed },
  { label: '服务中患者', value: stats.value.patients },
  { label: '风险待办', value: stats.value.riskOpen },
  { label: '其中高风险', value: stats.value.riskHigh }
])
const entries = computed(() => [
  { title: '查看服务中患者', path: '/therapist/patients' },
  { title: '进入在线沟通', path: '/therapist/chat', badge: chatUnread.value > 0 ? `${chatUnread.value > 99 ? '99+' : chatUnread.value} 条未读` : '' },
  { title: '查看历史服务记录', path: '/therapist/history' },
  { title: '个人资料维护', path: '/therapist/profile' }
])

async function load() {
  loading.value = true
  try {
    const data = await getTherapistHome()
    if (data?.stats) stats.value = { ...stats.value, ...data.stats }
    pending.value = data?.pendingList || []
    riskList.value = data?.riskList || []
    if (data?.therapistName) store.setRealName(data.therapistName)
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
  try {
    const unread = await getTherapistChatUnread()
    chatUnread.value = Number(unread?.unreadCount || 0)
  } catch (e) {
    // 未读数读取失败不影响工作台
  }
}

onMounted(load)
</script>

<style scoped>
.ws-page-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.ws-page-head p { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.ws-page-head .page-title { margin-bottom: 0; }
.stat-strip { display: flex; background: #fff; border: 1px solid var(--line); margin-bottom: 16px; }
.stat-strip-item { flex: 1; display: flex; flex-direction: column; align-items: center; padding: 16px 8px; border-right: 1px solid var(--line); }
.stat-strip-item:last-child { border-right: 0; }
.stat-strip-item strong { font-size: 25px; color: var(--g); line-height: 1.2; }
.stat-strip-item span { font-size: 12px; color: var(--text-2); margin-top: 5px; }
.ws-grid { display: grid; grid-template-columns: 1.7fr 1fr; gap: 16px; align-items: start; }
.card-title { font-size: 15px; font-weight: 600; margin-bottom: 14px; padding-left: 10px; border-left: 3px solid var(--g); }
.entry-list { border: 1px solid var(--line); }
.entry-list button { width: 100%; display: flex; align-items: center; justify-content: space-between; height: 42px; padding: 0 14px; background: #fff; border: 0; border-bottom: 1px solid var(--line); font-size: 13px; color: var(--text); cursor: pointer; }
.entry-list button:last-child { border-bottom: 0; }
.entry-list button:hover { background: var(--g-light); color: var(--g-dark); }
.entry-list i { font-style: normal; color: var(--g); }
.unread-tag { font-style: normal; margin-left: 6px; padding: 1px 7px; border-radius: 9px; background: #d9534f; color: #fff; font-size: 11px; }
.demo-tip { margin-top: 14px; font-size: 12px; color: var(--text-3); line-height: 1.7; }
.risk-panel { margin-bottom: 16px; }
.risk-tag { display: inline-block; padding: 1px 8px; font-size: 11px; font-weight: 600; border: 1px solid transparent; border-radius: 3px; white-space: nowrap; }
.risk-tag.high { color: #a93226; background: #fbe4e0; border-color: #e9b3ac; }
.risk-tag.medium { color: #a66a00; background: #fff1d6; border-color: #f0d39a; }
.risk-tag.low { color: var(--text-2); background: #f2f4f6; border-color: var(--line); }
@media (max-width: 900px) { .ws-grid { grid-template-columns: 1fr; } }
</style>
