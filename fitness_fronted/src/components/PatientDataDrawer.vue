<template>
  <el-drawer :model-value="modelValue" @update:model-value="$emit('update:modelValue', $event)" title="患者授权数据查看" size="640px">
    <div v-loading="loading" class="pd-wrap">
      <template v-if="detail">
        <div class="pd-head">
          <div class="pd-head-left">
            <strong>{{ detail.request?.patientName || '患者' }}</strong>
            <el-tag size="small" :type="detail.request?.status === 'completed' ? 'info' : 'success'">{{ detail.request?.statusText }}</el-tag>
          </div>
          <el-button v-if="detail.request?.id" size="small" type="primary" plain @click="goChat">
            {{ detail.request?.status === 'serving' ? '进入沟通' : '查看沟通记录' }}
          </el-button>
        </div>
        <p class="pd-note">
          申请 #{{ detail.request?.id }} · 当前授权范围：{{ detail.request?.authScope || '基本资料（含康复档案）' }}
          <template v-if="detail.windowStart && detail.windowEnd">
            · 数据窗口：{{ fmtDateTime(detail.windowStart) }} 至 {{ fmtDateTime(detail.windowEnd) }}
          </template>
        </p>
        <p v-if="detail.authRuleText" class="pd-rule">{{ detail.authRuleText }}</p>
        <p v-if="!detail.data?.aiSummaryAuthorized && detail.data?.aiSummaryNotice" class="pd-rule pd-rule--warn">
          {{ detail.data.aiSummaryNotice }}
        </p>

        <div v-if="detail.authItems?.length" class="pd-section">
          <div class="pd-title">授权明细 <span class="pd-title-sub">由患者控制，康复师只读</span></div>
          <div class="pd-auth-list">
            <div v-for="item in detail.authItems" :key="item.authType" class="pd-auth-item">
              <span>{{ item.authText }}</span>
              <span v-if="!item.revocable" class="pd-auth-state basic">默认授权 · 不可撤销</span>
              <span v-else-if="item.active" class="pd-auth-state active">已授权</span>
              <span v-else class="pd-auth-state revoked">
                已撤销{{ item.revokedAt ? ' · ' + fmtDateTime(item.revokedAt) : '' }}
              </span>
            </div>
          </div>
        </div>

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

        <div v-if="detail.data?.basic" class="pd-section">
          <div class="pd-title">
            当前康复档案
            <span class="pd-title-tag" :class="{ ok: detail.data.basic.profileCompleted }">
              {{ detail.data.basic.profileCompleted ? '核心必填已完善' : '待完善' }}
            </span>
          </div>
          <p v-if="detail.data.basic.rehabSummary" class="pd-summary">{{ detail.data.basic.rehabSummary }}</p>
          <p v-if="detail.data.basic.rehabStartDate" class="pd-week">起算日期：{{ detail.data.basic.rehabStartDate }} · {{ detail.data.basic.rehabStatusText }}</p>
          <p v-else class="pd-week">患者尚未填写受伤日期或手术日期，暂不计算康复周数。</p>
          <div class="pd-grid">
            <div><span>受伤部位</span><strong>{{ detail.data.basic.injuryPartText || '—' }}</strong></div>
            <div><span>康复阶段</span><strong>{{ detail.data.basic.rehabStageText || '—' }}</strong></div>
            <div><span>损伤类型</span><strong>{{ detail.data.basic.injuryType || '—' }}</strong></div>
            <div><span>受伤日期</span><strong>{{ detail.data.basic.injuryDate || '—' }}</strong></div>
            <div><span>手术日期</span><strong>{{ detail.data.basic.surgeryDate || '—' }}</strong></div>
            <div><span>档案完整度</span><strong>{{ detail.data.basic.completeness?.percent ?? 0 }}%</strong></div>
            <div class="span-2"><span>康复目标</span><strong>{{ detail.data.basic.rehabGoal || '—' }}</strong></div>
            <div class="span-2"><span>当前主要症状</span><strong>{{ detail.data.basic.currentSymptoms || '—' }}</strong></div>
            <div class="span-2"><span>禁忌事项</span><strong>{{ detail.data.basic.contraindications || '—' }}</strong></div>
            <div class="span-2"><span>过敏史</span><strong>{{ detail.data.basic.allergyHistory || '—' }}</strong></div>
          </div>
          <div v-if="!detail.data.basic.profileCompleted" class="pd-empty pd-not-auth">
            患者尚未完善受伤部位、损伤类型、康复阶段等核心康复档案信息
          </div>
        </div>

        <div class="pd-section">
          <div class="pd-title">运动记录 <span class="pd-title-sub">授权窗口内（提交前 30 天至{{ detail.request?.status === 'completed' ? '完成时间' : '当前' }}）</span></div>
          <template v-if="detail.data?.exercises">
            <el-table v-if="detail.data.exercises.length" :data="detail.data.exercises" border size="small">
              <el-table-column prop="exerciseDate" label="日期" width="98" />
              <el-table-column label="项目 / 训练反应" min-width="180">
                <template #default="{ row }">
                  <div class="cell-main">{{ row.exerciseType || '—' }}</div>
                  <div class="cell-sub">{{ exerciseLine(row) }}</div>
                  <div v-if="painLine(row)" class="cell-sub">{{ painLine(row) }}</div>
                </template>
              </el-table-column>
              <el-table-column label="强度 / 完成" width="96">
                <template #default="{ row }">
                  <div>{{ row.intensityText || '未填写' }}</div>
                  <div class="cell-sub">{{ row.completionStatusText || '未填写' }}</div>
                </template>
              </el-table-column>
              <el-table-column label="备注 / 停止原因" min-width="120">
                <template #default="{ row }">
                  <div v-if="row.stopReason" class="cell-sub">停止原因：{{ row.stopReason }}</div>
                  <div>{{ row.remark || '—' }}</div>
                </template>
              </el-table-column>
            </el-table>
            <div v-else class="pd-empty">授权窗口内暂无运动记录</div>
          </template>
          <div v-else class="pd-empty pd-not-auth">患者未授权或已撤销查看运动记录</div>
        </div>

        <div class="pd-section">
          <div class="pd-title">不适记录 <span class="pd-title-sub">授权窗口内（提交前 30 天至{{ detail.request?.status === 'completed' ? '完成时间' : '当前' }}）</span></div>
          <template v-if="detail.data?.discomforts">
            <el-table v-if="detail.data.discomforts.length" :data="detail.data.discomforts" border size="small">
              <el-table-column label="发生时间" width="108">
                <template #default="{ row }">{{ fmtDateTime(row.occurTime) || '—' }}</template>
              </el-table-column>
              <el-table-column label="部位 / 症状 / 程度" min-width="130">
                <template #default="{ row }">
                  <div class="cell-main">{{ row.bodyPart || '—' }}</div>
                  <div class="cell-sub">{{ row.symptomTypeText || '症状未填' }} · {{ row.severityText || '程度未填' }}</div>
                </template>
              </el-table-column>
              <el-table-column label="疼痛 / 持续 / 场景" width="120">
                <template #default="{ row }">
                  <div>{{ row.painScore != null ? `疼痛 ${row.painScore}/10` : '疼痛未记录' }}</div>
                  <div class="cell-sub">{{ row.durationMinutes != null ? `持续 ${row.durationMinutes} 分钟` : '持续时间未填' }}</div>
                  <div class="cell-sub">{{ row.triggerSceneText || '场景未填' }}</div>
                </template>
              </el-table-column>
              <el-table-column label="关联运动 / 描述" min-width="140">
                <template #default="{ row }">
                  <div v-if="row.linkedExerciseType" class="cell-sub">关联运动：{{ row.linkedExerciseType }}</div>
                  <div v-else-if="row.exerciseRecordId" class="cell-sub">已关联运动（未授权查看运动详情）</div>
                  <div v-if="row.description">{{ row.description }}</div>
                  <div v-if="row.remark" class="cell-sub">备注：{{ row.remark }}</div>
                  <span v-if="!row.linkedExerciseType && !row.exerciseRecordId && !row.description && !row.remark">—</span>
                </template>
              </el-table-column>
            </el-table>
            <div v-else class="pd-empty">授权窗口内暂无不适记录</div>
          </template>
          <div v-else class="pd-empty pd-not-auth">患者未授权或已撤销查看不适记录</div>
        </div>

        <div class="pd-section">
          <div class="pd-title">记录趋势 <span class="pd-title-sub">仅基于本次申请已授权且处于数据窗口内的记录</span></div>
          <div class="pd-trend-grid">
            <div class="pd-trend-card">
              <div class="pd-trend-head">运动记录</div>
              <template v-if="detail.data?.trends?.exercise">
                <div class="pd-trend-nums">
                  <div><strong>{{ detail.data.trends.exercise.count ?? 0 }}</strong><span>记录次数</span></div>
                  <div><strong>{{ detail.data.trends.exercise.days ?? 0 }}</strong><span>训练天数</span></div>
                  <div><strong>{{ detail.data.trends.exercise.totalDuration ?? 0 }}</strong><span>总时长(分钟)</span></div>
                  <div><strong>{{ detail.data.trends.exercise.avgPainAfter ?? '—' }}</strong><span>平均训练后疼痛</span></div>
                </div>
                <div v-if="detail.data.trends.exercise.painPoints?.length" class="pd-trend-points">
                  <div v-for="(p, i) in detail.data.trends.exercise.painPoints" :key="i" class="pd-trend-point">
                    <span class="pd-point-date">{{ p.date || '—' }}</span>
                    <span>{{ p.exerciseType || '训练' }}</span>
                    <span>疼痛 {{ p.painBefore ?? '—' }} → {{ p.painAfter }} · {{ p.duration ?? '—' }} 分钟</span>
                  </div>
                </div>
                <p v-else class="pd-trend-empty">暂无训练前后疼痛记录</p>
              </template>
              <div v-else class="pd-empty pd-not-auth">未授权或已撤销查看运动记录</div>
            </div>
            <div class="pd-trend-card">
              <div class="pd-trend-head">不适记录</div>
              <template v-if="detail.data?.trends?.discomfort">
                <div class="pd-trend-nums">
                  <div><strong>{{ detail.data.trends.discomfort.count ?? 0 }}</strong><span>记录次数</span></div>
                  <div><strong>{{ detail.data.trends.discomfort.avgPainScore ?? '—' }}</strong><span>平均疼痛评分</span></div>
                  <div><strong>{{ detail.data.trends.discomfort.maxPainScore ?? '—' }}</strong><span>最高疼痛评分</span></div>
                  <div><strong>{{ detail.data.trends.discomfort.moderateSevereCount ?? 0 }}</strong><span>中重度次数</span></div>
                </div>
                <div v-if="detail.data.trends.discomfort.painPoints?.length" class="pd-trend-points">
                  <div v-for="(p, i) in detail.data.trends.discomfort.painPoints" :key="i" class="pd-trend-point">
                    <span class="pd-point-date">{{ fmtDate(p.occurTime) || '—' }}</span>
                    <span>{{ p.bodyPart || '—' }} · {{ p.symptomTypeText || '症状未填' }}</span>
                    <span>疼痛 {{ p.painScore }}/10</span>
                  </div>
                </div>
                <p v-else class="pd-trend-empty">暂无疼痛评分记录</p>
              </template>
              <div v-else class="pd-empty pd-not-auth">未授权或已撤销查看不适记录</div>
            </div>
          </div>
          <p class="pd-week" style="margin-top:8px">趋势仅作康复沟通参考，不构成医疗诊断；完整记录列表与原始描述见上方表格。</p>
        </div>

        <div class="pd-section">
          <div class="pd-title">风险历史</div>
          <p class="pd-week">仅展示本次申请当前仍授权范围内（运动 / 不适记录）且在数据窗口内产生的风险预警，不含未授权记录及服务完成后新增的预警。</p>
          <template v-if="detail.data?.riskHistory">
            <el-button size="small" @click="riskVisible = true">
              查看风险历史（{{ detail.data.riskHistory.length }} 条）
            </el-button>
          </template>
          <div v-else class="pd-empty pd-not-auth">
            当前未授权或已撤销查看运动/不适记录，无法查看风险历史（仅可查看当前有效授权窗口内的数据）
          </div>
        </div>

        <div class="pd-section" data-section="stage-summary">
          <div class="pd-title">阶段总结</div>
          <template v-if="detail.data?.aiSummaryAuthorized">
            <p class="pd-week">{{ detail.data.aiSummaryNotice || '患者已授权查看阶段总结' }}</p>
            <template v-if="detail.data.stageSummaries && detail.data.stageSummaries.length">
              <div v-for="s in detail.data.stageSummaries" :key="s.id" class="pd-sum-item">
                <div class="pd-sum-head">
                  <strong>近{{ s.periodDays || '—' }}天 · {{ fmtDate(s.periodStart) }} 至 {{ fmtDate(s.periodEnd) }}</strong>
                  <span class="pd-sum-tags">
                    <el-tag size="small" :type="riskTagType(s.riskLevel)">{{ s.riskLevelText || '无风险事件' }}</el-tag>
                    <el-tag size="small" type="info">{{ s.generatedTypeText || '旧版总结' }}</el-tag>
                  </span>
                </div>
                <p class="pd-week">有效记录 {{ s.recordCount ?? 0 }} 条 · 更新于 {{ fmtDateTime(s.updatedAt || s.createdAt) }}</p>
                <p v-if="s.metrics" class="pd-sum-metrics">{{ summaryMetricsLine(s) }}</p>
                <div class="pd-sum-content">{{ s.content }}</div>
              </div>
            </template>
            <div v-else class="pd-empty">患者暂未生成阶段总结</div>
          </template>
          <div v-else class="pd-empty pd-not-auth">{{ detail.data?.aiSummaryNotice || '患者未授权或已撤销查看阶段总结' }}</div>
        </div>

        <div class="pd-section">
          <div class="pd-title">
            指导历史
            <span class="pd-title-sub">
              {{ detail.guidanceEditable ? '服务中，可在求助处理或我的患者中更新指导建议' : '已只读，历史版本保留' }}
            </span>
          </div>
          <template v-if="detail.guidanceVersions && detail.guidanceVersions.length">
            <div v-for="g in detail.guidanceVersions" :key="g.id" class="pd-guide-item">
              <div class="pd-guide-head">
                <strong>第 {{ g.versionNo }} 版</strong>
                <span>{{ fmtDateTime(g.updatedAt || g.createdAt) }}</span>
              </div>
              <p>{{ g.content }}</p>
            </div>
          </template>
          <div v-else class="pd-empty">暂无指导建议</div>
        </div>

        <div v-if="detail.request?.description" class="pd-section">
          <div class="pd-title">求助描述</div>
          <p class="pd-desc">{{ detail.request.description }}</p>
        </div>
      </template>
      <div v-else-if="!loading" class="pd-empty">暂无数据</div>
    </div>

    <PatientRiskHistoryDialog
      v-model="riskVisible"
      :patient-id="detail?.request?.patientId"
      :patient-name="detail?.request?.patientName"
      :alerts="detail?.data?.riskHistory || []"
      scope-text="本次申请授权范围"
    />
  </el-drawer>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getTherapistPatientData } from '../api/therapist'
