<template>
  <el-dialog
    :model-value="modelValue"
    title="一键求助"
    width="620px"
    top="6vh"
    :close-on-click-modal="false"
    :close-on-press-escape="!submitting"
    :show-close="!submitting"
    @update:model-value="$emit('update:modelValue', $event)"
  >
    <div v-loading="loading" class="rh-body">
      <div v-if="loadError" class="rh-error">
        <span>{{ loadError }}</span>
        <button type="button" class="rh-link" @click="loadDraft">重试</button>
      </div>

      <template v-else-if="draft">
        <div class="rh-risk" :class="draft.riskLevel">
          <div class="rh-risk-head">
            <span class="rh-level" :class="draft.riskLevel">{{ draft.riskLevelText || '风险提示' }}</span>
            <strong>本次记录风险原因</strong>
          </div>
          <p class="rh-risk-msg">{{ draft.riskMessage }}</p>
          <p class="rh-risk-sug"><em>下一步建议：</em>{{ draft.suggestion }}</p>
          <p v-if="draft.sourceSummary" class="rh-risk-src"><em>关联记录：</em>{{ draft.sourceSummary }}</p>
        </div>

        <div v-if="draft.recentRecords && draft.recentRecords.length" class="rh-block">
          <div class="rh-block-title">最近记录（已自动带入求助描述）</div>
          <ul class="rh-recent">
            <li v-for="(r, idx) in draft.recentRecords" :key="idx">
              <span class="rh-recent-type" :class="r.recordType">{{ r.recordTypeText || (r.recordType === 'exercise' ? '运动' : '不适') }}</span>
              <span class="rh-recent-time">{{ r.time }}</span>
              <span class="rh-recent-summary">{{ r.summary }}</span>
            </li>
          </ul>
        </div>

        <div class="rh-block">
          <div class="rh-block-title">选择康复师</div>
          <el-select
            v-model="therapistId"
            placeholder="请选择要求助的康复师"
            style="width: 100%"
            :disabled="submitting || !availableTherapists.length"
          >
            <el-option
              v-for="t in (draft.therapists || [])"
              :key="t.id"
              :label="`${t.name || '康复师'}${t.title ? ' · ' + t.title : ''}${t.specialty ? ' · ' + t.specialty : ''}${t.hasActiveRequest ? '（已有进行中申请）' : ''}`"
              :value="t.id"
              :disabled="!!t.hasActiveRequest"
            />
          </el-select>
          <p v-if="!draft.therapists || !draft.therapists.length" class="rh-hint rh-hint--warn">
            暂无可求助的康复师，请稍后重试或前往“康复师列表”查看。
          </p>
          <p v-else-if="!availableTherapists.length" class="rh-hint rh-hint--warn">
            您与所有康复师均已有进行中的求助申请，请先前往“我的求助”查看进度。
          </p>
        </div>

        <div class="rh-block rh-form-row">
          <div>
            <div class="rh-block-title">问题类型</div>
            <el-select v-model="requestType" style="width: 100%" :disabled="submitting">
              <el-option label="训练疑问" value="training_question" />
              <el-option label="不适加重" value="discomfort_worsening" />
              <el-option label="计划调整" value="plan_adjustment" />
              <el-option label="复诊咨询" value="followup_consultation" />
              <el-option label="其他" value="other" />
            </el-select>
          </div>
          <div>
            <div class="rh-block-title">紧急程度</div>
            <el-select v-model="urgency" style="width: 100%" :disabled="submitting">
              <el-option label="普通" value="normal" />
              <el-option label="较急" value="urgent" />
              <el-option label="紧急" value="emergency" />
            </el-select>
          </div>
        </div>

        <div class="rh-block">
          <div class="rh-block-title">
            <span>求助描述</span>
            <span class="rh-count">{{ (description || '').length }}/1000</span>
          </div>
          <el-input
            v-model="description"
            type="textarea"
            :rows="6"
            maxlength="1000"
            show-word-limit
            :disabled="submitting"
            placeholder="已自动带入风险原因与最近记录，可根据实际情况补充后提交"
          />
        </div>

        <div class="rh-auth">
          <div class="rh-auth-title">确认授权范围（提交前请逐项确认）</div>
          <div class="rh-auth-row">
            <div class="rh-auth-text">
              <strong>基本资料（含当前康复档案）</strong>
              <p>姓名、性别、出生日期、身高体重、既往病史，以及当前康复档案信息</p>
            </div>
            <span class="rh-auth-fixed">必须授权</span>
          </div>
          <label class="rh-auth-row rh-auth-check">
            <el-checkbox v-model="exerciseAuth" :disabled="submitting" />
            <div class="rh-auth-text">
              <strong>运动记录（提交前 30 天及服务期间持续更新）</strong>
              <p>允许康复师查阅授权窗口内的运动项目、时长、强度、训练前后疼痛与备注（含本次风险来源记录），用于评估本次风险；可在求助详情随时撤销</p>
            </div>
          </label>
          <label class="rh-auth-row rh-auth-check">
            <el-checkbox v-model="discomfortAuth" :disabled="submitting" />
            <div class="rh-auth-text">
              <strong>不适记录（提交前 30 天及服务期间持续更新）</strong>
              <p>允许康复师查阅授权窗口内不适部位、程度、疼痛评分与描述（含本次风险来源记录），用于评估本次风险；可在求助详情随时撤销</p>
            </div>
          </label>
          <label class="rh-auth-row rh-auth-check">
            <el-checkbox v-model="aiSummaryAuth" :disabled="submitting" />
            <div class="rh-auth-text">
              <strong>阶段总结（可选）</strong>
              <p>允许康复师查看您已生成的阶段总结（统计周期、指标与正文），未生成时为空；可在求助详情随时撤销</p>
            </div>
          </label>
          <p class="rh-auth-rule">
            授权范围包含申请提交前 30 天及服务期间持续更新的数据；服务完成后康复师默认不能查看完成后新增的数据。撤销仅标记撤销时间并保留授权记录用于审计。
          </p>
          <label class="rh-confirm">
            <el-checkbox v-model="confirmed" :disabled="submitting" />
            <span>我已确认以上授权范围，同意将本次风险原因、建议与最近记录信息一并提交给所选康复师</span>
          </label>
        </div>

        <div v-if="aiSummaryAuth" class="rh-block">
          <div class="rh-block-title">关联阶段总结（可选）</div>
          <el-select v-model="summaryId" clearable placeholder="不关联阶段总结" style="width: 100%" :disabled="submitting">
            <el-option v-for="s in summaries" :key="s.id"
              :label="`近 ${s.periodDays} 天 · ${s.periodStart} 至 ${s.periodEnd}`" :value="s.id" />
          </el-select>
          <p v-if="!summaries.length" class="rh-hint">暂无可关联的阶段总结，可稍后在“阶段总结”生成。</p>
        </div>

        <p class="rh-foot-note">
          提交后该风险提醒状态将变为“已求助”；申请状态变为“待处理”，康复师受理前可在“我的求助”撤回（撤回后状态为“已撤回”，记录保留用于审计）。本系统仅做记录分级提示，不提供诊断或处方。
        </p>
      </template>
    </div>

    <template #footer>
      <el-button :disabled="submitting" @click="$emit('update:modelValue', false)">取消</el-button>
      <el-button
        type="danger"
        :loading="submitting"
        :disabled="loading || !draft || !canSubmit"
        @click="submit"
      >确认授权并提交求助</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getRiskHelpDraft, getPatientSummaries, createHelpRequest } from '../api/patient'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  alertId: { type: [Number, String], default: null }
})
const emit = defineEmits(['update:modelValue', 'submitted'])

