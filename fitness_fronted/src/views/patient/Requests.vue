<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">我的求助申请</div>
        <p class="page-sub">查看申请进度与服务状态，受理后即可与康复师在线沟通</p>
      </div>
      <el-button type="primary" @click="$router.push('/patient/therapists')">发起新申请</el-button>
    </div>

    <!-- 状态筛选 -->
    <div class="status-tabs">
      <button v-for="tab in tabs" :key="tab.value" :class="{active: active===tab.value}" @click="active=tab.value">
        {{ tab.label }}<span class="tab-count">{{ countOf(tab.value) }}</span>
      </button>
    </div>

    <!-- 申请卡片 -->
    <div v-loading="loading" class="request-list">
      <div class="request-card" v-for="r in filtered" :key="r.id">
        <div class="req-top">
          <div class="req-doctor">
            <span class="avatar">{{ (r.therapistName || '康').slice(0,1) }}</span>
            <div>
              <strong>{{ r.therapistName }}</strong>
              <span class="req-id">申请编号 #{{ String(r.id).padStart(4,'0') }} · {{ r.therapistTitle || '康复师' }}</span>
            </div>
          </div>
          <span class="status" :class="r.status">{{ r.statusText }}</span>
        </div>
        <div class="req-body">
          <div class="req-desc">{{ r.description }}</div>
          <div class="req-meta">
            <span>授权范围：{{ r.authScope }}</span>
            <span>康复档案摘要：{{ r.rehabSummary || '暂未完善' }}</span>
            <span>提交时间：{{ fmtDateTime(r.createdAt) }}</span>
            <span v-if="r.acceptedAt">受理时间：{{ fmtDateTime(r.acceptedAt) }}</span>
            <span v-if="r.completedAt">完成时间：{{ fmtDateTime(r.completedAt) }}</span>
          </div>
          <div v-if="r.status==='rejected' && r.rejectReason" class="reject-box">
            拒绝原因：{{ r.rejectReason }}
          </div>
          <div v-if="r.guidance" class="guidance-box">
            <div class="guidance-title">康复师指导建议 <small>{{ fmtDateTime(r.guidanceUpdatedAt) }}</small></div>
            <div class="guidance-content">{{ r.guidance }}</div>
          </div>
        </div>
        <div class="req-bottom">
          <span class="req-hint">{{ hintOf(r.status) }}</span>
          <div class="req-actions">
            <el-button v-if="r.status==='serving'" type="primary" size="small" @click="goChat(r)">进入沟通</el-button>
            <el-button v-else-if="r.status==='pending'" size="small" :loading="busyId===r.id" @click="withdraw(r)">撤回申请</el-button>
            <el-button v-else size="small" @click="$router.push('/patient/therapists')">再次申请</el-button>
          </div>
        </div>
      </div>
    </div>
    <div v-if="!loading && filtered.length===0" class="empty">该状态下暂无申请</div>
    <div class="demo-tip">待处理申请可撤回；受理后康复师将按您授权的范围查看数据（基本资料默认包含当前康复档案摘要）；服务完成后聊天记录保留为只读，被拒后可重新选择其他康复师。</div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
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
  { label: '已拒绝', value: 'rejected' }
]
const filtered = computed(() => active.value === 'all' ? list.value : list.value.filter(r => r.status === active.value))
function countOf(v) { return v === 'all' ? list.value.length : list.value.filter(r => r.status === v).length }
function hintOf(s) {
  return ({
    pending: '申请已提交，等待康复师受理；受理前可撤回',
    serving: '康复师已受理，可在线沟通',
    completed: '服务已结束，聊天记录仅可查看',
    rejected: '申请未通过，可重新选择其他康复师'
  })[s] || ''
}

async function load() {
  loading.value = true
  try {
    list.value = (await getPatientRequests()) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function goChat(r) {
  router.push({ path: '/patient/chat', query: { requestId: r.id } })
}

async function withdraw(r) {
  try {
    await ElMessageBox.confirm(`确认撤回对「${r.therapistName}」的求助申请吗？撤回后该申请将被移除。`, '撤回申请', {
      type: 'warning', confirmButtonText: '确认撤回', cancelButtonText: '再想想'
    })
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
.page-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; }
.page-sub { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.status-tabs { display: flex; gap: 0; border-bottom: 1px solid var(--line); margin-bottom: 18px; flex-wrap: wrap; }
.status-tabs button { border: 0; background: none; padding: 12px 20px; font-size: 14px; color: var(--text-2); cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; }
.status-tabs button.active { color: var(--g); font-weight: 600; border-bottom-color: var(--g); }
.tab-count { font-size: 11px; color: var(--text-3); margin-left: 6px; background: #f5f7f6; padding: 1px 6px; }
.request-list { display: flex; flex-direction: column; gap: 12px; min-height: 80px; }
.request-card { border: 1px solid var(--line); background: #fff; padding: 16px 18px; }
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
.req-body { margin: 14px 0; }
.req-desc { font-size: 14px; line-height: 1.7; white-space: pre-wrap; word-break: break-word; }
.req-meta { display: flex; gap: 10px 24px; flex-wrap: wrap; margin-top: 10px; font-size: 12px; color: var(--text-2); }
.reject-box { margin-top: 12px; padding: 10px 12px; background: #fdf1ef; border: 1px solid #f0cdc8; color: #a93226; font-size: 12.5px; line-height: 1.7; }
.guidance-box { margin-top: 12px; padding: 12px 14px; background: #f2f8f4; border: 1px solid #cfe6d7; }
.guidance-title { font-size: 12.5px; font-weight: 600; color: var(--g-dark); margin-bottom: 6px; }
.guidance-title small { font-weight: 400; color: var(--text-3); margin-left: 6px; }
.guidance-content { font-size: 13px; line-height: 1.8; color: var(--text-2); white-space: pre-wrap; }
.req-bottom { display: flex; align-items: center; justify-content: space-between; border-top: 1px solid var(--line); padding-top: 12px; gap: 10px; flex-wrap: wrap; }
.req-hint { font-size: 12px; color: var(--text-3); }
.req-actions { display: flex; gap: 8px; }
.empty { text-align: center; padding: 50px; color: var(--text-3); }
.demo-tip { margin-top: 16px; font-size: 12px; color: var(--text-3); line-height: 1.7; }
</style>
