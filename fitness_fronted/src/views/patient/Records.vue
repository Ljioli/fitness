<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">康复记录</div>
        <p class="page-sub">记录每一次运动与不适情况，作为阶段康复总结与康复师评估的依据</p>
      </div>
      <div class="head-actions">
        <el-button @click="openStandalone">单独记录不适</el-button>
        <el-button type="primary" @click="focusCheckin">今日打卡</el-button>
      </div>
    </div>

    <div class="sync-bar">
      记录同步提醒：您的「运动记录」与「不适记录」将用于阶段总结生成；当您向康复师发起求助申请并授权后，康复师可查看申请提交前 30 天及服务期间持续更新的对应记录（服务完成后不能查看完成后新增的数据，您可随时在求助详情撤销可选授权）。删除记录将影响阶段总结统计，请谨慎操作。
    </div>

    <div class="records-layout">
      <!-- 台账 -->
      <section class="timeline-panel">
        <div class="panel-head">
          <span>康复记录台账</span>
          <span class="panel-count">共 {{ total }} 条</span>
        </div>

        <div class="filter-bar">
          <el-date-picker
            v-model="filters.dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            unlink-panels
            style="width: 240px"
            @change="applyFilters"
          />
          <el-select v-model="filters.type" style="width: 122px" @change="applyFilters">
            <el-option label="全部类型" value="all" />
            <el-option label="运动记录" value="exercise" />
            <el-option label="不适记录" value="discomfort" />
          </el-select>
          <el-select v-model="filters.bodyPart" clearable placeholder="全部部位" style="width: 126px" @change="applyFilters">
            <el-option v-for="o in options.bodyPartOptions || []" :key="o.code" :label="o.name" :value="o.code" />
          </el-select>
          <button type="button" class="reset-btn" @click="resetFilters">重置筛选</button>
        </div>

        <div v-if="listError" class="list-error">
          <span>{{ listError }}</span>
          <button type="button" class="link-btn" @click="loadRecords">重试</button>
        </div>

        <div v-loading="loading" class="timeline">
          <div v-if="!loading && records.length === 0" class="record-empty">
            <template v-if="hasFilters">没有符合筛选条件的记录，可尝试重置筛选。</template>
            <template v-else>暂无康复记录，请在右侧完成今日打卡或单独记录不适。</template>
          </div>

          <div v-for="r in records" :key="recordKey(r)" class="timeline-item">
            <div class="time-col">
              <template v-if="r.recordType === 'exercise'">{{ fmtDate(r.exerciseDate) }}</template>
              <template v-else>{{ fmtDateTime(r.occurTime).slice(5, 16) || '时间未填' }}</template>
            </div>
            <div class="axis"><span class="dot" :class="r.recordType"></span></div>
            <div class="record-card">
              <div class="record-head">
                <strong v-if="r.recordType === 'exercise'">{{ r.exerciseType || '运动记录' }}</strong>
                <strong v-else>
                  {{ r.bodyPartText || r.bodyPart || '不适记录' }}{{ r.symptomTypeText ? ' · ' + r.symptomTypeText : '' }}
                </strong>
                <span class="type-pill" :class="r.recordType">{{ r.recordType === 'exercise' ? '运动' : '不适' }}</span>
                <span
                  v-if="r.riskLevel && r.alertStatus && r.alertStatus !== 'closed'"
                  class="risk-pill"
                  :class="r.riskLevel"
                >{{ r.riskLevelText || (r.riskLevel === 'high' ? '高风险' : r.riskLevel === 'medium' ? '中风险' : r.riskLevel === 'low' ? '低风险' : '风险') }}</span>
              </div>

              <!-- 运动记录内容 -->
              <template v-if="r.recordType === 'exercise'">
                <div class="kv-grid">
                  <span><em>时长</em>{{ r.duration != null ? r.duration + ' 分钟' : '未填写' }}</span>
                  <span><em>组数</em>{{ r.sets != null ? r.sets + ' 组' : '未填写' }}</span>
                  <span><em>每组次数</em>{{ r.reps != null ? r.reps + ' 次' : '未填写' }}</span>
                  <span><em>强度</em>{{ r.intensityText || '未填写' }}</span>
                  <span><em>完成情况</em>{{ r.completionStatusText || '未填写（旧记录）' }}</span>
                  <span><em>主观疲劳</em>{{ r.rpe != null ? r.rpe + ' / 10' : '未记录' }}</span>
                  <span><em>训练前疼痛</em>{{ r.painBefore != null ? r.painBefore + ' / 10' : '未记录' }}</span>
                  <span><em>训练后疼痛</em>{{ r.painAfter != null ? r.painAfter + ' / 10' : '未记录' }}</span>
                </div>
                <p v-if="r.stopReason" class="record-note"><em>未完成/停止原因：</em>{{ r.stopReason }}</p>
                <p v-if="r.remark" class="record-content">{{ r.remark }}</p>

                <div v-if="r.discomforts && r.discomforts.length" class="linked-box">
                  <button type="button" class="link-btn" @click="toggleExpand('e' + r.id)">
                    {{ isExpanded('e' + r.id) ? '收起' : '查看' }}关联不适（{{ r.discomforts.length }} 条）
                  </button>
                  <div v-if="isExpanded('e' + r.id)" class="linked-list">
                    <div v-for="d in r.discomforts" :key="d.id" class="linked-item">
                      <strong>{{ d.bodyPartText || d.bodyPart || '不适部位' }}{{ d.symptomTypeText ? ' · ' + d.symptomTypeText : '' }}</strong>
                      <span>程度：{{ d.severityText || '未填写' }} · 疼痛：{{ d.painScore != null ? d.painScore + ' / 10' : '未记录' }}</span>
                      <span v-if="d.durationMinutes != null">持续：{{ d.durationMinutes }} 分钟</span>
                      <span v-if="d.triggerSceneText">场景：{{ d.triggerSceneText }}</span>
                      <span v-if="d.description">描述：{{ d.description }}</span>
                    </div>
                  </div>
                </div>
                <div v-else-if="!filters.bodyPart" class="no-linked">本次运动未关联不适记录</div>
              </template>

              <!-- 不适记录内容 -->
              <template v-else>
                <div class="kv-grid">
                  <span><em>严重程度</em>{{ r.severityText || '未填写' }}</span>
                  <span><em>疼痛评分</em>{{ r.painScore != null ? r.painScore + ' / 10' : '未记录' }}</span>
                  <span><em>持续时间</em>{{ r.durationMinutes != null ? r.durationMinutes + ' 分钟' : '未记录' }}</span>
                  <span><em>触发场景</em>{{ r.triggerSceneText || '未填写' }}</span>
                  <span><em>发生时间</em>{{ fmtDateTime(r.occurTime) || '未填写' }}</span>
                  <span><em>记录来源</em>{{ r.source === 'ai_confirmed' ? 'AI 确认' : '手动记录' }}</span>
                </div>
                <p v-if="r.description" class="record-content">{{ r.description }}</p>
                <p v-if="r.remark" class="record-note"><em>备注：</em>{{ r.remark }}</p>
                <p v-if="r.linkedExercise" class="linked-exercise">
                  关联运动：{{ r.linkedExercise.exerciseType || '运动' }}（{{ fmtDate(r.linkedExercise.exerciseDate) }}）
                </p>
                <p v-else class="no-linked">独立不适记录（未关联运动）</p>
              </template>

              <div class="record-foot">
                <span v-if="r.updatedAt && fmtDateTime(r.updatedAt) !== fmtDateTime(r.createdAt)" class="record-time">
                  编辑于 {{ fmtDateTime(r.updatedAt) }}
                </span>
                <span class="record-time">记录于 {{ fmtDateTime(r.createdAt) }}</span>
                <div class="record-actions">
                  <button type="button" class="action-btn" @click="openEdit(r)">编辑</button>
                  <button
                    type="button"
                    class="action-btn del"
                    :disabled="deletingKey === recordKey(r)"
                    @click="removeRecord(r)"
                  >删除</button>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div v-if="total > 0" class="pagination-bar">
          <el-pagination
            background
            layout="total, sizes, prev, pager, next"
            :total="total"
            :current-page="filters.page"
            :page-size="filters.size"
            :page-sizes="[5, 10, 20]"
            @current-change="handlePageChange"
            @size-change="handleSizeChange"
          />
        </div>
      </section>

      <!-- 今日打卡 / 单独记录不适 -->
      <aside ref="formPanel" class="form-panel">
        <div class="panel-head">
          <span>{{ mode === 'checkin' ? '今日打卡' : '单独记录不适' }}</span>
          <span class="panel-count">{{ mode === 'checkin' ? '一次提交，保存运动与关联不适' : '非运动场景或补记' }}</span>
        </div>

        <div class="mode-switch">
          <button type="button" :class="{ active: mode === 'checkin' }" @click="switchMode('checkin')">今日打卡</button>
          <button type="button" :class="{ active: mode === 'discomfort' }" @click="switchMode('discomfort')">单独记录不适</button>
        </div>

        <div v-loading="optionsLoading" class="form-body">
          <!-- 提交/编辑后的风险反馈（模块4） -->
          <div v-if="riskFeedback" ref="riskCardRef" class="risk-card" :class="riskFeedback.riskLevel" role="alert">
            <div class="risk-head">
              <span class="risk-badge" :class="riskFeedback.riskLevel">{{ riskFeedback.riskLevelText || riskLevelLabel(riskFeedback.riskLevel) }}</span>
              <strong>{{ riskTitle(riskFeedback.riskLevel) }}</strong>
              <button type="button" class="risk-close" aria-label="收起风险提示" @click="riskFeedback = null">×</button>
            </div>
            <template v-if="riskFeedback.riskLevel === 'low'">
              <p class="risk-sug">{{ riskFeedback.suggestion }}</p>
            </template>
            <template v-else>
              <p class="risk-msg">{{ riskFeedback.riskMessage }}</p>
              <p class="risk-sug"><em>下一步建议：</em>{{ riskFeedback.suggestion }}</p>
              <ul v-if="riskFeedback.riskLevel === 'high'" class="risk-steps">
                <li>请立即暂停训练，不要继续进行当前动作或加重不适的活动</li>
                <li>尽快联系您的康复师说明本次情况，可通过下方“一键求助”提交</li>
                <li>如症状持续不缓解或进一步加重，请及时就医</li>
              </ul>
              <div class="risk-actions">
                <el-button
                  v-if="riskFeedback.alertStatus === 'pending' && riskFeedback.alertId"
                  type="danger"
                  size="small"
                  @click="openHelp(riskFeedback.alertId)"
                >一键求助</el-button>
                <span v-else-if="riskFeedback.alertStatus === 'help_requested'" class="risk-status-note">
                  已发起求助（{{ riskFeedback.alertStatusText || '已求助' }}），请在“我的求助”查看进度
                </span>
                <span v-else-if="riskFeedback.alertStatus === 'handled'" class="risk-status-note">
                  该风险提醒已由康复师处理
                </span>
                <span v-else-if="riskFeedback.alertStatus === 'closed'" class="risk-status-note">
                  来源记录已删除，该风险提醒已关闭
                </span>
                <router-link class="risk-link" to="/patient/requests">我的求助 →</router-link>
              </div>
            </template>
            <p class="risk-disclaimer">以上为基于记录规则的提示，不构成医学诊断或处方。</p>
          </div>

          <div v-if="optionsError" class="form-error-banner">
            <span>{{ optionsError }}</span>
            <button type="button" class="banner-retry" @click="loadOptions">重试</button>
          </div>
          <div v-if="submitError" class="form-error-banner">{{ submitError }}</div>

          <!-- 今日打卡流程 -->
          <template v-if="mode === 'checkin'">
            <div class="step-block" :class="{ 'has-error': !!choiceErrors.exerciseDone }">
              <div class="step-title"><span class="step-no">1</span>今天是否完成运动？</div>
              <div class="choice-row">
                <button type="button" class="choice-btn" :class="{ active: checkin.exerciseDone === true }" @click="setExerciseDone(true)">有运动</button>
                <button type="button" class="choice-btn" :class="{ active: checkin.exerciseDone === false }" @click="setExerciseDone(false)">今天没有运动（跳过）</button>
              </div>
              <p v-if="choiceErrors.exerciseDone" class="field-error">{{ choiceErrors.exerciseDone }}</p>
            </div>

            <div v-if="checkin.exerciseDone === true" class="step-content">
              <ExerciseFields
                :model="checkin.exercise"
                :options="options"
                :errors="exerciseErrors"
                @clear-error="k => clearError(exerciseErrors, k)"
              />
            </div>
            <div v-else-if="checkin.exerciseDone === false" class="skip-note">已跳过运动记录，可直接填写下方不适情况。</div>

            <div class="step-block" :class="{ 'has-error': !!choiceErrors.hasDiscomfort }">
              <div class="step-title"><span class="step-no">2</span>今天是否出现不适？</div>
              <div class="choice-row">
                <button type="button" class="choice-btn" :class="{ active: checkin.hasDiscomfort === true }" @click="setHasDiscomfort(true)">有不适</button>
                <button type="button" class="choice-btn" :class="{ active: checkin.hasDiscomfort === false }" @click="setHasDiscomfort(false)">没有不适（跳过）</button>
              </div>
              <p v-if="choiceErrors.hasDiscomfort" class="field-error">{{ choiceErrors.hasDiscomfort }}</p>
            </div>

            <div v-if="checkin.hasDiscomfort === true" class="step-content">
              <p v-if="checkin.exerciseDone === true" class="link-hint">本次不适将自动关联到上方填写的运动记录。</p>
              <DiscomfortFields
                :model="checkin.discomfort"
                :options="options"
                :errors="discomfortErrors"
                @clear-error="k => clearError(discomfortErrors, k)"
              />
            </div>
            <div v-else-if="checkin.hasDiscomfort === false" class="skip-note">已跳过不适记录。</div>

            <div v-if="checkin.exerciseDone === false && checkin.hasDiscomfort === false" class="skip-note skip-note--warn">
              今天既没有运动也没有不适，无需提交记录。如出现不适，请选择“有不适”后填写。
            </div>

            <el-button
              type="primary"
              class="submit-btn"
              :loading="submitting"
              :disabled="optionsLoading || !!optionsError"
              @click="submitCheckinForm"
            >{{ submitButtonText }}</el-button>
            <p class="form-note">一次打卡会在同一事务中保存运动与关联不适；任一项校验失败时不会写入半条记录。</p>
          </template>

          <!-- 单独记录不适 -->
          <template v-else>
            <div class="mode-tip">单独记录不适适用于非运动场景或补记，该记录不会关联到某次运动。</div>
            <DiscomfortFields
              :model="checkin.discomfort"
              :options="options"
              :errors="discomfortErrors"
              @clear-error="k => clearError(discomfortErrors, k)"
            />
            <el-button
              type="primary"
              class="submit-btn"
              :loading="submitting"
              :disabled="optionsLoading || !!optionsError"
              @click="submitStandalone"
            >提交不适记录</el-button>
            <p class="form-note">不适记录将用于阶段总结，并在授权后供康复师查看申请提交前 30 天及服务期间持续更新的数据。</p>
          </template>
        </div>
      </aside>
    </div>

    <!-- 一键求助弹窗（模块4） -->
    <RiskHelpDialog v-model="helpVisible" :alert-id="helpAlertId" @submitted="onHelpSubmitted" />

    <!-- 编辑记录弹窗 -->
    <el-dialog
      v-model="editVisible"
      :title="editType === 'exercise' ? '编辑运动记录' : '编辑不适记录'"
      width="680px"
      top="5vh"
      :close-on-click-modal="false"
      :close-on-press-escape="!editSubmitting"
      :show-close="!editSubmitting"
    >
      <div ref="editBodyRef" class="edit-body">
        <div v-if="editSubmitError" class="form-error-banner">{{ editSubmitError }}</div>
        <ExerciseFields
          v-if="editType === 'exercise'"
          :model="editModel"
          :options="options"
          :errors="editErrors"
          @clear-error="k => clearError(editErrors, k)"
        />
        <DiscomfortFields
          v-else
          :model="editModel"
          :options="options"
          :errors="editErrors"
          @clear-error="k => clearError(editErrors, k)"
        />
      </div>
      <template #footer>
        <el-button :disabled="editSubmitting" @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="editSubmitting" @click="submitEdit">保存修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getPatientRecords,
  getPatientRecordOptions,
  submitCheckin,
  addDiscomfortRecord,
  updateExerciseRecord,
  updateDiscomfortRecord,
  deleteExerciseRecord,
  deleteDiscomfortRecord
} from '../../api/patient'
import { fmtDate, fmtDateTime, todayStr, nowDateTimeStr } from '../../utils/format'
import ExerciseFields from '../../components/rehab/ExerciseFields.vue'
import DiscomfortFields from '../../components/rehab/DiscomfortFields.vue'
import RiskHelpDialog from '../../components/RiskHelpDialog.vue'

