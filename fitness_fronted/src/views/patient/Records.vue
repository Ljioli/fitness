<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">康复记录</div>
        <p class="page-sub">记录每一次运动与不适情况，作为阶段康复总结与康复师评估的依据</p>
      </div>
      <el-button type="primary" @click="focusForm">+ 新增记录</el-button>
    </div>

    <div class="sync-bar">
      记录同步提醒：您的「运动记录」与「不适记录」将用于阶段总结生成；当您向康复师发起求助申请并授权后，康复师可查看近 30 天对应记录。
    </div>

    <div class="records-layout">
      <!-- 时间轴 -->
      <section class="timeline-panel">
        <div class="panel-head">
          <span>康复记录台账</span>
          <span class="panel-count">共 {{ filtered.length }} 条</span>
        </div>
        <div class="record-tabs">
          <button v-for="t in tabs" :key="t.value" :class="{active: active===t.value}" @click="active=t.value">{{ t.label }}</button>
        </div>
        <div v-loading="loading" class="timeline">
          <div v-if="!loading && filtered.length === 0" class="record-empty">暂无记录，请在右侧表单录入</div>
          <div class="timeline-item" v-for="r in filtered" :key="r.key">
            <div class="time-col">{{ r.timeText }}</div>
            <div class="axis"><span class="dot" :class="r.typeClass"></span></div>
            <div class="record-card">
              <div class="record-head">
                <strong>{{ r.title }}</strong>
                <span class="type-pill" :class="r.typeClass">{{ r.typeText }}</span>
              </div>
              <p class="record-content">{{ r.content }}</p>
              <div class="record-foot">
                <span v-if="r.extra" class="vas">{{ r.extra }}</span>
                <span class="tag" v-for="tag in r.tags" :key="tag">{{ tag }}</span>
                <button class="del-btn" :disabled="deletingKey===r.key" @click="removeRecord(r)">删除</button>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- 录入表单 -->
      <aside class="form-panel" ref="formPanel">
        <div class="panel-head">录入康复记录</div>
        <div class="form-switch">
          <button :class="{active: formType==='exercise'}" @click="formType='exercise'">运动记录</button>
          <button :class="{active: formType==='discomfort'}" @click="formType='discomfort'">不适记录</button>
        </div>
        <div class="form-body">
          <template v-if="formType==='exercise'">
            <div class="field">
              <label>运动项目</label>
              <el-select v-model="exercise.exerciseType" placeholder="请选择或输入" filterable allow-create default-first-option style="width:100%">
                <el-option v-for="e in exerciseOptions" :key="e" :label="e" :value="e" />
              </el-select>
            </div>
            <div class="field">
              <label>运动日期</label>
              <el-date-picker v-model="exercise.exerciseDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" :disabled-date="d => d.getTime() > Date.now()" style="width:100%" />
            </div>
            <div class="field">
              <label>持续时间（分钟）</label>
              <el-input-number v-model="exercise.duration" :min="1" :max="600" style="width:100%" />
            </div>
            <div class="field">
              <label>运动强度</label>
              <el-select v-model="exercise.intensity" placeholder="请选择" clearable style="width:100%">
                <el-option v-for="i in intensities" :key="i" :label="i" :value="i" />
              </el-select>
            </div>
            <div class="field">
              <label>备注</label>
              <el-input v-model="exercise.remark" type="textarea" :rows="3" maxlength="500" placeholder="记录训练完成情况或身体感受" />
            </div>
            <el-button type="primary" style="width:100%" :loading="submitting" @click="submitExercise">提交运动记录</el-button>
          </template>
          <template v-else>
            <div class="field">
              <label>不适部位</label>
              <el-select v-model="discomfort.bodyPart" placeholder="请选择或输入" filterable allow-create default-first-option style="width:100%">
                <el-option v-for="p in parts" :key="p" :label="p" :value="p" />
              </el-select>
            </div>
            <div class="field">
              <label>发生时间</label>
              <el-date-picker v-model="discomfort.occurTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="选择时间" :disabled-date="d => d.getTime() > Date.now()" style="width:100%" />
            </div>
            <div class="field">
              <label>不适程度</label>
              <el-radio-group v-model="discomfort.severity">
                <el-radio-button v-for="s in severities" :key="s" :value="s">{{ s }}</el-radio-button>
              </el-radio-group>
            </div>
            <div class="field">
              <label>症状描述</label>
              <el-input v-model="discomfort.description" type="textarea" :rows="2" maxlength="1000" placeholder="如：屈膝时髌骨下方隐痛，持续数分钟" />
            </div>
            <div class="field">
              <label>备注</label>
              <el-input v-model="discomfort.remark" type="textarea" :rows="2" maxlength="500" placeholder="其他补充信息" />
            </div>
            <el-button type="primary" style="width:100%" :loading="submitting" @click="submitDiscomfort">提交不适记录</el-button>
          </template>
          <p class="form-note">提交后可随时在台账中查看或删除，数据用于阶段性康复总结生成。</p>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getPatientRecords, addExerciseRecord, addDiscomfortRecord, deleteExerciseRecord, deleteDiscomfortRecord } from '../../api/patient'
