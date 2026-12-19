<template>
  <el-drawer :model-value="modelValue" @update:model-value="$emit('update:modelValue', $event)" title="患者授权数据查看" size="560px">
    <div v-loading="loading" class="pd-wrap">
      <template v-if="detail">
        <div class="pd-head">
          <strong>{{ detail.request?.patientName || '患者' }}</strong>
          <el-tag size="small" :type="detail.request?.status === 'completed' ? 'info' : 'success'">{{ detail.request?.statusText }}</el-tag>
        </div>
        <p class="pd-note">申请 #{{ detail.request?.id }} · 本次授权范围：{{ detail.request?.authScope || '基本资料' }} · 仅展示本次申请授权的数据（运动/不适记录限近 30 天）</p>

        <div v-if="detail.data?.basic" class="pd-section">
          <div class="pd-title">基本资料</div>
          <div class="pd-grid">
            <div><span>姓名</span><strong>{{ detail.data.basic.name || '—' }}</strong></div>
            <div><span>性别</span><strong>{{ detail.data.basic.gender || '—' }}</strong></div>
            <div><span>出生日期</span><strong>{{ detail.data.basic.birthDate || '—' }}</strong></div>
            <div><span>身高（cm）</span><strong>{{ detail.data.basic.height ?? '—' }}</strong></div>
            <div><span>体重（kg）</span><strong>{{ detail.data.basic.weight ?? '—' }}</strong></div>
            <div class="span-2"><span>既往病史</span><strong>{{ detail.data.basic.medicalHistory || '—' }}</strong></div>
          </div>
        </div>

        <div class="pd-section">
          <div class="pd-title">近 30 天运动记录</div>
          <template v-if="detail.data?.exercises">
            <el-table v-if="detail.data.exercises.length" :data="detail.data.exercises" border size="small">
              <el-table-column prop="exerciseDate" label="日期" width="100" />
              <el-table-column prop="exerciseType" label="项目" />
              <el-table-column prop="duration" label="时长(分)" width="80" />
              <el-table-column prop="intensity" label="强度" width="86" />
              <el-table-column prop="remark" label="备注" show-overflow-tooltip />
            </el-table>
            <div v-else class="pd-empty">近 30 天暂无运动记录</div>
          </template>
          <div v-else class="pd-empty pd-not-auth">患者未授权查看运动记录</div>
        </div>

        <div class="pd-section">
          <div class="pd-title">近 30 天不适记录</div>
          <template v-if="detail.data?.discomforts">
            <el-table v-if="detail.data.discomforts.length" :data="detail.data.discomforts" border size="small">
              <el-table-column prop="occurTime" label="发生时间" width="140">
                <template #default="{ row }">{{ fmtDateTime(row.occurTime) }}</template>
              </el-table-column>
              <el-table-column prop="bodyPart" label="部位" width="90" />
              <el-table-column prop="severity" label="程度" width="66" />
              <el-table-column prop="description" label="描述" show-overflow-tooltip />
            </el-table>
            <div v-else class="pd-empty">近 30 天暂无不适记录</div>
          </template>
          <div v-else class="pd-empty pd-not-auth">患者未授权查看不适记录</div>
        </div>

        <div v-if="detail.request?.description" class="pd-section">
          <div class="pd-title">求助描述</div>
          <p class="pd-desc">{{ detail.request.description }}</p>
        </div>
      </template>
      <div v-else-if="!loading" class="pd-empty">暂无数据</div>
    </div>
  </el-drawer>
</template>

<script setup>
import { ref, watch } from 'vue'
import { getTherapistPatientData } from '../api/therapist'
import { fmtDateTime } from '../utils/format'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  requestId: { type: [Number, String], default: null }
})
defineEmits(['update:modelValue'])

const loading = ref(false)
const detail = ref(null)

watch(() => [props.modelValue, props.requestId], async ([open, id]) => {
  if (!open || !id) return
  loading.value = true
  detail.value = null
  try {
    detail.value = await getTherapistPatientData(id)
  } catch (e) {
    detail.value = null
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.pd-wrap { min-height: 120px; }
.pd-head { display: flex; align-items: center; gap: 10px; }
.pd-head strong { font-size: 17px; }
.pd-note { font-size: 12px; color: var(--text-3); line-height: 1.7; margin: 8px 0 16px; }
.pd-section { margin-bottom: 20px; }
.pd-title { font-size: 13.5px; font-weight: 600; color: var(--text); padding-left: 9px; border-left: 3px solid var(--g); margin-bottom: 10px; }
.pd-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px 16px; }
.pd-grid > div { background: #f8faf9; border: 1px solid var(--line); padding: 8px 12px; }
.pd-grid .span-2 { grid-column: 1 / -1; }
.pd-grid span { display: block; font-size: 11px; color: var(--text-3); margin-bottom: 3px; }
.pd-grid strong { font-size: 13px; font-weight: 500; color: var(--text); white-space: pre-wrap; word-break: break-word; }
.pd-empty { font-size: 12.5px; color: var(--text-3); padding: 14px; text-align: center; background: #f8faf9; border: 1px dashed var(--line); }
.pd-not-auth { color: #b3702a; background: #fdf9ec; border-color: #e5c76b; }
.pd-desc { font-size: 13px; line-height: 1.8; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
</style>