// ---------- 风险反馈（模块4） ----------
const riskFeedback = ref(null)
const riskCardRef = ref(null)
const helpVisible = ref(false)
const helpAlertId = ref(null)

function riskLevelLabel(level) {
  return ({ low: '低风险', medium: '中风险', high: '高风险' })[level] || '风险提示'
}

function riskTitle(level) {
  if (level === 'high') return '高风险提醒 · 请优先处理'
  if (level === 'medium') return '中风险提醒 · 请关注变化'
  return '低风险 · 记录已保存'
}

function applyRiskFeedback(data) {
  if (!data || !data.riskLevel) {
    riskFeedback.value = null
    return
  }
  riskFeedback.value = {
    riskLevel: data.riskLevel,
    riskLevelText: data.riskLevelText || riskLevelLabel(data.riskLevel),
    riskMessage: data.riskMessage || '',
    suggestion: data.suggestion || '',
    alertId: data.alertId ?? null,
    ruleCode: data.ruleCode || '',
    alertStatus: data.alertStatus || '',
    alertStatusText: data.alertStatusText || ''
  }
  nextTick(() => {
    if (riskCardRef.value?.scrollIntoView) {
      riskCardRef.value.scrollIntoView({ behavior: 'smooth', block: 'nearest' })
    }
  })
}