import { fmtDateTime, fmtDate } from '../utils/format'
import PatientRiskHistoryDialog from './PatientRiskHistoryDialog.vue'

const router = useRouter()

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  requestId: { type: [Number, String], default: null }
})

const loading = ref(false)
const detail = ref(null)
const riskVisible = ref(false)
const emit = defineEmits(['update:modelValue'])

function goChat() {
  const id = detail.value?.request?.id
  if (!id) return
  emit('update:modelValue', false)
  router.push({ path: '/therapist/chat', query: { requestId: id } })
}

function exerciseLine(row) {
  const parts = []
  if (row.duration != null) parts.push(`${row.duration} 分钟`)
  if (row.sets != null) parts.push(`${row.sets} 组`)
  if (row.reps != null) parts.push(`每组 ${row.reps} 次`)
  return parts.length ? parts.join(' · ') : '时长/组次未填'
}

function painLine(row) {
  const parts = []
  if (row.painBefore != null || row.painAfter != null) {
    parts.push(`疼痛 ${row.painBefore ?? '—'} → ${row.painAfter ?? '—'}`)
  }
  if (row.rpe != null) parts.push(`疲劳 ${row.rpe}/10`)
  return parts.join(' · ')
}

function riskTagType(level) {
  if (level === 'high') return 'danger'
  if (level === 'medium') return 'warning'
  if (level === 'low') return 'success'
  return 'info'
}

