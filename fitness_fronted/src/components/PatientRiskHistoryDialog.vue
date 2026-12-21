<template>
  <el-dialog
    :model-value="modelValue"
    :title="`患者风险历史${patientName ? ' · ' + patientName : ''}`"
    width="860px"
    top="7vh"
    @update:model-value="$emit('update:modelValue', $event)"
  >
    <div v-loading="loading" class="prh-body">
      <div v-if="error" class="prh-error">
        <span>{{ error }}</span>
        <button type="button" class="prh-link" @click="load">重试</button>
      </div>
      <template v-else-if="data">
        <p class="prh-summary">
          {{ scopeText ? scopeText + '：' : '' }}共 {{ total }} 条风险记录（包含低 / 中 / 高全部等级，按提交时间倒序）。风险等级由确定性记录规则生成，仅作提示，不构成医学诊断。
        </p>
        <el-table v-if="alerts.length" :data="alerts" border stripe size="small" max-height="520">
          <el-table-column label="提交时间" width="132">
            <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="等级" width="74">
            <template #default="{ row }">
              <span class="prh-tag" :class="row.riskLevel">{{ row.riskLevelText || row.riskLevel }}</span>
            </template>
          </el-table-column>
          <el-table-column label="风险原因 / 来源记录" min-width="230">
            <template #default="{ row }">
              <div class="prh-main">{{ row.riskMessage || row.message || '—' }}</div>
              <div class="prh-sub">
                {{ row.sourceTypeText || (row.sourceType === 'exercise' ? '运动记录' : '不适记录') }}：{{ row.sourceSummary || '—' }}
              </div>
            </template>
          </el-table-column>
          <el-table-column label="下一步建议" min-width="190">
            <template #default="{ row }">{{ row.suggestion || '—' }}</template>
          </el-table-column>
          <el-table-column label="状态 / 处理信息" width="190">
            <template #default="{ row }">
              <span class="prh-status" :class="row.status">{{ row.statusText || row.status }}</span>
              <div v-if="row.helpRequestId" class="prh-sub">关联求助 #{{ row.helpRequestId }}{{ row.helpRequestStatusText ? '（' + row.helpRequestStatusText + '）' : '' }}</div>
              <div v-if="row.handledAt" class="prh-sub">处理人：{{ row.handledByName || ('用户 #' + row.handledBy) }} · {{ fmtDateTime(row.handledAt) }}</div>
              <div v-if="row.handleNote" class="prh-sub">备注：{{ row.handleNote }}</div>
            </template>
          </el-table-column>
        </el-table>
        <div v-else class="prh-empty">该患者暂无风险记录</div>
      </template>
    </div>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { getPatientRiskHistory } from '../api/therapist'
import { fmtDateTime } from '../utils/format'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  patientId: { type: [Number, String], default: null },
  patientName: { type: String, default: '' },
  /** 已由后端按本次申请授权范围过滤好的风险历史；传入后不再调用跨申请聚合接口 */
  alerts: { type: Array, default: null },
  scopeText: { type: String, default: '' }
})
defineEmits(['update:modelValue'])

const loading = ref(false)
const error = ref('')
const data = ref(null)

const alerts = computed(() => {
  if (Array.isArray(props.alerts)) return props.alerts
  return Array.isArray(data.value?.alerts) ? data.value.alerts : []
})
const total = computed(() => {
  if (Array.isArray(props.alerts)) return props.alerts.length
  return Number(data.value?.total || 0)
})

function applyPreloaded() {
  if (!Array.isArray(props.alerts)) return false
  loading.value = false
  error.value = ''
  data.value = { total: props.alerts.length, alerts: props.alerts }
  return true
}

async function load() {
  if (applyPreloaded()) return
  if (!props.patientId) return
  loading.value = true
  error.value = ''
  data.value = null
  try {
    data.value = await getPatientRiskHistory(props.patientId) || null
  } catch (e) {
    error.value = e?.message || '风险历史读取失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

watch(() => [props.modelValue, props.patientId, props.alerts], ([open]) => {
  if (!open) return
  if (applyPreloaded()) return
  if (props.patientId) load()
})
</script>

<style scoped>
.prh-body { min-height: 120px; }
.prh-summary { margin-bottom: 10px; font-size: 12px; line-height: 1.7; color: var(--text-3); }
.prh-error { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 12px; background: #fdf1ef; border: 1px solid #f0cdc8; color: #a93226; font-size: 12.5px; }
.prh-link { border: 0; background: none; padding: 0; color: #a93226; font-family: inherit; font-size: 12.5px; font-weight: 600; cursor: pointer; text-decoration: underline; }
.prh-empty { padding: 26px; text-align: center; color: var(--text-3); font-size: 12.5px; background: #f8faf9; border: 1px dashed var(--line); }
.prh-tag { display: inline-flex; padding: 1px 7px; font-size: 11px; font-weight: 600; border: 1px solid transparent; white-space: nowrap; }
.prh-tag.high { color: #a93226; background: #fbe4e0; border-color: #e9b3ac; }
.prh-tag.medium { color: #a66a00; background: #fff1d6; border-color: #f0d39a; }
.prh-tag.low { color: var(--g-dark); background: var(--g-light); border-color: #cfe6d7; }
.prh-status { display: inline-flex; padding: 1px 7px; font-size: 11px; border: 1px solid var(--line); background: #f5f7f6; color: var(--text-2); white-space: nowrap; }
.prh-status.pending { color: #a66a00; background: #fff7e6; border-color: #f0d39a; }
.prh-status.help_requested { color: #a93226; background: #fdf1ef; border-color: #f0cdc8; }
.prh-status.handled { color: var(--g-dark); background: var(--g-light); border-color: #cfe6d7; }
.prh-status.closed,
.prh-status.no_action { color: var(--text-3); background: #f5f7f6; }
.prh-main { font-size: 12.5px; line-height: 1.6; color: var(--text); word-break: break-word; }
.prh-sub { margin-top: 3px; font-size: 11.5px; line-height: 1.55; color: var(--text-2); word-break: break-word; }
</style>