function openHelp(alertId) {
  if (!alertId) return
  helpAlertId.value = alertId
  helpVisible.value = true
}

async function onHelpSubmitted() {
  if (riskFeedback.value && riskFeedback.value.alertId) {
    riskFeedback.value = {
      ...riskFeedback.value,
      alertStatus: 'help_requested',
      alertStatusText: '已求助'
    }
  }
  await loadRecords()
}

// ---------- 选项 ----------
const optionsLoading = ref(true)
const optionsError = ref('')
const options = ref({
  exerciseOptions: [],
  intensityOptions: [],
  completionStatusOptions: [],
  bodyPartOptions: [],
  symptomTypeOptions: [],
  severityOptions: [],
  triggerSceneOptions: []
})

// ---------- 表单 ----------
const mode = ref('checkin')
const submitting = ref(false)
const formPanel = ref(null)
const submitError = ref('')
const choiceErrors = reactive({ exerciseDone: '', hasDiscomfort: '' })
const exerciseErrors = reactive({})
const discomfortErrors = reactive({})

function emptyExercise() {
  return {
    exerciseCode: '',
    exerciseOther: '',
    exerciseDate: todayStr(),
    duration: null,
    sets: null,
    reps: null,
    intensity: '',
    rpe: null,
    painBefore: null,
    painAfter: null,
    completionStatus: '',
    stopReason: '',
    remark: ''
  }
}