import { fmtDate, fmtDateTime, todayStr, nowDateTimeStr } from '../../utils/format'

const loading = ref(true)
const submitting = ref(false)
const deletingKey = ref('')
const active = ref('all')
const formPanel = ref(null)
const exercises = ref([])
const discomforts = ref([])

const tabs = [
  { label: '全部记录', value: 'all' },
  { label: '运动记录', value: 'exercise' },
  { label: '不适记录', value: 'discomfort' }
]
const exerciseOptions = ['膝关节屈伸练习', '股四头肌训练', '慢跑', '快走', '游泳', '平衡训练', '腘绳肌拉伸', '靠墙静蹲']
const intensities = ['低强度', '中等强度', '高强度']
const parts = ['右膝', '左膝', '髌骨下方', '腰部', '踝关节', '肩关节', '肘关节', '颈部']
const severities = ['轻度', '中度', '重度']

const formType = ref('exercise')
const exercise = ref({ exerciseType: '', exerciseDate: todayStr(), duration: 25, intensity: '中等强度', remark: '' })
const discomfort = ref({ bodyPart: '', occurTime: nowDateTimeStr(), severity: '轻度', description: '', remark: '' })

const allRecords = computed(() => {
  const ex = exercises.value.map(e => ({
    key: 'e' + e.id, id: e.id, type: 'exercise', typeClass: 'exercise', typeText: '运动记录',
    timeText: fmtDate(e.exerciseDate), title: e.exerciseType,
    content: e.remark || '已完成本次运动训练。',
    extra: `${e.duration || 0} 分钟`,
    sortKey: `${fmtDate(e.exerciseDate)} 00:00:00`,
    tags: [e.intensity].filter(Boolean).concat(`记录于 ${fmtDateTime(e.createdAt)}`)
  }))
  const dis = discomforts.value.map(d => ({
    key: 'd' + d.id, id: d.id, type: 'discomfort', typeClass: 'discomfort', typeText: '不适记录',
    timeText: fmtDateTime(d.occurTime).slice(5, 16), title: d.bodyPart,
    content: d.description || '记录了一次不适情况。',
    extra: `程度：${d.severity || '未填写'}`,
    sortKey: fmtDateTime(d.occurTime),
    tags: [d.remark].filter(Boolean).concat(`记录于 ${fmtDateTime(d.createdAt)}`)
  }))
  return [...ex, ...dis].sort((a, b) => b.sortKey.localeCompare(a.sortKey))
})
const filtered = computed(() => {
  if (active.value === 'all') return allRecords.value
  return allRecords.value.filter(r => r.typeClass === active.value)
})

