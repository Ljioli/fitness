<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">康复记录</div>
        <p class="page-sub">记录每一次运动与不适情况，作为 AI 阶段总结与康复师评估的依据</p>
      </div>
      <el-button type="primary" @click="showForm=true">+ 新增记录</el-button>
    </div>

    <div class="sync-bar">
      记录同步提醒：您的每日「运动记录」与「不适记录」将同步用于 AI 阶段总结与康复师评估。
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
        <div class="timeline">
          <div class="timeline-item" v-for="r in filtered" :key="r.id">
            <div class="time-col">{{ r.time }}</div>
            <div class="axis"><span class="dot" :class="r.typeClass"></span></div>
            <div class="record-card">
              <div class="record-head">
                <strong>{{ r.title }}</strong>
                <span class="type-pill" :class="r.typeClass">{{ r.type }}</span>
                <span v-if="r.aiMarked" class="ai-pill">AI 辅助标记</span>
                <span v-if="r.confirmed" class="confirmed">康复师已阅</span>
              </div>
              <p class="record-content">{{ r.content }}</p>
              <div class="record-foot">
                <span class="vas">VAS {{ r.vas }}/10</span>
                <span class="tag" v-for="tag in r.tags" :key="tag">{{ tag }}</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- 录入表单 -->
      <aside class="form-panel">
        <div class="panel-head">录入康复记录</div>
        <div class="form-switch">
          <button :class="{active: formType==='exercise'}" @click="formType='exercise'">运动记录</button>
          <button :class="{active: formType==='discomfort'}" @click="formType='discomfort'">不适记录</button>
        </div>
        <div class="form-body">
          <template v-if="formType==='exercise'">
            <div class="field"><label>运动项目</label><el-select v-model="exercise.name" placeholder="请选择" style="width:100%"><el-option v-for="e in exerciseOptions" :key="e" :label="e" :value="e" /></el-select></div>
            <div class="field"><label>持续时间（分钟）</label><el-input-number v-model="exercise.duration" :min="1" :max="300" style="width:100%" /></div>
          </template>
          <template v-else>
            <div class="field"><label>不适部位</label><el-select v-model="discomfort.part" placeholder="请选择" style="width:100%"><el-option v-for="p in parts" :key="p" :label="p" :value="p" /></el-select></div>
            <div class="field"><label>疼痛程度（VAS 0–10）</label>
              <div class="vas-scale">
                <button v-for="n in 11" :key="n" :class="{active: discomfort.vas===n-1}" @click="discomfort.vas=n-1">{{ n-1 }}</button>
              </div>
            </div>
          </template>
          <div class="field"><label>备注 / 自感症状</label><el-input v-model="note" type="textarea" :rows="3" placeholder="记录训练完成情况或身体感受" /></div>
          <div class="field checkbox-field"><el-checkbox v-model="done">已完成预定训练动作</el-checkbox></div>
          <el-button type="primary" style="width:100%" @click="submit">提交记录</el-button>
          <p class="form-note">提交后可随时在台账中查看，数据用于阶段性康复总结。</p>
        </div>
      </aside>
    </div>

    <el-dialog v-model="showForm" title="新增康复记录" width="480px">
      <div class="demo-dialog">请使用右侧「录入康复记录」表单填写并提交。当前为演示数据。</div>
      <template #footer><el-button type="primary" @click="showForm=false">知道了</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { rehabTimeline } from '../../api/mockData'

const active = ref('all')
const tabs = [
  { label: '全部记录', value: 'all' },
  { label: '运动记录', value: 'exercise' },
  { label: '不适记录', value: 'discomfort' }
]
const filtered = computed(() => active.value==='all' ? rehabTimeline : rehabTimeline.filter(r => r.typeClass===active.value))

const formType = ref('exercise')
const exercise = ref({ name: '', duration: 25 })
const discomfort = ref({ part: '', vas: 2 })
const note = ref('')
const done = ref(true)
const showForm = ref(false)
const exerciseOptions = ['膝关节屈伸练习', '股四头肌训练', '慢跑', '游泳', '平衡训练']
const parts = ['右膝外侧', '髌骨下方', '腰部', '踝关节', '肩关节']
function submit() { ElMessage.success('记录已提交（演示）'); note.value = '' }
</script>

<style>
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
.timeline { padding: 16px; }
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
.ai-pill { font-size: 10px; padding: 1px 7px; background: var(--g-light); color: var(--g-dark); }
.confirmed { font-size: 10px; color: var(--text-3); }
.record-content { font-size: 12px; color: var(--text-2); line-height: 1.7; margin: 8px 0; }
.record-foot { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
.vas { font-size: 11px; color: #b3702a; }
.tag { font-size: 10px; color: var(--text-2); background: #f5f7f6; padding: 2px 7px; }
.form-switch { display: flex; border-bottom: 1px solid var(--line); margin: 14px 16px 0; }
.form-switch button { flex: 1; padding: 10px; border: 0; background: none; font-size: 13px; color: var(--text-2); cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; }
.form-switch button.active { color: var(--g); border-bottom-color: var(--g); font-weight: 600; }
.form-body { padding: 16px; }
.field { margin-bottom: 14px; }
.field label { display: block; font-size: 12px; color: var(--text-2); margin-bottom: 6px; }
.vas-scale { display: flex; gap: 4px; flex-wrap: wrap; }
.vas-scale button { width: 27px; height: 27px; border: 1px solid var(--line); background: #fff; font-size: 11px; cursor: pointer; }
.vas-scale button.active { background: var(--g); color: #fff; border-color: var(--g); }
.checkbox-field { padding: 8px 0; }
.form-note { font-size: 11px; color: var(--text-3); line-height: 1.6; margin-top: 10px; }
.demo-dialog { font-size: 13px; color: var(--text-2); line-height: 1.7; }
@media (max-width: 1000px) { .records-layout { grid-template-columns: 1fr; } }
</style>