function emptyDiscomfort(withNow = false) {
  return {
    bodyPartCode: '',
    bodyPartOther: '',
    occurTime: withNow ? nowDateTimeStr() : '',
    symptomType: '',
    severity: '',
    painScore: null,
    durationMinutes: null,
    triggerScene: '',
    description: '',
    remark: ''
  }
}

const checkin = reactive({
  exerciseDone: null,
  hasDiscomfort: null,
  exercise: emptyExercise(),
  discomfort: emptyDiscomfort(false)
})

function resetCheckin() {
  checkin.exerciseDone = null
  checkin.hasDiscomfort = null
  checkin.exercise = emptyExercise()
  checkin.discomfort = emptyDiscomfort(false)
}

function resetStandalone() {
  checkin.exerciseDone = null
  checkin.hasDiscomfort = null
  checkin.exercise = emptyExercise()
  checkin.discomfort = emptyDiscomfort(true)
}

function clearErrors(obj) {
  Object.keys(obj).forEach(k => delete obj[k])
}

function clearError(obj, key) {
  if (obj[key]) obj[key] = ''
  if (obj === exerciseErrors || obj === discomfortErrors) submitError.value = ''
  if (obj === editErrors) editSubmitError.value = ''
}

function switchMode(next) {
  if (submitting.value || editSubmitting.value || mode.value === next) return
  mode.value = next
  clearErrors(exerciseErrors)
  clearErrors(discomfortErrors)
  choiceErrors.exerciseDone = ''
  choiceErrors.hasDiscomfort = ''
  submitError.value = ''
  if (next === 'checkin') resetCheckin()
  else resetStandalone()
}

function focusCheckin() {
  switchMode('checkin')
  scrollToForm()
}

function openStandalone() {
  switchMode('discomfort')
  scrollToForm()
}

function scrollToForm() {
  nextTick(() => formPanel.value?.scrollIntoView({ behavior: 'smooth', block: 'start' }))
}

function setExerciseDone(value) {
  checkin.exerciseDone = value
  choiceErrors.exerciseDone = ''
  submitError.value = ''
  clearErrors(exerciseErrors)
}

function setHasDiscomfort(value) {
  checkin.hasDiscomfort = value
  choiceErrors.hasDiscomfort = ''
  submitError.value = ''
  clearErrors(discomfortErrors)
  if (value === true && !checkin.discomfort.occurTime) {
    checkin.discomfort.occurTime = nowDateTimeStr()
  }
}

const submitButtonText = computed(() => {
  if (checkin.exerciseDone === true && checkin.hasDiscomfort === true) return '提交今日打卡（运动 + 不适）'
  if (checkin.exerciseDone === true) return '提交今日打卡（运动）'
  if (checkin.hasDiscomfort === true) return '提交今日打卡（不适）'
  return '提交今日打卡'
})

// ---------- 选项加载 ----------
const OPTION_KEYS = [
  'exerciseOptions',
  'intensityOptions',
  'completionStatusOptions',
  'bodyPartOptions',
  'symptomTypeOptions',
  'severityOptions',
  'triggerSceneOptions'
]

async function loadOptions() {
  optionsLoading.value = true
  optionsError.value = ''
  try {
    const data = await getPatientRecordOptions()
    const next = {}
    OPTION_KEYS.forEach(k => {
      next[k] = Array.isArray(data?.[k]) ? data[k] : []
    })
    options.value = next
  } catch (e) {
    optionsError.value = '记录表单选项读取失败，请重试。'
  } finally {
    optionsLoading.value = false
  }
}

// ---------- 校验 ----------
function isBlank(v) {
  return v === null || v === undefined || String(v).trim() === ''
}

function isNil(v) {
  return v === null || v === undefined || v === ''
}

function validateExercise(ex, errs) {
  let ok = true
  const fail = (key, msg) => {
    if (!errs[key]) errs[key] = msg
    ok = false
  }

  if (isBlank(ex.exerciseCode)) {
    fail('exerciseCode', '请选择运动项目')
  } else if (ex.exerciseCode === 'other' && isBlank(ex.exerciseOther)) {
    fail('exerciseOther', '选择“其他运动”时请填写具体运动名称')
  }

  if (isBlank(ex.exerciseDate)) {
    fail('exerciseDate', '请选择运动日期')
  } else if (String(ex.exerciseDate) > todayStr()) {
    fail('exerciseDate', '运动日期不能晚于今天')
  }

  if (isNil(ex.duration)) {
    fail('duration', '请填写运动时长')
  } else {
    const n = Number(ex.duration)
    if (!Number.isInteger(n) || n < 1 || n > 600) fail('duration', '运动时长需为 1-600 分钟的整数')
  }

  if (!isNil(ex.sets)) {
    const n = Number(ex.sets)
    if (!Number.isInteger(n) || n < 1 || n > 999) fail('sets', '组数需为 1-999 的整数')
  }
  if (!isNil(ex.reps)) {
    const n = Number(ex.reps)
    if (!Number.isInteger(n) || n < 1 || n > 9999) fail('reps', '每组次数需为 1-9999 的整数')
  }

  if (isBlank(ex.intensity)) fail('intensity', '请选择运动强度')

  if (isBlank(ex.completionStatus)) {
    fail('completionStatus', '请选择完成情况')
  } else if (ex.completionStatus !== 'completed' && isBlank(ex.stopReason)) {
    fail('stopReason', '未完成或中途停止时请填写停止原因')
  }

  if (!isNil(ex.rpe)) {
    const n = Number(ex.rpe)
    if (!Number.isInteger(n) || n < 1 || n > 10) fail('rpe', '主观疲劳度需在 1-10 之间')
  }
  if (!isNil(ex.painBefore)) {
    const n = Number(ex.painBefore)
    if (!Number.isInteger(n) || n < 0 || n > 10) fail('painBefore', '训练前疼痛评分需在 0-10 之间')
  }
  if (!isNil(ex.painAfter)) {
    const n = Number(ex.painAfter)
    if (!Number.isInteger(n) || n < 0 || n > 10) fail('painAfter', '训练后疼痛评分需在 0-10 之间')
  }
  if (!isBlank(ex.remark) && String(ex.remark).length > 500) {
    fail('remark', '备注不能超过 500 字')
  }
  return ok
}