const loading = ref(false)
const loadError = ref('')
const draft = ref(null)
const therapistId = ref(null)
const description = ref('')
const requestType = ref('discomfort_worsening')
const urgency = ref('normal')
const summaryId = ref(null)
const summaries = ref([])
const exerciseAuth = ref(true)
const discomfortAuth = ref(true)
const aiSummaryAuth = ref(true)
const confirmed = ref(false)
const submitting = ref(false)

watch(aiSummaryAuth, (val) => {
  if (!val) summaryId.value = null
})

const availableTherapists = computed(() =>
  (draft.value?.therapists || []).filter(t => !t.hasActiveRequest)
)

const canSubmit = computed(() =>
  !!therapistId.value
  && !!String(description.value || '').trim()
  && confirmed.value
)

async function loadDraft() {
  if (!props.alertId) return
  loading.value = true
  loadError.value = ''
  draft.value = null
  try {
    const data = await getRiskHelpDraft(props.alertId)
    draft.value = data || null
    if (!data) {
      loadError.value = '未获取到风险求助草稿，请稍后重试。'
      return
    }
    const available = (data.therapists || []).filter(t => !t.hasActiveRequest)
    const suggested = data.suggestedTherapistId
    if (suggested && available.some(t => t.id === suggested)) {
      therapistId.value = suggested
    } else if (available.length) {
      therapistId.value = available[0].id
    } else {
      therapistId.value = null
    }
    description.value = data.descriptionDraft || ''
    // 一键求助默认归类为“不适加重”，紧急程度按风险等级默认：高=紧急，中=较急，低=普通
    requestType.value = 'discomfort_worsening'
    urgency.value = data.riskLevel === 'high' ? 'emergency' : (data.riskLevel === 'medium' ? 'urgent' : 'normal')
    getPatientSummaries()
      .then(list => { summaries.value = Array.isArray(list) ? list : [] })
      .catch(() => { summaries.value = [] })
  } catch (e) {
    loadError.value = e?.message || '风险求助草稿读取失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

watch(() => [props.modelValue, props.alertId], ([open, id]) => {
  if (!open || !id) return
  exerciseAuth.value = true
  discomfortAuth.value = true
  aiSummaryAuth.value = true
  confirmed.value = false
  submitting.value = false
  therapistId.value = null
  description.value = ''
  requestType.value = 'discomfort_worsening'
  urgency.value = 'normal'
  summaryId.value = null
  summaries.value = []
  loadDraft()
})

async function submit() {
  if (submitting.value || !draft.value) return
  if (!therapistId.value) return ElMessage.warning('请选择要求助的康复师')
  const desc = String(description.value || '').trim()
  if (!desc) return ElMessage.warning('请填写求助描述')
  if (desc.length > 1000) return ElMessage.warning('求助描述不能超过1000字')
  if (!confirmed.value) return ElMessage.warning('请先勾选确认授权范围')
  const authTypes = ['basic']
  if (exerciseAuth.value) authTypes.push('exercise')
  if (discomfortAuth.value) authTypes.push('discomfort')
  if (aiSummaryAuth.value) authTypes.push('ai_summary')
  submitting.value = true
  try {
    await createHelpRequest({
      therapistId: Number(therapistId.value),
      description: desc,
      requestType: requestType.value,
      urgency: urgency.value,
      summaryId: aiSummaryAuth.value && summaryId.value ? Number(summaryId.value) : null,
      authTypes,
      alertId: Number(draft.value.alertId || props.alertId),
      riskAlertId: Number(draft.value.alertId || props.alertId),
      riskAuthConfirmed: true
    })
    ElMessage.success('求助申请已提交，等待康复师受理')
    emit('submitted')
    emit('update:modelValue', false)
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.rh-body { min-height: 160px; }
.rh-error { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 12px; background: #fdf1ef; border: 1px solid #f0cdc8; color: #a93226; font-size: 12.5px; line-height: 1.6; }
.rh-link { border: 0; background: none; padding: 0; color: #a93226; font-family: inherit; font-size: 12.5px; font-weight: 600; cursor: pointer; text-decoration: underline; }
.rh-risk { padding: 12px 14px; border: 1px solid var(--line); border-left: 4px solid #d9a441; background: #fffaf0; margin-bottom: 14px; }
.rh-risk.high { border-left-color: #c0392b; background: #fdf3f1; border-color: #f0cdc8; }
.rh-risk.medium { border-left-color: #d98b3a; background: #fff8ec; border-color: #f0d9b5; }
.rh-risk-head { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.rh-risk-head strong { font-size: 13.5px; color: var(--text); }
.rh-level { display: inline-flex; align-items: center; padding: 2px 8px; font-size: 11px; font-weight: 600; border: 1px solid transparent; white-space: nowrap; }
.rh-level.high { color: #a93226; background: #fbe4e0; border-color: #e9b3ac; }
.rh-level.medium { color: #a66a00; background: #fff1d6; border-color: #f0d39a; }
.rh-level.low { color: var(--g-dark); background: var(--g-light); border-color: #cfe6d7; }
.rh-risk-msg { font-size: 13px; line-height: 1.75; color: var(--text); word-break: break-word; }
.rh-risk-sug, .rh-risk-src { margin-top: 6px; font-size: 12.5px; line-height: 1.7; color: var(--text-2); word-break: break-word; }
.rh-risk-sug em, .rh-risk-src em { font-style: normal; color: var(--text-3); margin-right: 4px; }
.rh-block { margin-bottom: 14px; }
.rh-block-title { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 7px; font-size: 12.5px; font-weight: 600; color: var(--text); }
.rh-count { font-size: 11px; font-weight: 400; color: var(--text-3); }
.rh-recent { display: flex; flex-direction: column; gap: 6px; padding: 10px 12px; background: #f8faf9; border: 1px solid var(--line); }
.rh-recent li { display: flex; align-items: flex-start; gap: 8px; flex-wrap: wrap; font-size: 12px; line-height: 1.6; color: var(--text-2); word-break: break-word; }
.rh-recent-type { flex-shrink: 0; padding: 0 6px; border: 1px solid var(--g); color: var(--g-dark); font-size: 11px; }
.rh-recent-type.discomfort { border-color: #d98b3a; color: #b3702a; }
.rh-recent-time { flex-shrink: 0; color: var(--text-3); }
.rh-recent-summary { flex: 1; min-width: 160px; }
.rh-hint { margin-top: 6px; font-size: 12px; line-height: 1.6; color: var(--text-3); }
.rh-hint--warn { color: #a93226; }
.rh-auth { padding: 12px 14px; background: #f4faf6; border: 1px solid #d5ecdf; margin-bottom: 10px; }
.rh-auth-title { font-size: 12.5px; font-weight: 600; color: var(--g-dark); margin-bottom: 6px; }
.rh-auth-row { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; padding: 9px 0; border-top: 1px solid #e1f0e7; }
.rh-auth-check { justify-content: flex-start; cursor: pointer; }
.rh-auth-text { flex: 1; min-width: 0; }
.rh-auth-text strong { display: block; font-size: 12.5px; color: var(--text); line-height: 1.5; }
.rh-auth-text p { margin-top: 3px; font-size: 11.5px; line-height: 1.55; color: var(--text-3); word-break: break-word; }
.rh-auth-fixed { flex-shrink: 0; padding: 2px 8px; font-size: 11px; color: var(--g-dark); background: var(--g-light); border: 1px solid #cfe6d7; white-space: nowrap; }
.rh-form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.rh-auth-rule { margin: 4px 0 8px; padding-top: 8px; border-top: 1px dashed #cfe6d7; font-size: 11px; line-height: 1.6; color: var(--g-dark); }
.rh-confirm { display: flex; align-items: flex-start; gap: 9px; margin-top: 4px; padding: 10px 12px; background: #fff7e6; border: 1px solid #f0d39a; cursor: pointer; }
.rh-confirm span { flex: 1; font-size: 12.5px; line-height: 1.6; color: #8a5a00; word-break: break-word; }
.rh-confirm :deep(.el-checkbox) { height: auto; }
.rh-foot-note { font-size: 11.5px; line-height: 1.65; color: var(--text-3); }
@media (max-width: 640px) {
  .rh-auth-row { flex-wrap: wrap; }
}
</style>