async function load() {
  loading.value = true
  try {
    const data = await getPatientRecords()
    exercises.value = data?.exercise || []
    discomforts.value = data?.discomfort || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function focusForm() {
  nextTick(() => formPanel.value?.scrollIntoView({ behavior: 'smooth', block: 'start' }))
}

async function submitExercise() {
  if (!exercise.value.exerciseType) return ElMessage.warning('请选择或输入运动项目')
  if (!exercise.value.exerciseDate) return ElMessage.warning('请选择运动日期')
  if (!exercise.value.duration || exercise.value.duration < 1) return ElMessage.warning('持续时间至少 1 分钟')
  submitting.value = true
  try {
    await addExerciseRecord({
      exerciseType: exercise.value.exerciseType,
      exerciseDate: exercise.value.exerciseDate,
      duration: exercise.value.duration,
      intensity: exercise.value.intensity || null,
      remark: exercise.value.remark.trim() || null
    })
    ElMessage.success('运动记录已提交')
    exercise.value.remark = ''
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function submitDiscomfort() {
  if (!discomfort.value.bodyPart) return ElMessage.warning('请选择或输入不适部位')
  if (!discomfort.value.occurTime) return ElMessage.warning('请选择发生时间')
  submitting.value = true
  try {
    await addDiscomfortRecord({
      bodyPart: discomfort.value.bodyPart,
      occurTime: discomfort.value.occurTime,
      severity: discomfort.value.severity || null,
      description: discomfort.value.description.trim() || null,
      remark: discomfort.value.remark.trim() || null
    })
    ElMessage.success('不适记录已提交')
    discomfort.value.description = ''
    discomfort.value.remark = ''
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function removeRecord(r) {
  try {
    await ElMessageBox.confirm(`确认删除这条${r.typeText}「${r.title}」吗？`, '删除记录', {
      type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消'
    })
  } catch (e) { return }
  deletingKey.value = r.key
  try {
    if (r.type === 'exercise') await deleteExerciseRecord(r.id)
    else await deleteDiscomfortRecord(r.id)
    ElMessage.success('记录已删除')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    deletingKey.value = ''
  }
}

onMounted(load)
</script>

<style scoped>
.page-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; }
.page-sub { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.sync-bar { background: var(--g-light); border: 1px solid #cfe6d7; color: var(--g-dark); font-size: 12px; padding: 10px 14px; margin-bottom: 16px; line-height: 1.6; }
.records-layout { display: grid; grid-template-columns: 1fr 330px; gap: 16px; align-items: start; }
.timeline-panel, .form-panel { background: #fff; border: 1px solid var(--line); }
.panel-head { display: flex; align-items: center; justify-content: space-between; padding: 14px 16px; border-bottom: 1px solid var(--line); font-size: 14px; font-weight: 600; }
.panel-count { font-size: 12px; color: var(--text-3); font-weight: 400; }
.record-tabs { display: flex; border-bottom: 1px solid var(--line); }
.record-tabs button { border: 0; background: none; padding: 10px 16px; font-size: 13px; color: var(--text-2); cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; }
.record-tabs button.active { color: var(--g); border-bottom-color: var(--g); font-weight: 600; }
.timeline { padding: 16px; min-height: 120px; }
.timeline-item { display: grid; grid-template-columns: 90px 20px 1fr; gap: 0; }
.time-col { font-size: 11px; color: var(--text-3); padding-top: 6px; }
.axis { position: relative; display: flex; justify-content: center; }
.axis::before { content: ''; position: absolute; top: 0; bottom: 0; width: 1px; background: var(--line); }
.dot { width: 9px; height: 9px; margin-top: 8px; background: var(--g); border: 2px solid #fff; box-shadow: 0 0 0 1px var(--g); z-index: 1; }
.dot.discomfort { background: #d98b3a; box-shadow: 0 0 0 1px #d98b3a; }
.record-card { border: 1px solid var(--line); padding: 12px 14px; margin-bottom: 14px; }
.record-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.record-head strong { font-size: 13px; }
.type-pill { font-size: 10px; padding: 1px 7px; border: 1px solid var(--g); color: var(--g); }
.type-pill.discomfort { border-color: #d98b3a; color: #b3702a; }
.record-content { font-size: 12px; color: var(--text-2); line-height: 1.7; margin: 8px 0; white-space: pre-wrap; word-break: break-word; }
.record-foot { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
.vas { font-size: 11px; color: #b3702a; }
.tag { font-size: 10px; color: var(--text-2); background: #f5f7f6; padding: 2px 7px; }
.del-btn { margin-left: auto; border: 0; background: none; color: #c0392b; font-size: 11px; cursor: pointer; padding: 0; }
.del-btn:hover { text-decoration: underline; }
.del-btn:disabled { opacity: .5; cursor: not-allowed; }
.record-empty { text-align: center; color: var(--text-3); font-size: 13px; padding: 30px 0; }
.form-switch { display: flex; border-bottom: 1px solid var(--line); margin: 14px 16px 0; }
.form-switch button { flex: 1; padding: 10px; border: 0; background: none; font-size: 13px; color: var(--text-2); cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; }
.form-switch button.active { color: var(--g); border-bottom-color: var(--g); font-weight: 600; }
.form-body { padding: 16px; }
.field { margin-bottom: 14px; }
.field label { display: block; font-size: 12px; color: var(--text-2); margin-bottom: 6px; }
.form-note { font-size: 11px; color: var(--text-3); line-height: 1.6; margin-top: 10px; }
@media (max-width: 1000px) { .records-layout { grid-template-columns: 1fr; } }
</style>