function validateDiscomfort(d, errs) {
  let ok = true
  const fail = (key, msg) => {
    if (!errs[key]) errs[key] = msg
    ok = false
  }

  if (isBlank(d.bodyPartCode)) {
    fail('bodyPartCode', '请选择不适部位')
  } else if (d.bodyPartCode === 'other' && isBlank(d.bodyPartOther)) {
    fail('bodyPartOther', '选择“其他部位”时请填写具体不适部位')
  }

  if (isBlank(d.occurTime)) {
    fail('occurTime', '请选择不适发生时间')
  } else {
    const time = new Date(String(d.occurTime).replace(' ', 'T'))
    if (Number.isNaN(time.getTime())) {
      fail('occurTime', '发生时间格式应为 yyyy-MM-dd HH:mm:ss')
    } else if (time.getTime() > Date.now() + 60000) {
      fail('occurTime', '发生时间不能晚于当前时间')
    }
  }

  if (isBlank(d.symptomType)) {
    fail('symptomType', '请选择症状类型')
  } else if (d.symptomType === 'other' && isBlank(d.description)) {
    fail('description', '选择“其他症状”时请填写症状描述')
  }

  if (isBlank(d.severity)) fail('severity', '请选择严重程度')

  if (isNil(d.painScore)) {
    fail('painScore', '请选择疼痛评分（0-10）')
  } else {
    const n = Number(d.painScore)
    if (!Number.isInteger(n) || n < 0 || n > 10) fail('painScore', '疼痛评分需在 0-10 之间')
  }

  if (!isNil(d.durationMinutes)) {
    const n = Number(d.durationMinutes)
    if (!Number.isInteger(n) || n < 0 || n > 1440) fail('durationMinutes', '持续时间需为 0-1440 分钟的整数')
  }

  if (isBlank(d.triggerScene)) fail('triggerScene', '请选择触发场景')

  if (!isBlank(d.description) && String(d.description).length > 1000) {
    fail('description', '症状描述不能超过 1000 字')
  }
  if (!isBlank(d.remark) && String(d.remark).length > 500) {
    fail('remark', '备注不能超过 500 字')
  }
  return ok
}

// ---------- 请求载荷 ----------
function exercisePayload(ex) {
  return {
    exerciseCode: ex.exerciseCode,
    exerciseOther: ex.exerciseCode === 'other' ? String(ex.exerciseOther || '').trim() : null,
    exerciseDate: ex.exerciseDate,
    duration: ex.duration,
    sets: ex.sets,
    reps: ex.reps,
    intensity: ex.intensity,
    rpe: ex.rpe,
    painBefore: ex.painBefore,
    painAfter: ex.painAfter,
    completionStatus: ex.completionStatus,
    stopReason: ex.completionStatus === 'completed' ? null : (String(ex.stopReason || '').trim() || null),
    remark: String(ex.remark || '').trim() || null
  }
}

function discomfortPayload(d) {
  return {
    bodyPartCode: d.bodyPartCode,
    bodyPartOther: d.bodyPartCode === 'other' ? String(d.bodyPartOther || '').trim() : null,
    occurTime: d.occurTime,
    symptomType: d.symptomType,
    severity: d.severity,
    painScore: d.painScore,
    durationMinutes: d.durationMinutes,
    triggerScene: d.triggerScene,
    description: String(d.description || '').trim() || null,
    remark: String(d.remark || '').trim() || null
  }
}

// ---------- 服务端错误映射到具体字段 ----------
const EXERCISE_KEYS = [
  'exerciseCode', 'exerciseOther', 'exerciseDate', 'duration', 'sets', 'reps', 'intensity',
  'rpe', 'painBefore', 'painAfter', 'completionStatus', 'stopReason', 'remark'
]
const DISCOMFORT_KEYS = [
  'bodyPartCode', 'bodyPartOther', 'occurTime', 'symptomType', 'severity', 'painScore',
  'durationMinutes', 'triggerScene', 'description', 'remark'
]
const KEYWORD_FIELDS = [
  { kw: '其他运动', key: 'exerciseOther', prefix: 'exercise' },
  { kw: '运动项目', key: 'exerciseCode', prefix: 'exercise' },
  { kw: '运动日期', key: 'exerciseDate', prefix: 'exercise' },
  { kw: '运动时长', key: 'duration', prefix: 'exercise' },
  { kw: '每组次数', key: 'reps', prefix: 'exercise' },
  { kw: '组数', key: 'sets', prefix: 'exercise' },
  { kw: '运动强度', key: 'intensity', prefix: 'exercise' },
  { kw: '完成情况', key: 'completionStatus', prefix: 'exercise' },
  { kw: '停止原因', key: 'stopReason', prefix: 'exercise' },
  { kw: '疲劳', key: 'rpe', prefix: 'exercise' },
  { kw: '训练前疼痛', key: 'painBefore', prefix: 'exercise' },
  { kw: '训练后疼痛', key: 'painAfter', prefix: 'exercise' },
  { kw: '其他部位', key: 'bodyPartOther', prefix: 'discomfort' },
  { kw: '不适部位', key: 'bodyPartCode', prefix: 'discomfort' },
  { kw: '发生时间', key: 'occurTime', prefix: 'discomfort' },
  { kw: '症状类型', key: 'symptomType', prefix: 'discomfort' },
  { kw: '不适程度', key: 'severity', prefix: 'discomfort' },
  { kw: '严重程度', key: 'severity', prefix: 'discomfort' },
  { kw: '疼痛评分', key: 'painScore', prefix: 'discomfort' },
  { kw: '持续时间', key: 'durationMinutes', prefix: 'discomfort' },
  { kw: '触发场景', key: 'triggerScene', prefix: 'discomfort' },
  { kw: '症状描述', key: 'description', prefix: 'discomfort' },
  { kw: '其他症状', key: 'description', prefix: 'discomfort' }
]

function applyServerError(err, targets, setBanner) {
  const msg = err?.message || err?.response?.data?.message || '提交失败，请稍后重试'
  setBanner(msg)
  const text = String(msg).trim()
  const match = text.match(/^([A-Za-z][A-Za-z0-9_.]*)\s*[:：]\s*(.+)$/)
  if (match) {
    const path = match[1]
    const detail = match[2].trim()
    if (path.includes('.')) {
      const [prefix, field] = path.split('.')
      const target = targets.find(t => t.prefix === prefix)
      if (target) {
        target.obj[field] = detail
        return
      }
    } else {
      const field = path
      const target = targets.find(t => t.prefix === 'exercise' && EXERCISE_KEYS.includes(field))
        || targets.find(t => t.prefix === 'discomfort' && DISCOMFORT_KEYS.includes(field))
        || (targets.length === 1 ? targets[0] : null)
      if (target) {
        target.obj[field] = detail
        return
      }
    }
  }
  for (const item of KEYWORD_FIELDS) {
    if (text.includes(item.kw)) {
      const target = targets.find(t => t.prefix === item.prefix)
      if (target) {
        target.obj[item.key] = text
        return
      }
    }
  }
}

function scrollFirstError(containerRef) {
  nextTick(() => {
    const el = containerRef?.value?.querySelector('.field-error, .form-error-banner')
    if (el?.scrollIntoView) el.scrollIntoView({ behavior: 'smooth', block: 'center' })
  })
}