function summaryMetricsLine(s) {
  const m = s.metrics || {}
  const parts = [
    `运动 ${m.exerciseCount ?? 0} 次`,
    `训练 ${m.trainingDays ?? 0} 天`,
    `总时长 ${m.totalDuration ?? 0} 分钟`,
    `不适 ${m.discomfortCount ?? 0} 次`,
    `中重度不适 ${m.moderateSevereCount ?? 0} 次`,
    `风险事件 ${m.riskEventCount ?? 0} 次`
  ]
  if (m.avgPainAfter != null) parts.push(`平均训练后疼痛 ${m.avgPainAfter}`)
  return parts.join(' · ')
}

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
.pd-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.pd-head-left { display: flex; align-items: center; gap: 10px; }
.pd-head strong { font-size: 17px; }
.pd-auth-list { border: 1px solid var(--line); background: #f8faf9; }
.pd-auth-item { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 7px 11px; border-bottom: 1px solid var(--line); font-size: 12.5px; color: var(--text-2); }
.pd-auth-item:last-child { border-bottom: 0; }
.pd-auth-state { flex-shrink: 0; padding: 1px 7px; font-size: 11px; border: 1px solid var(--line); border-radius: 3px; }
.pd-auth-state.basic { color: var(--g-dark); background: var(--g-light); border-color: #cfe6d7; }
.pd-auth-state.active { color: var(--g-dark); background: #eef8f2; border-color: #cfe6d7; }
.pd-auth-state.revoked { color: #a66a00; background: #fff7e6; border-color: #f0d39a; }
.pd-trend-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.pd-trend-card { min-width: 0; padding: 10px 11px; background: #f8faf9; border: 1px solid var(--line); }
.pd-trend-head { font-size: 12.5px; font-weight: 600; color: var(--text); margin-bottom: 8px; }
.pd-trend-nums { display: grid; grid-template-columns: 1fr 1fr; gap: 6px 8px; margin-bottom: 8px; }
.pd-trend-nums > div { display: flex; flex-direction: column; padding: 5px 7px; background: #fff; border: 1px solid var(--line); }
.pd-trend-nums strong { font-size: 15px; color: var(--g-dark); line-height: 1.3; }
.pd-trend-nums span { margin-top: 2px; font-size: 10.5px; color: var(--text-3); }
.pd-trend-points { max-height: 132px; overflow-y: auto; border-top: 1px solid var(--line); padding-top: 6px; }
.pd-trend-point { display: flex; flex-direction: column; gap: 1px; padding: 4px 0; border-bottom: 1px dashed var(--line); font-size: 11.5px; line-height: 1.55; color: var(--text-2); }
.pd-trend-point:last-child { border-bottom: 0; }
.pd-point-date { font-weight: 600; color: var(--text); }
.pd-trend-empty { padding: 8px; text-align: center; font-size: 11.5px; color: var(--text-3); }
.pd-guide-item { padding: 9px 11px; margin-bottom: 8px; background: #f8faf9; border: 1px solid var(--line); border-radius: 4px; }
.pd-guide-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; font-size: 12px; color: var(--text-2); }
.pd-guide-head strong { color: var(--g-dark); }
.pd-guide-item p { margin-top: 4px; font-size: 12px; line-height: 1.75; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
@media (max-width: 700px) { .pd-trend-grid { grid-template-columns: 1fr; } }
.pd-note { font-size: 12px; color: var(--text-3); line-height: 1.7; margin: 8px 0 6px; }
.pd-rule { margin-bottom: 8px; padding: 7px 10px; font-size: 11.5px; line-height: 1.65; color: var(--g-dark); background: #f4faf6; border: 1px solid #d5ecdf; }
.pd-rule--warn { color: #8a5a00; background: #fff7e6; border-color: #f0d39a; }
.pd-title-sub { margin-left: 4px; font-size: 11px; font-weight: 400; color: var(--text-3); }
.pd-section { margin-bottom: 20px; }
.pd-title { display: flex; align-items: center; gap: 8px; font-size: 13.5px; font-weight: 600; color: var(--text); padding-left: 9px; border-left: 3px solid var(--g); margin-bottom: 10px; }
.pd-title-tag { padding: 1px 7px; border: 1px solid #f0d39a; border-radius: 2px; background: #fff7e6; color: #a66a00; font-size: 10.5px; font-weight: 400; }
.pd-title-tag.ok { border-color: #cfe6d7; background: var(--g-light); color: var(--g-dark); }
.pd-summary { margin-bottom: 6px; font-size: 13px; font-weight: 600; line-height: 1.7; color: var(--g-dark); word-break: break-word; }
.pd-week { margin-bottom: 10px; font-size: 11.5px; line-height: 1.7; color: var(--text-3); }
.pd-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px 16px; }
.pd-grid > div { background: #f8faf9; border: 1px solid var(--line); padding: 8px 12px; }
.pd-grid .span-2 { grid-column: 1 / -1; }
.pd-grid span { display: block; font-size: 11px; color: var(--text-3); margin-bottom: 3px; }
.pd-grid strong { font-size: 13px; font-weight: 500; color: var(--text); white-space: pre-wrap; word-break: break-word; }
.pd-empty { font-size: 12.5px; color: var(--text-3); padding: 14px; text-align: center; background: #f8faf9; border: 1px dashed var(--line); }
.pd-not-auth { color: #b3702a; background: #fdf9ec; border-color: #e5c76b; }
.pd-desc { font-size: 13px; line-height: 1.8; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
.pd-sum-item { padding: 10px 12px; margin-bottom: 10px; background: #f8faf9; border: 1px solid var(--line); }
.pd-sum-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap; }
.pd-sum-head strong { font-size: 12.5px; color: var(--text); }
.pd-sum-tags { display: inline-flex; gap: 6px; flex-wrap: wrap; }
.pd-sum-metrics { margin-bottom: 8px; font-size: 11.5px; line-height: 1.7; color: var(--g-dark); word-break: break-word; }
.pd-sum-content { max-height: 260px; overflow-y: auto; padding: 8px 10px; background: #fff; border: 1px solid var(--line); font-size: 12px; line-height: 1.8; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
.cell-main { font-size: 12.5px; line-height: 1.6; color: var(--text); word-break: break-word; }
.cell-sub { margin-top: 2px; font-size: 11.5px; line-height: 1.55; color: var(--text-2); word-break: break-word; }
</style>
