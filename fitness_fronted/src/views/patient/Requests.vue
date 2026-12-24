<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">我的求助</div>
        <p class="page-sub">求助详情是处理进度、在线沟通、指导建议与处理结果的统一入口；已撤回申请默认隐藏，可在“已撤回”中查看审计记录</p>
      </div>
      <el-button type="primary" @click="$router.push('/patient/therapists')">发起新申请</el-button>
    </div>

    <!-- 状态筛选 -->
    <div class="status-tabs">
      <button v-for="tab in tabs" :key="tab.value" :class="{ active: active === tab.value }" @click="active = tab.value">
        {{ tab.label }}<span class="tab-count">{{ countOf(tab.value) }}</span>
      </button>
    </div>

    <!-- 申请卡片（入口列表，完整信息进入求助详情查看） -->
    <div v-loading="loading" class="request-list">
      <div class="request-card" v-for="r in filtered" :key="r.id" @click="goDetail(r)">
        <div class="req-top">
          <div class="req-doctor">
            <span class="avatar">{{ (r.therapistName || '康').slice(0, 1) }}</span>
            <div>
              <strong>{{ r.therapistName }}</strong>
              <span class="req-id">申请编号 #{{ String(r.id).padStart(4, '0') }} · {{ r.therapistTitle || '康复师' }}</span>
            </div>
          </div>
          <span class="status" :class="r.status">{{ r.statusText }}</span>
        </div>
        <div class="req-body">
          <div class="req-tags">
            <span class="req-type">{{ r.requestTypeText || '其他' }}</span>
            <span class="req-urgency" :class="r.urgency">{{ r.urgencyText || '普通' }}</span>
            <span v-if="r.riskAlertId" class="req-linked">关联风险预警</span>
            <span v-if="r.summaryId" class="req-linked">关联阶段总结</span>
          </div>
          <div class="req-desc">{{ r.description }}</div>
          <div class="req-meta">
            <span>授权范围：{{ r.authScope || '基本资料（含康复档案）' }}</span>
            <span>提交时间：{{ fmtDateTime(r.createdAt) }}</span>
            <span v-if="r.acceptedAt">受理时间：{{ fmtDateTime(r.acceptedAt) }}</span>
            <span v-if="r.completedAt">完成时间：{{ fmtDateTime(r.completedAt) }}</span>
            <span v-if="r.withdrawnAt">撤回时间：{{ fmtDateTime(r.withdrawnAt) }}</span>
          </div>
          <div v-if="r.status === 'rejected' && r.rejectReason" class="reject-box">
            拒绝原因：{{ r.rejectReason }}
          </div>
          <div v-if="r.guidance" class="guidance-box">
            <div class="guidance-title">
              最新指导建议（第 {{ r.guidanceVersion || 1 }} 版）
              <small>{{ fmtDateTime(r.guidanceUpdatedAt) }}</small>
            </div>
            <div class="guidance-content">{{ preview(r.guidance) }}</div>
            <div class="guidance-more">完整指导与历史版本请进入求助详情查看</div>
          </div>
        </div>
        <div class="req-bottom" @click.stop>
          <span class="req-hint">{{ r.statusHint || hintOf(r.status) }}</span>
          <div class="req-actions">
            <el-button size="small" @click="goDetail(r)">查看详情</el-button>
            <el-button v-if="r.status === 'pending'" size="small" :loading="busyId === r.id" @click="withdraw(r)">撤回申请</el-button>
            <el-button v-else-if="r.status === 'serving'" type="primary" size="small" @click="goDetail(r)">在线沟通</el-button>
            <el-button v-else-if="r.status === 'completed'" type="primary" size="small" @click="goDetail(r)">查看结果</el-button>
            <el-button v-else-if="r.status === 'rejected'" type="primary" size="small" @click="$router.push('/patient/therapists')">换康复师</el-button>
            <el-button v-else-if="r.status === 'withdrawn'" type="primary" size="small" @click="$router.push('/patient/therapists')">重新申请</el-button>
          </div>
        </div>
      </div>
    </div>
    <div v-if="!loading && filtered.length === 0" class="empty">该状态下暂无申请</div>
    <div class="demo-tip">
      待处理：可撤回或调整授权；服务中：可在详情页沟通并查看指导；已完成：可查看结果与只读聊天，或再次求助；
      已拒绝：可换康复师重新申请；已撤回：记录保留用于审计，可重新申请。
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getPatientRequests, withdrawHelpRequest } from '../../api/patient'
import { fmtDateTime } from '../../utils/format'

const router = useRouter()
const loading = ref(true)
const busyId = ref(null)
const active = ref('all')
const list = ref([])
const tabs = [
  { label: '全部申请', value: 'all' },
  { label: '待处理', value: 'pending' },
  { label: '服务中', value: 'serving' },
  { label: '已完成', value: 'completed' },
  { label: '已拒绝', value: 'rejected' },
  { label: '已撤回', value: 'withdrawn' }
]
// 默认隐藏已撤回：仅“已撤回”Tab 展示；全部申请统计不包含已撤回
const filtered = computed(() => {
  if (active.value === 'withdrawn') return list.value.filter(r => r.status === 'withdrawn')
  if (active.value === 'all') return list.value.filter(r => r.status !== 'withdrawn')
  return list.value.filter(r => r.status === active.value)
})
function countOf(v) {
  if (v === 'withdrawn') return list.value.filter(r => r.status === 'withdrawn').length
  if (v === 'all') return list.value.filter(r => r.status !== 'withdrawn').length
  return list.value.filter(r => r.status === v).length
}
function hintOf(s) {
  return ({
    pending: '申请已提交，等待康复师受理；受理前可撤回',
    serving: '康复师已受理，可在线沟通并查看指导建议',
    completed: '服务已完成，聊天记录只读，可查看结果或再次求助',
    rejected: '申请未通过，可更换康复师重新申请',
    withdrawn: '申请已撤回，记录保留用于审计，可重新申请'
  })[s] || ''
}
function preview(text) {
  const v = String(text || '').trim()
  return v.length > 120 ? v.slice(0, 119) + '…' : v
}
function goDetail(r) {
  router.push(`/patient/requests/${r.id}`)
}
function goChat(r) {
  goDetail(r)
}