// ---------- 提交：今日打卡 / 单独不适 ----------
async function submitCheckinForm() {
  if (submitting.value) return
  submitError.value = ''
  clearErrors(exerciseErrors)
  clearErrors(discomfortErrors)
  choiceErrors.exerciseDone = ''
  choiceErrors.hasDiscomfort = ''

  let ok = true
  if (checkin.exerciseDone === null) {
    choiceErrors.exerciseDone = '请选择今天是否完成运动'
    ok = false
  }
  if (checkin.hasDiscomfort === null) {
    choiceErrors.hasDiscomfort = '请选择今天是否出现不适'
    ok = false
  }

  if (checkin.exerciseDone === true) {
    const exerciseOk = validateExercise(checkin.exercise, exerciseErrors)
    if (!exerciseOk) ok = false
  }
  if (checkin.hasDiscomfort === true) {
    const discomfortOk = validateDiscomfort(checkin.discomfort, discomfortErrors)
    if (!discomfortOk) ok = false
  }

  if (checkin.exerciseDone === false && checkin.hasDiscomfort === false) {
    submitError.value = '今天既没有运动也没有不适，无需提交记录。如出现不适请选择“有不适”后填写。'
    scrollFirstError(formPanel)
    return
  }
  if (!ok) {
    if (!submitError.value) submitError.value = '请检查标红字段，补充完整后再提交。'
    scrollFirstError(formPanel)
    return
  }

  submitting.value = true
  try {
    const data = await submitCheckin({
      exerciseDone: checkin.exerciseDone,
      hasDiscomfort: checkin.hasDiscomfort,
      exercise: checkin.exerciseDone ? exercisePayload(checkin.exercise) : null,
      discomfort: checkin.hasDiscomfort ? discomfortPayload(checkin.discomfort) : null
    })
    applyRiskFeedback(data)
    ElMessage.success('今日打卡已保存')
    resetCheckin()
    await loadRecords()
  } catch (e) {
    applyServerError(
      e,
      [
        { prefix: 'exercise', obj: exerciseErrors },
        { prefix: 'discomfort', obj: discomfortErrors }
      ],
      m => { submitError.value = m }
    )
    scrollFirstError(formPanel)
  } finally {
    submitting.value = false
  }
}

async function submitStandalone() {
  if (submitting.value) return
  submitError.value = ''
  clearErrors(discomfortErrors)
  if (!validateDiscomfort(checkin.discomfort, discomfortErrors)) {
    if (!submitError.value) submitError.value = '请检查标红字段，补充完整后再提交。'
    scrollFirstError(formPanel)
    return
  }
  submitting.value = true
  try {
    const data = await addDiscomfortRecord(discomfortPayload(checkin.discomfort))
    applyRiskFeedback(data)
    ElMessage.success('不适记录已保存')
    resetStandalone()
    await loadRecords()
  } catch (e) {
    applyServerError(e, [{ prefix: 'discomfort', obj: discomfortErrors }], m => { submitError.value = m })
    scrollFirstError(formPanel)
  } finally {
    submitting.value = false
  }
}

// ---------- 列表筛选与分页 ----------
const loading = ref(true)
const listError = ref('')
const records = ref([])
const total = ref(0)
const expanded = reactive({})
let loadSeq = 0

const filters = reactive({
  dateRange: [],
  type: 'all',
  bodyPart: '',
  page: 1,
  size: 5
})

const hasFilters = computed(() => filters.type !== 'all'
  || !!filters.bodyPart
  || (Array.isArray(filters.dateRange) && filters.dateRange.length === 2))

function recordKey(r) {
  return `${r.recordType || r.type}-${r.id}`
}

function isExpanded(key) {
  return !!expanded[key]
}

function toggleExpand(key) {
  expanded[key] = !expanded[key]
}

