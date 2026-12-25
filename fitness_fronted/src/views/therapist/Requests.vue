<template>
  <div>
    <div class="page-title">求助处理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-select v-model="status" placeholder="全部状态" clearable style="width:132px" @change="load">
          <el-option label="待处理" value="pending" />
          <el-option label="服务中" value="serving" />
          <el-option label="已完成" value="completed" />
          <el-option label="已拒绝" value="rejected" />
          <el-option label="已撤回" value="withdrawn" />
        </el-select>
        <el-select v-model="riskLevel" placeholder="全部风险等级" clearable style="width:140px" @change="load">
          <el-option label="高风险" value="high" />
          <el-option label="中风险" value="medium" />
          <el-option label="低风险" value="low" />
          <el-option label="无关联风险" value="none" />
        </el-select>
        <el-select v-model="urgency" placeholder="全部紧急程度" clearable style="width:146px" @change="load">
          <el-option label="紧急" value="emergency" />
          <el-option label="较急" value="urgent" />
          <el-option label="普通" value="normal" />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="提交开始日期"
          end-placeholder="提交结束日期"
          style="width:260px"
          @change="load"
        />
        <el-select v-model="sort" style="width:168px" @change="load">
          <el-option label="高风险优先" value="risk" />
          <el-option label="紧急程度优先" value="urgency" />
          <el-option label="提交时间最新" value="time_desc" />
          <el-option label="提交时间最早" value="time_asc" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>
      <el-table
        v-loading="loading"
        :data="list"
        :row-class-name="rowClassName"
        border
        stripe
        style="width:100%"
        empty-text="暂无求助申请"
      >
        <el-table-column prop="id" label="申请ID" width="76" />
        <el-table-column prop="patientName" label="患者" width="96" />
        <el-table-column label="类型 / 紧急程度" width="132">
          <template #default="{ row }">
            <div>{{ row.requestTypeText || '其他' }}</div>
            <span class="urgency-tag" :class="row.urgency">{{ row.urgencyText || '普通' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="求助描述" min-width="200" show-overflow-tooltip />
        <el-table-column label="状态" width="86">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="风险" width="92">
          <template #default="{ row }">
            <el-tooltip v-if="row.riskLevel" :content="row.riskMessage || '该申请关联风险提示'" placement="top">
              <span class="risk-tag" :class="row.riskLevel">{{ row.riskLevelText || row.riskLevel }}</span>
            </el-tooltip>
            <span v-else class="muted-text">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="authScope" label="当前授权范围" width="190" show-overflow-tooltip />
        <el-table-column label="康复档案摘要" width="190" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="!isServed(row.status)" class="muted-text">
              {{ row.status === 'pending' ? '受理后可见' : '不可查看' }}
            </span>
            <span v-else>{{ row.rehabSummary || '患者未完善档案' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="最新指导" width="120">
          <template #default="{ row }">
            <span v-if="row.guidance" class="guidance-brief">第 {{ row.guidanceVersion || 1 }} 版 · 已更新</span>
            <span v-else class="muted-text">—</span>
          </template>
        </el-table-column>
        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="330" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'pending'">
              <el-button type="primary" link size="small" :loading="busy === row.id" @click="accept(row)">受理</el-button>
              <el-button type="danger" link size="small" @click="openReject(row)">拒绝</el-button>
              <el-button link size="small" @click="openDetail(row)">详情</el-button>
            </template>
            <template v-else-if="row.status === 'serving'">
              <el-button type="primary" link size="small" @click="openData(row)">查看数据</el-button>
              <el-button type="primary" link size="small" @click="openGuidance(row)">指导建议</el-button>
              <el-button link size="small" @click="$router.push({ path: '/therapist/chat', query: { requestId: row.id } })">沟通</el-button>
              <el-button type="warning" link size="small" :loading="busy === row.id" @click="complete(row)">完成</el-button>
              <el-button link size="small" @click="openDetail(row)">详情</el-button>
            </template>
            <template v-else-if="row.status === 'completed'">
              <el-button type="primary" link size="small" @click="openData(row)">查看数据</el-button>
              <el-button link size="small" @click="openGuidance(row, true)">查看建议</el-button>
              <el-button link size="small" @click="$router.push({ path: '/therapist/chat', query: { requestId: row.id } })">沟通记录</el-button>
              <el-button link size="small" @click="openDetail(row)">详情</el-button>
            </template>
            <template v-else>
              <el-button link size="small" @click="openDetail(row)">查看详情</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">
        受理后才能开启在线沟通并查看患者数据。授权范围包含申请提交前 30 天及服务期间持续更新的数据；患者可随时撤销可选授权（基本资料默认授权且不可撤销）；服务完成后默认不能查看完成后新增的数据，会话与指导建议转为只读。每次保存指导建议都会生成新版本并保留历史，不会无痕覆盖。支持按状态、风险等级、紧急程度、提交日期筛选，并按高风险 / 紧急程度 / 提交时间排序。
      </div>
    </div>

    <!-- 拒绝弹窗 -->
    <el-dialog v-model="rejectVisible" title="拒绝求助申请" width="440px">
      <p class="dlg-tip">拒绝患者「{{ currentRow?.patientName }}」的申请，拒绝原因将展示给患者（必填，最多 500 字）。</p>
      <el-input v-model="rejectReason" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="请输入拒绝原因（必填）" />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="confirmReject">确认拒绝</el-button>
      </template>
    </el-dialog>

    <!-- 指导建议弹窗 -->
    <el-dialog v-model="guidanceVisible" :title="guidanceReadonly ? '康复师指导建议（历史版本）' : '填写康复指导建议（保存为新版本）'" width="560px">
      <p class="dlg-tip">
        患者：{{ currentRow?.patientName }} · 申请 #{{ currentRow?.id }}
        <template v-if="!guidanceReadonly"> · 本次保存将生成第 {{ nextGuidanceVersion }} 版，历史版本保留</template>
      </p>
      <el-input v-model="guidanceText" type="textarea" :rows="6" maxlength="2000" show-word-limit
        :disabled="guidanceReadonly" placeholder="请填写康复指导建议，如训练频次、动作要点、注意事项等" />
      <div v-if="guidanceLoading" class="muted-text version-loading">正在读取历史版本…</div>
      <div v-else-if="guidanceVersions.length" class="version-list">
        <div class="version-list-title">历史版本（共 {{ guidanceVersions.length }} 个）</div>
        <div v-for="g in guidanceVersions" :key="g.id" class="version-item">
          <div class="version-head">
            <strong>第 {{ g.versionNo }} 版</strong>
            <span>{{ fmtDateTime(g.updatedAt || g.createdAt) }}</span>
          </div>
          <p>{{ g.content }}</p>
        </div>
      </div>
      <template #footer>
        <el-button @click="guidanceVisible = false">{{ guidanceReadonly ? '关闭' : '取消' }}</el-button>
        <el-button v-if="!guidanceReadonly" type="primary" :loading="savingGuidance" @click="saveGuidance">保存为新版本</el-button>
      </template>
    </el-dialog>

    <!-- 申请详情弹窗 -->
    <el-dialog v-model="detailVisible" title="求助申请详情" width="600px">
      <div v-loading="detailLoading" class="detail-wrap">
        <template v-if="detail">
          <div class="detail-head">
            <strong>申请 #{{ detail.id }} · {{ detail.patientName }}</strong>
            <el-tag size="small" :type="statusType(detail.status)">{{ detail.statusText }}</el-tag>
          </div>
          <p class="detail-hint">{{ detail.statusHint }}</p>
          <div class="detail-grid">
            <div><span>问题类型</span><strong>{{ detail.requestTypeText || '其他' }}</strong></div>
            <div><span>紧急程度</span><strong>{{ detail.urgencyText || '普通' }}</strong></div>
            <div><span>提交时间</span><strong>{{ fmtDateTime(detail.createdAt) }}</strong></div>
            <div><span>受理时间</span><strong>{{ fmtDateTime(detail.acceptedAt) || '—' }}</strong></div>
            <div v-if="detail.completedAt"><span>完成时间</span><strong>{{ fmtDateTime(detail.completedAt) }}</strong></div>
            <div v-if="detail.withdrawnAt"><span>撤回时间</span><strong>{{ fmtDateTime(detail.withdrawnAt) }}</strong></div>
          </div>
          <div class="detail-block">
            <div class="detail-block-title">问题描述</div>
            <p class="detail-desc">{{ detail.description }}</p>
          </div>
          <div v-if="detail.rejectReason" class="detail-block">
            <div class="detail-block-title">拒绝原因</div>
            <p class="detail-desc">{{ detail.rejectReason }}</p>
          </div>
          <div class="detail-block">
            <div class="detail-block-title">授权范围 <span class="muted-text">（当前有效：{{ detail.authScope }}）</span></div>
            <p class="detail-rule">{{ detail.authRuleText }}</p>
            <div v-for="item in detail.authItems || []" :key="item.authType" class="detail-auth-item">
              <span>{{ item.authText }}</span>
              <span v-if="!item.revocable" class="auth-state basic">默认授权 · 不可撤销</span>
              <span v-else-if="item.active" class="auth-state active">已授权</span>
              <span v-else class="auth-state revoked">
                已撤销{{ item.revokedAt ? ' · ' + fmtDateTime(item.revokedAt) : '' }}
              </span>
            </div>
          </div>
        </template>
      </div>
    </el-dialog>

    <!-- 患者授权数据抽屉 -->
    <PatientDataDrawer v-model="dataVisible" :request-id="dataRequestId" />
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getTherapistRequests, getTherapistRequestDetail, acceptTherapistRequest, rejectTherapistRequest,
  completeTherapistRequest, saveTherapistGuidance
} from '../../api/therapist'
import { fmtDateTime } from '../../utils/format'
import PatientDataDrawer from '../../components/PatientDataDrawer.vue'

const loading = ref(true)
const status = ref('')
const riskLevel = ref('')
const urgency = ref('')
const sort = ref('risk')
const dateRange = ref([])
const list = ref([])
const busy = ref(null)
const route = useRoute()

const focusRequestId = computed(() => {
  const raw = Array.isArray(route.query.requestId) ? route.query.requestId[0] : route.query.requestId
  const id = Number(raw)
  return Number.isFinite(id) && id > 0 ? id : null
})

function isServed(s) {
  return s === 'serving' || s === 'completed'
}

function statusType(s) {
  if (s === 'pending') return 'warning'
  if (s === 'serving') return 'success'
  if (s === 'rejected') return 'danger'
  return 'info'
}

function rowClassName({ row }) {
  return focusRequestId.value && row.id === focusRequestId.value ? 'focus-row' : ''
}

function scrollToFocusRow() {
  if (!focusRequestId.value) return
  nextTick(() => {
    document.querySelector('.focus-row')?.scrollIntoView?.({ behavior: 'smooth', block: 'center' })
  })
}

const currentRow = ref(null)
const dataVisible = ref(false)
const dataRequestId = ref(null)

const rejectVisible = ref(false)
const rejectReason = ref('')
const rejecting = ref(false)

const guidanceVisible = ref(false)
const guidanceReadonly = ref(false)
const guidanceLoading = ref(false)
const guidanceVersions = ref([])
const guidanceText = ref('')
const savingGuidance = ref(false)
const nextGuidanceVersion = computed(() => {
  const max = guidanceVersions.value.reduce((m, g) => Math.max(m, Number(g.versionNo) || 0), 0)
  return max + 1
})

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)

function buildParams() {
  const params = {}
  if (status.value) params.status = status.value
  if (riskLevel.value) params.riskLevel = riskLevel.value
  if (urgency.value) params.urgency = urgency.value
  if (sort.value) params.sort = sort.value
  if (Array.isArray(dateRange.value) && dateRange.value.length === 2) {
    if (dateRange.value[0]) params.dateFrom = dateRange.value[0]
    if (dateRange.value[1]) params.dateTo = dateRange.value[1]
  }
  return params
}

async function load() {
  loading.value = true
  try {
    list.value = (await getTherapistRequests(buildParams())) || []
    scrollToFocusRow()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  status.value = ''
  riskLevel.value = ''
  urgency.value = ''
  sort.value = 'risk'
  dateRange.value = []
  load()
}

function routeValue(key) {
  const raw = route.query[key]
  return Array.isArray(raw) ? raw[0] : raw
}

function applyRouteQuery() {
  const rl = routeValue('riskLevel')
  riskLevel.value = ['high', 'medium', 'low', 'none'].includes(rl) ? rl : ''
  const st = routeValue('status')
  status.value = ['pending', 'serving', 'completed', 'rejected', 'withdrawn'].includes(st) ? st : ''
  const ug = routeValue('urgency')
  urgency.value = ['emergency', 'urgent', 'normal'].includes(ug) ? ug : ''
}

watch(() => route.query, () => {
  if (route.path === '/therapist/requests') {
    applyRouteQuery()
    load()
    scrollToFocusRow()
  }
})

async function accept(row) {
  busy.value = row.id
  try {
    await acceptTherapistRequest(row.id)
    ElMessage.success('已受理申请，已开启在线沟通会话')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busy.value = null
  }
}

function openReject(row) {
  currentRow.value = row
  rejectReason.value = ''
  rejectVisible.value = true
}
async function confirmReject() {
  if (!currentRow.value) return
  const reason = rejectReason.value.trim()
  if (!reason) return ElMessage.warning('请填写拒绝原因')
  if (reason.length > 500) return ElMessage.warning('拒绝原因不能超过500字')
  rejecting.value = true
  try {
    await rejectTherapistRequest(currentRow.value.id, reason)
    ElMessage.success('已拒绝该申请')
    rejectVisible.value = false
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    rejecting.value = false
  }
}

function openData(row) {
  currentRow.value = row
  dataRequestId.value = row.id
  dataVisible.value = true
}

async function loadGuidanceVersions(row) {
  guidanceVersions.value = []
  guidanceLoading.value = true
  try {
    const d = await getTherapistRequestDetail(row.id)
    guidanceVersions.value = d?.guidanceVersions || []
    return d
  } catch (e) {
    return null
  } finally {
    guidanceLoading.value = false
  }
}

async function openGuidance(row, readonly = false) {
  currentRow.value = row
  guidanceReadonly.value = readonly || row.status !== 'serving'
  guidanceText.value = row.guidance || ''
  guidanceVersions.value = []
  guidanceVisible.value = true
  const d = await loadGuidanceVersions(row)
  if (d?.latestGuidance?.content && !guidanceText.value) {
    guidanceText.value = d.latestGuidance.content
  }
}

async function saveGuidance() {
  if (!guidanceText.value.trim()) return ElMessage.warning('请填写指导建议内容')
  if (guidanceText.value.trim().length > 2000) return ElMessage.warning('指导建议不能超过2000字')
  savingGuidance.value = true
  try {
    await saveTherapistGuidance(currentRow.value.id, guidanceText.value.trim())
    ElMessage.success('指导建议已保存为新版本，患者端可查看最新建议与历史版本')
    guidanceVisible.value = false
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    savingGuidance.value = false
  }
}

async function openDetail(row) {
  currentRow.value = row
  detail.value = null
  detailVisible.value = true
  detailLoading.value = true
  try {
    detail.value = await getTherapistRequestDetail(row.id)
  } catch (e) {
    detail.value = null
  } finally {
    detailLoading.value = false
  }
}

async function complete(row) {
  const hasGuidance = !!(row.guidance && String(row.guidance).trim()) || Number(row.guidanceVersion) > 0
  const confirmText = hasGuidance
    ? `确认将患者「${row.patientName}」的服务标记为已完成吗？完成后聊天会话将转为只读，无法继续发送消息或修改指导建议，康复师默认不能查看完成后新增的数据。`
    : '尚未填写指导建议，是否仍完成服务'
  try {
    await ElMessageBox.confirm(
      confirmText,
      '完成服务', { type: hasGuidance ? 'warning' : 'info', confirmButtonText: '确认完成', cancelButtonText: '取消' }
    )
  } catch (e) { return }
  busy.value = row.id
  try {
    await completeTherapistRequest(row.id)
    ElMessage.success('服务已完成，会话与指导建议已转为只读')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busy.value = null
  }
}

onMounted(() => {
  applyRouteQuery()
  load()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.dlg-tip { font-size: 12.5px; color: var(--text-2); line-height: 1.7; margin-bottom: 12px; }
.muted-text { color: var(--text-3); font-size: 12px; }
.risk-tag { display: inline-block; padding: 1px 8px; font-size: 11px; font-weight: 600; border: 1px solid transparent; border-radius: 3px; white-space: nowrap; cursor: help; }
.risk-tag.high { color: #a93226; background: #fbe4e0; border-color: #e9b3ac; }
.risk-tag.medium { color: #a66a00; background: #fff1d6; border-color: #f0d39a; }
.risk-tag.low { color: var(--text-2); background: #f2f4f6; border-color: var(--line); cursor: default; }
.urgency-tag { display: inline-block; margin-top: 2px; padding: 0 6px; font-size: 11px; line-height: 1.6; border: 1px solid var(--line); border-radius: 3px; color: var(--text-2); background: #f7f9f8; }
.urgency-tag.urgent { color: #a66a00; background: #fff7e6; border-color: #f0d39a; }
.urgency-tag.emergency { color: #a93226; background: #fbe4e0; border-color: #e9b3ac; }
.guidance-brief { font-size: 12px; color: var(--g-dark); }
.version-loading { margin-top: 10px; }
.version-list { margin-top: 12px; max-height: 220px; overflow-y: auto; border-top: 1px solid var(--line); padding-top: 10px; }
.version-list-title { font-size: 12px; font-weight: 600; color: var(--text-2); margin-bottom: 6px; }
.version-item { padding: 8px 10px; margin-bottom: 8px; background: #f8faf9; border: 1px solid var(--line); border-radius: 4px; }
.version-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; font-size: 12px; color: var(--text-2); }
.version-head strong { color: var(--g-dark); }
.version-item p { margin-top: 4px; font-size: 12px; line-height: 1.7; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
.detail-wrap { min-height: 120px; }
.detail-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 8px; }
.detail-head strong { font-size: 15px; color: var(--text); }
.detail-hint { padding: 8px 10px; margin-bottom: 12px; background: #f4faf6; border: 1px solid #d5ecdf; font-size: 12.5px; line-height: 1.7; color: var(--g-dark); }
.detail-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px 14px; margin-bottom: 12px; }
.detail-grid > div { padding: 7px 10px; background: #f8faf9; border: 1px solid var(--line); }
.detail-grid span { display: block; font-size: 11px; color: var(--text-3); margin-bottom: 2px; }
.detail-grid strong { font-size: 13px; font-weight: 500; color: var(--text); }
.detail-block { margin-bottom: 14px; }
.detail-block-title { margin-bottom: 6px; font-size: 12.5px; font-weight: 600; color: var(--text); }
.detail-desc { padding: 9px 11px; background: #f8faf9; border: 1px solid var(--line); font-size: 12.5px; line-height: 1.75; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
.detail-rule { margin-bottom: 8px; font-size: 11.5px; line-height: 1.65; color: var(--text-3); }
.detail-auth-item { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 7px 10px; border-top: 1px solid var(--line); font-size: 12.5px; color: var(--text-2); }
.auth-state { flex-shrink: 0; padding: 1px 7px; font-size: 11px; border: 1px solid var(--line); border-radius: 3px; }
.auth-state.basic { color: var(--g-dark); background: var(--g-light); border-color: #cfe6d7; }
.auth-state.active { color: var(--g-dark); background: #eef8f2; border-color: #cfe6d7; }
.auth-state.revoked { color: #a66a00; background: #fff7e6; border-color: #f0d39a; }
:deep(.el-table .focus-row) { background: #fff8ec !important; }
:deep(.el-table .focus-row td.el-table__cell) { background: #fff8ec !important; }
</style>