async function load() {
  loading.value = true
  try {
    list.value = (await getPatientRequests({ includeWithdrawn: true })) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

async function withdraw(r) {
  try {
    await ElMessageBox.confirm(
      `确认撤回对「${r.therapistName}」的求助申请吗？撤回后申请状态变为“已撤回”，记录与授权范围将保留用于审计，不再展示在默认列表中。`,
      '撤回申请',
      { type: 'warning', confirmButtonText: '确认撤回', cancelButtonText: '再想想' }
    )
  } catch (e) { return }
  busyId.value = r.id
  try {
    await withdrawHelpRequest(r.id)
    ElMessage.success('申请已撤回')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busyId.value = null
  }
}

onMounted(load)
</script>

<style scoped>
.page-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; gap: 16px; }
.page-sub { font-size: 13px; color: var(--text-2); margin-top: 4px; line-height: 1.7; }
.status-tabs { display: flex; gap: 0; border-bottom: 1px solid var(--line); margin-bottom: 18px; flex-wrap: wrap; }
.status-tabs button { border: 0; background: none; padding: 12px 20px; font-size: 14px; color: var(--text-2); cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; }
.status-tabs button.active { color: var(--g); font-weight: 600; border-bottom-color: var(--g); }
.tab-count { font-size: 11px; color: var(--text-3); margin-left: 6px; background: #f5f7f6; padding: 1px 6px; }
.request-list { display: flex; flex-direction: column; gap: 12px; min-height: 80px; }
.request-card { border: 1px solid var(--line); background: #fff; padding: 16px 18px; cursor: pointer; transition: border-color .15s, box-shadow .15s; }
.request-card:hover { border-color: #b9dcc6; box-shadow: 0 2px 10px rgba(31, 122, 79, .06); }
.req-top { display: flex; align-items: center; justify-content: space-between; }
.req-doctor { display: flex; align-items: center; gap: 10px; }
.avatar { width: 40px; height: 40px; background: var(--g-light); color: var(--g-dark); display: flex; align-items: center; justify-content: center; font-size: 17px; font-weight: 600; }
.req-doctor strong { font-size: 15px; }
.req-id { display: block; font-size: 11px; color: var(--text-3); margin-top: 3px; }
.status { font-size: 12px; padding: 3px 10px; border: 1px solid; white-space: nowrap; }
.status.pending { color: #b8860b; border-color: #e5c76b; background: #fdf9ec; }
.status.serving { color: var(--g); border-color: var(--g); background: var(--g-light); }
.status.completed { color: var(--text-2); border-color: var(--line); background: #f5f7f6; }
.status.rejected { color: #c0392b; border-color: #e9b3ac; background: #fdf1ef; }
.status.withdrawn { color: #64748b; border-color: #cbd5e1; background: #f1f5f9; }
.req-body { margin: 14px 0; }
.req-tags { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 8px; }
.req-type, .req-linked { font-size: 11px; padding: 2px 8px; background: #f3f6f4; color: var(--text-2); border: 1px solid var(--line); }
.req-urgency { font-size: 11px; padding: 2px 8px; border: 1px solid var(--line); color: var(--text-2); }
.req-urgency.urgent { color: #b8860b; border-color: #e5c76b; background: #fdf9ec; }
.req-urgency.emergency { color: #c0392b; border-color: #e9b3ac; background: #fdf1ef; }
.req-desc { font-size: 14px; line-height: 1.7; white-space: pre-wrap; word-break: break-word; }
.req-meta { display: flex; gap: 10px 24px; flex-wrap: wrap; margin-top: 10px; font-size: 12px; color: var(--text-2); }
.reject-box { margin-top: 12px; padding: 10px 12px; background: #fdf1ef; border: 1px solid #f0cdc8; color: #a93226; font-size: 12.5px; line-height: 1.7; }
.guidance-box { margin-top: 12px; padding: 12px 14px; background: #f2f8f4; border: 1px solid #cfe6d7; }
.guidance-title { font-size: 12.5px; font-weight: 600; color: var(--g-dark); margin-bottom: 6px; }
.guidance-title small { font-weight: 400; color: var(--text-3); margin-left: 6px; }
.guidance-content { font-size: 13px; line-height: 1.8; color: var(--text-2); white-space: pre-wrap; }
.guidance-more { margin-top: 6px; font-size: 11px; color: var(--g); }
.req-bottom { display: flex; align-items: center; justify-content: space-between; border-top: 1px solid var(--line); padding-top: 12px; gap: 10px; flex-wrap: wrap; }
.req-hint { font-size: 12px; color: var(--text-3); flex: 1; min-width: 200px; }
.req-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.empty { text-align: center; padding: 50px; color: var(--text-3); }
.demo-tip { margin-top: 16px; font-size: 12px; color: var(--text-3); line-height: 1.7; }
</style>