async function loadRecords() {
  const seq = ++loadSeq
  loading.value = true
  listError.value = ''
  try {
    const range = Array.isArray(filters.dateRange) ? filters.dateRange : []
    const data = await getPatientRecords({
      startDate: range[0] || undefined,
      endDate: range[1] || undefined,
      type: filters.type,
      bodyPart: filters.bodyPart || undefined,
      page: filters.page,
      size: filters.size
    }) || {}
    if (seq !== loadSeq) return
    const fetchedPages = Number(data.pages || 0)
    if (filters.page > 1 && fetchedPages < filters.page) {
      filters.page = Math.max(1, fetchedPages)
      await loadRecords()
      return
    }
    records.value = Array.isArray(data.records) ? data.records : []
    total.value = Number(data.total || 0)
  } catch (e) {
    if (seq === loadSeq) listError.value = '记录列表读取失败，请稍后重试。'
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

function applyFilters() {
  filters.page = 1
  loadRecords()
}

function resetFilters() {
  filters.dateRange = []
  filters.type = 'all'
  filters.bodyPart = ''
  filters.page = 1
  loadRecords()
}

function handlePageChange(page) {
  filters.page = page
  loadRecords()
}

function handleSizeChange(size) {
  filters.size = size
  filters.page = 1
  loadRecords()
}

// ---------- 编辑 ----------
const editVisible = ref(false)
const editType = ref('exercise')
const editId = ref(null)
const editModel = ref(emptyExercise())
const editErrors = reactive({})
const editSubmitting = ref(false)
const editSubmitError = ref('')
const editBodyRef = ref(null)

function clearEditState() {
  editVisible.value = false
  editId.value = null
  editSubmitting.value = false
  editSubmitError.value = ''
  clearErrors(editErrors)
}

function resolveOptionCode(list, raw, text) {
  const arr = Array.isArray(list) ? list : []
  if (!isBlank(raw) && arr.some(o => o.code === raw)) return raw
  if (!isBlank(raw)) {
    const byRawName = arr.find(o => o.name === raw)
    if (byRawName) return byRawName.code
  }
  if (!isBlank(text)) {
    const byText = arr.find(o => o.name === text)
    if (byText) return byText.code
  }
  return ''
}

function toDateTimeInput(value) {
  if (!value) return ''
  let s = String(value).replace('T', ' ').replace(/\.\d+.*$/, '')
  if (s.length === 16) s += ':00'
  return s.slice(0, 19)
}

function openEdit(r) {
  const type = r.recordType || r.type
  editType.value = type
  editId.value = r.id
  clearErrors(editErrors)
  editSubmitError.value = ''

  if (type === 'exercise') {
    let code = resolveOptionCode(options.value.exerciseOptions, r.exerciseCode, r.exerciseType)
    let other = r.exerciseOther || ''
    if (!code && !isBlank(r.exerciseType)) {
      code = 'other'
      other = other || r.exerciseType
    }
    if (code === 'other' && !other && !isBlank(r.exerciseType) && r.exerciseType !== '其他运动') {
      other = r.exerciseType
    }
    editModel.value = {
      exerciseCode: code,
      exerciseOther: other,
      exerciseDate: r.exerciseDate || todayStr(),
      duration: r.duration ?? null,
      sets: r.sets ?? null,
      reps: r.reps ?? null,
      intensity: resolveOptionCode(options.value.intensityOptions, r.intensity, r.intensityText),
      rpe: r.rpe ?? null,
      painBefore: r.painBefore ?? null,
      painAfter: r.painAfter ?? null,
      completionStatus: resolveOptionCode(options.value.completionStatusOptions, r.completionStatus, r.completionStatusText),
      stopReason: r.stopReason || '',
      remark: r.remark || ''
    }
  } else {
    let bodyCode = resolveOptionCode(options.value.bodyPartOptions, r.bodyPartCode, r.bodyPartText || r.bodyPart)
    let bodyOther = r.bodyPartOther || ''
    if (!bodyCode && !isBlank(r.bodyPartText || r.bodyPart)) {
      bodyCode = 'other'
      bodyOther = bodyOther || r.bodyPartText || r.bodyPart
    }
    if (bodyCode === 'other' && !bodyOther) {
      bodyOther = r.bodyPartOther || r.bodyPart || ''
    }
    editModel.value = {
      bodyPartCode: bodyCode,
      bodyPartOther: bodyOther,
      occurTime: toDateTimeInput(r.occurTime) || nowDateTimeStr(),
      symptomType: resolveOptionCode(options.value.symptomTypeOptions, r.symptomType, r.symptomTypeText),
      severity: resolveOptionCode(options.value.severityOptions, r.severity, r.severityText),
      painScore: r.painScore ?? null,
      durationMinutes: r.durationMinutes ?? null,
      triggerScene: resolveOptionCode(options.value.triggerSceneOptions, r.triggerScene, r.triggerSceneText),
      description: r.description || '',
      remark: r.remark || ''
    }
  }
  editVisible.value = true
}

async function submitEdit() {
  if (editSubmitting.value) return
  editSubmitError.value = ''
  clearErrors(editErrors)
  const ok = editType.value === 'exercise'
    ? validateExercise(editModel.value, editErrors)
    : validateDiscomfort(editModel.value, editErrors)
  if (!ok) {
    editSubmitError.value = '请检查标红字段，补充完整后再保存。'
    scrollFirstError(editBodyRef)
    return
  }
  editSubmitting.value = true
  try {
    let data
    if (editType.value === 'exercise') {
      data = await updateExerciseRecord(editId.value, exercisePayload(editModel.value))
    } else {
      data = await updateDiscomfortRecord(editId.value, discomfortPayload(editModel.value))
    }
    applyRiskFeedback(data)
    ElMessage.success('记录已更新')
    clearEditState()
    await loadRecords()
  } catch (e) {
    applyServerError(e, [{ prefix: editType.value, obj: editErrors }], m => { editSubmitError.value = m })
    scrollFirstError(editBodyRef)
  } finally {
    editSubmitting.value = false
  }
}

// ---------- 删除（软删除，二次确认并提示影响阶段总结） ----------
const deletingKey = ref('')

async function removeRecord(r) {
  const type = r.recordType || r.type
  const title = type === 'exercise' ? (r.exerciseType || '运动') : (r.bodyPartText || r.bodyPart || '不适')
  const linkedCount = type === 'exercise' && Array.isArray(r.discomforts) ? r.discomforts.length : 0
  const linkedTip = linkedCount > 0 ? `该运动记录关联的 ${linkedCount} 条不适记录会一并删除；` : ''
  const content = `${linkedTip}删除后记录将标记为已删除且不再显示，并会影响阶段总结与康复师授权窗口内数据的统计口径（已生成的阶段总结不会自动重算，重新生成时将不再计入）。确认删除这条${type === 'exercise' ? '运动' : '不适'}记录「${title}」吗？`
  try {
    await ElMessageBox.confirm(content, '删除确认', {
      type: 'warning',
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
      distinguishCancelAndClose: true
    })
  } catch (e) {
    return
  }
  const key = recordKey(r)
  deletingKey.value = key
  try {
    if (type === 'exercise') await deleteExerciseRecord(r.id)
    else await deleteDiscomfortRecord(r.id)
    ElMessage.success('记录已删除')
    await loadRecords()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    deletingKey.value = ''
  }
}

onMounted(() => {
  loadOptions()
  loadRecords()
})
</script>

<style scoped>
.page-header { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; flex-wrap: wrap; margin-bottom: 16px; }
.page-header .page-title { margin-bottom: 0; }
.page-sub { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.head-actions { display: flex; gap: 10px; flex-wrap: wrap; }
.sync-bar { background: var(--g-light); border: 1px solid #cfe6d7; color: var(--g-dark); font-size: 12px; padding: 10px 14px; margin-bottom: 16px; line-height: 1.6; }
.records-layout { display: grid; grid-template-columns: minmax(0, 1fr) 430px; gap: 16px; align-items: start; }
.timeline-panel, .form-panel { background: #fff; border: 1px solid var(--line); min-width: 0; }
.panel-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; padding: 14px 16px; border-bottom: 1px solid var(--line); font-size: 14px; font-weight: 600; }
.panel-count { font-size: 12px; color: var(--text-3); font-weight: 400; }

/* 筛选与台账 */
.filter-bar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; padding: 12px 16px; border-bottom: 1px solid var(--line); }
.reset-btn { height: 32px; padding: 0 10px; border: 1px solid var(--line); background: #fff; color: var(--text-2); font-family: inherit; font-size: 12px; cursor: pointer; }
.reset-btn:hover { border-color: var(--g); color: var(--g-dark); }
.list-error { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin: 12px 16px 0; padding: 8px 10px; background: #fdf1ef; border: 1px solid #f0cdc8; color: #a93226; font-size: 12px; }
.timeline { padding: 16px; min-height: 160px; }
.record-empty { text-align: center; color: var(--text-3); font-size: 13px; line-height: 1.8; padding: 36px 10px; }
.timeline-item { display: grid; grid-template-columns: 86px 20px minmax(0, 1fr); }
.time-col { font-size: 11px; color: var(--text-3); padding-top: 8px; line-height: 1.5; }
.axis { position: relative; display: flex; justify-content: center; }
.axis::before { content: ''; position: absolute; top: 0; bottom: 0; width: 1px; background: var(--line); }
.dot { width: 9px; height: 9px; margin-top: 10px; background: var(--g); border: 2px solid #fff; box-shadow: 0 0 0 1px var(--g); z-index: 1; flex-shrink: 0; }
.dot.discomfort { background: #d98b3a; box-shadow: 0 0 0 1px #d98b3a; }
.record-card { min-width: 0; border: 1px solid var(--line); padding: 12px 14px; margin-bottom: 14px; }
.record-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.record-head strong { font-size: 13.5px; color: var(--text); word-break: break-word; }
.type-pill { font-size: 10.5px; padding: 1px 7px; border: 1px solid var(--g); color: var(--g); white-space: nowrap; }
.type-pill.discomfort { border-color: #d98b3a; color: #b3702a; }
.kv-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 6px 12px; margin: 10px 0; font-size: 12px; line-height: 1.65; color: var(--text-2); }
.kv-grid span { min-width: 0; word-break: break-word; }
.kv-grid em, .record-note em { font-style: normal; color: var(--text-3); margin-right: 5px; }
.record-content { font-size: 12.5px; color: var(--text-2); line-height: 1.75; margin: 8px 0 0; white-space: pre-wrap; word-break: break-word; }
.record-note { font-size: 12px; color: var(--text-2); line-height: 1.7; margin: 6px 0 0; white-space: pre-wrap; word-break: break-word; }
.linked-box { margin-top: 10px; padding-top: 8px; border-top: 1px dashed var(--line); }
.link-btn { border: 0; background: none; padding: 0; color: var(--g-dark); font-family: inherit; font-size: 12px; cursor: pointer; }
.link-btn:hover { text-decoration: underline; }
.linked-list { display: flex; flex-direction: column; gap: 8px; margin-top: 8px; }
.linked-item { display: flex; flex-direction: column; gap: 3px; padding: 8px 10px; background: #fbf8f3; border-left: 2px solid #d98b3a; font-size: 12px; line-height: 1.6; color: var(--text-2); word-break: break-word; }
.linked-item strong { font-size: 12.5px; color: var(--text); }
.linked-exercise { margin: 9px 0 0; padding: 6px 9px; background: var(--g-light); border-left: 2px solid var(--g); font-size: 12px; line-height: 1.6; color: var(--g-dark); word-break: break-word; }
.no-linked { margin-top: 8px; font-size: 11.5px; line-height: 1.6; color: var(--text-3); }
.record-foot { display: flex; align-items: center; gap: 6px 12px; flex-wrap: wrap; margin-top: 10px; padding-top: 8px; border-top: 1px solid var(--line); }
.record-time { font-size: 11px; color: var(--text-3); }
.record-actions { display: flex; align-items: center; gap: 12px; margin-left: auto; }
.action-btn { border: 0; background: none; padding: 0; color: var(--g-dark); font-family: inherit; font-size: 12px; cursor: pointer; }
.action-btn:hover { text-decoration: underline; }
.action-btn.del { color: #c0392b; }
.action-btn:disabled { opacity: .5; cursor: not-allowed; text-decoration: none; }
.pagination-bar { display: flex; justify-content: flex-end; padding: 12px 16px; border-top: 1px solid var(--line); overflow-x: auto; }

/* 表单 */
.mode-switch { display: flex; border-bottom: 1px solid var(--line); margin: 12px 16px 0; }
.mode-switch button { flex: 1; padding: 10px 8px; border: 0; background: none; font-family: inherit; font-size: 13px; color: var(--text-2); cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; }
.mode-switch button.active { color: var(--g-dark); border-bottom-color: var(--g); font-weight: 600; }
.form-body { padding: 16px; }
.form-error-banner { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; margin-bottom: 12px; padding: 9px 10px; background: #fdf1ef; border: 1px solid #f0cdc8; color: #a93226; font-size: 12px; line-height: 1.65; word-break: break-word; }
.banner-retry { flex-shrink: 0; border: 0; background: none; padding: 0; color: #a93226; font-family: inherit; font-size: 12px; font-weight: 600; cursor: pointer; text-decoration: underline; }
.step-block { margin-bottom: 12px; }
.step-title { display: flex; align-items: center; gap: 7px; margin-bottom: 8px; font-size: 13px; font-weight: 600; color: var(--text); }
.step-no { display: inline-flex; align-items: center; justify-content: center; width: 20px; height: 20px; flex-shrink: 0; background: var(--g-light); color: var(--g-dark); font-size: 11px; font-weight: 600; }
.choice-row { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.choice-btn { min-height: 36px; padding: 6px 8px; border: 1px solid var(--line); background: #fff; color: var(--text-2); font-family: inherit; font-size: 12.5px; cursor: pointer; line-height: 1.4; word-break: break-word; }
.choice-btn:hover { border-color: var(--g); color: var(--g-dark); }
.choice-btn.active { border-color: var(--g); background: var(--g-light); color: var(--g-dark); font-weight: 600; }
.step-block.has-error .choice-btn { border-color: #e3aaa4; }
.step-content { margin: 0 0 14px; padding: 12px; background: #fafcfb; border: 1px solid var(--line); }
.skip-note { margin-bottom: 12px; padding: 8px 10px; background: #f7faf8; border: 1px dashed #cfe6d7; color: var(--text-2); font-size: 12px; line-height: 1.6; }
.skip-note--warn { background: #fff8ea; border-color: #f0d39a; color: #8a5a00; }
.link-hint { margin: 0 0 10px; padding: 6px 8px; background: var(--g-light); color: var(--g-dark); font-size: 11.5px; line-height: 1.6; }
.mode-tip { margin-bottom: 12px; padding: 8px 10px; background: #f7faf8; border: 1px dashed #cfe6d7; color: var(--text-2); font-size: 12px; line-height: 1.6; }
.field-error { margin-top: 5px; font-size: 11.5px; line-height: 1.5; color: #c0392b; }
.submit-btn { width: 100%; margin-top: 14px; }
.form-note { font-size: 11px; color: var(--text-3); line-height: 1.6; margin-top: 10px; }

/* 编辑弹窗 */
.edit-body { max-height: 68vh; overflow: auto; padding: 2px 6px 2px 2px; }

@media (max-width: 1100px) {
  .records-layout { grid-template-columns: 1fr; }
}
@media (max-width: 640px) {
  .filter-bar :deep(.el-date-editor) { width: 100% !important; }
  .filter-bar :deep(.el-select) { flex: 1 1 130px; }
  .timeline { padding: 12px 10px; }
  .timeline-item { grid-template-columns: 68px 16px minmax(0, 1fr); }
  .kv-grid { grid-template-columns: 1fr; }
  .head-actions { width: 100%; }
  .head-actions .el-button { flex: 1; margin-left: 0; }
}
</style>
