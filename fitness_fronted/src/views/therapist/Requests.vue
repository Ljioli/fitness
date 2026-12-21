<template>
  <div>
    <div class="page-title">求助申请处理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-select v-model="status" placeholder="全部状态" clearable style="width:160px" @change="load">
          <el-option label="待处理" value="pending" />
          <el-option label="服务中" value="serving" />
          <el-option label="已完成" value="completed" />
          <el-option label="已拒绝" value="rejected" />
        </el-select>
        <el-button @click="load">刷新</el-button>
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
        <el-table-column prop="patientName" label="患者" width="100" />
        <el-table-column prop="description" label="求助描述" min-width="200" show-overflow-tooltip />
        <el-table-column prop="statusText" label="状态" width="86" />
        <el-table-column label="风险" width="96">
          <template #default="{ row }">
            <el-tooltip v-if="row.riskLevel" :content="row.riskMessage || '该申请关联风险提示'" placement="top">
              <span class="risk-tag" :class="row.riskLevel">{{ row.riskLevelText || row.riskLevel }}</span>
            </el-tooltip>
            <span v-else class="muted-text">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="authScope" label="授权范围" width="190" show-overflow-tooltip />
        <el-table-column label="康复档案摘要" width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.status === 'pending' || row.status === 'rejected'" class="muted-text">{{ row.status === 'pending' ? '受理后可见' : '—' }}</span>
            <span v-else>{{ row.rehabSummary || '患者未完善档案' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'pending'">
              <el-button type="primary" link size="small" :loading="busy === row.id" @click="accept(row)">受理</el-button>
              <el-button type="danger" link size="small" @click="openReject(row)">拒绝</el-button>
            </template>
            <template v-else-if="row.status === 'serving' || row.status === 'accepted'">
              <el-button type="primary" link size="small" @click="openData(row)">查看数据</el-button>
              <el-button type="primary" link size="small" @click="openGuidance(row)">指导建议</el-button>
              <el-button link size="small" @click="$router.push({ path: '/therapist/chat', query: { requestId: row.id } })">沟通</el-button>
              <el-button type="warning" link size="small" :loading="busy === row.id" @click="complete(row)">完成</el-button>
            </template>
            <template v-else>
              <el-button type="primary" link size="small" @click="openData(row)">查看数据</el-button>
              <el-tooltip v-if="row.guidance" :content="row.guidance" placement="top">
                <el-button link size="small" @click="openGuidance(row, true)">查看建议</el-button>
              </el-tooltip>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">受理后才能开启在线沟通并查看患者当前康复档案摘要；拒绝原因选填；仅能查看本次申请授权范围内的资料（基本资料默认包含当前康复档案）；服务完成后会话转为只读。列表按高风险优先、再按提交时间倒序展示，「风险」列悬浮可看具体风险原因。</div>
    </div>

    <!-- 拒绝弹窗 -->
    <el-dialog v-model="rejectVisible" title="拒绝求助申请" width="440px">
      <p class="dlg-tip">拒绝患者「{{ currentRow?.patientName }}」的申请，拒绝原因将展示给患者（选填，最多 500 字）。</p>
      <el-input v-model="rejectReason" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="请输入拒绝原因（选填）" />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="confirmReject">确认拒绝</el-button>
      </template>
    </el-dialog>

    <!-- 指导建议弹窗 -->
    <el-dialog v-model="guidanceVisible" :title="guidanceReadonly ? '康复师指导建议' : '填写康复指导建议'" width="520px">
      <p class="dlg-tip">患者：{{ currentRow?.patientName }} · 申请 #{{ currentRow?.id }}</p>
      <el-input v-model="guidanceText" type="textarea" :rows="6" maxlength="2000" show-word-limit :disabled="guidanceReadonly" placeholder="请填写康复指导建议，如训练频次、动作要点、注意事项等" />
      <template #footer>
        <el-button @click="guidanceVisible = false">{{ guidanceReadonly ? '关闭' : '取消' }}</el-button>
        <el-button v-if="!guidanceReadonly" type="primary" :loading="savingGuidance" @click="saveGuidance">保存指导建议</el-button>
      </template>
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
  getTherapistRequests, acceptTherapistRequest, rejectTherapistRequest,
  completeTherapistRequest, saveTherapistGuidance
} from '../../api/therapist'
import { fmtDateTime } from '../../utils/format'
import PatientDataDrawer from '../../components/PatientDataDrawer.vue'

const loading = ref(true)
const status = ref('')
const list = ref([])
const busy = ref(null)
const route = useRoute()

const focusRequestId = computed(() => {
  const raw = Array.isArray(route.query.requestId) ? route.query.requestId[0] : route.query.requestId
  const id = Number(raw)
  return Number.isFinite(id) && id > 0 ? id : null
})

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
const guidanceText = ref('')
const savingGuidance = ref(false)

async function load() {
  loading.value = true
  try {
    list.value = (await getTherapistRequests(status.value || undefined)) || []
    scrollToFocusRow()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

watch(() => route.query.requestId, () => {
  if (route.path === '/therapist/requests') scrollToFocusRow()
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
  rejecting.value = true
  try {
    await rejectTherapistRequest(currentRow.value.id, rejectReason.value.trim() || null)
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

function openGuidance(row, readonly = false) {
  currentRow.value = row
  guidanceReadonly.value = readonly
  guidanceText.value = row.guidance || ''
  guidanceVisible.value = true
}
async function saveGuidance() {
  if (!guidanceText.value.trim()) return ElMessage.warning('请填写指导建议内容')
  if (guidanceText.value.trim().length > 2000) return ElMessage.warning('指导建议不能超过2000字')
  savingGuidance.value = true
  try {
    await saveTherapistGuidance(currentRow.value.id, guidanceText.value.trim())
    ElMessage.success('指导建议已保存，患者端可查看')
    guidanceVisible.value = false
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    savingGuidance.value = false
  }
}

async function complete(row) {
  try {
    await ElMessageBox.confirm(
      `确认将患者「${row.patientName}」的服务标记为已完成吗？完成后聊天会话将转为只读，无法继续发送消息。`,
      '完成服务', { type: 'warning', confirmButtonText: '确认完成', cancelButtonText: '取消' }
    )
  } catch (e) { return }
  busy.value = row.id
  try {
    await completeTherapistRequest(row.id)
    ElMessage.success('服务已完成，会话已转为只读')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busy.value = null
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.dlg-tip { font-size: 12.5px; color: var(--text-2); line-height: 1.7; margin-bottom: 12px; }
.muted-text { color: var(--text-3); }
.risk-tag { display: inline-block; padding: 1px 8px; font-size: 11px; font-weight: 600; border: 1px solid transparent; border-radius: 3px; white-space: nowrap; cursor: help; }
.risk-tag.high { color: #a93226; background: #fbe4e0; border-color: #e9b3ac; }
.risk-tag.medium { color: #a66a00; background: #fff1d6; border-color: #f0d39a; }
.risk-tag.low { color: var(--text-2); background: #f2f4f6; border-color: var(--line); cursor: default; }
:deep(.el-table .focus-row) { background: #fff8ec !important; }
:deep(.el-table .focus-row td.el-table__cell) { background: #fff8ec !important; }
</style>
