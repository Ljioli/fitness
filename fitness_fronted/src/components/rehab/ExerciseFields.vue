<template>
  <div class="rehab-fields">
    <!-- 运动项目：常用项目快速选择 -->
    <div class="field">
      <label>运动项目 <span class="req">*</span></label>
      <div class="chip-grid" :class="{ 'has-error': !!errors.exerciseCode }">
        <button
          v-for="o in options.exerciseOptions || []"
          :key="o.code"
          type="button"
          class="chip"
          :class="{ active: model.exerciseCode === o.code }"
          :aria-pressed="model.exerciseCode === o.code"
          @click="selectExercise(o.code)"
        >{{ o.name }}</button>
      </div>
      <p v-if="errors.exerciseCode" class="field-error">{{ errors.exerciseCode }}</p>
      <div v-if="model.exerciseCode === 'other'" class="other-box" :class="{ 'has-error': !!errors.exerciseOther }">
        <el-input
          v-model="model.exerciseOther"
          maxlength="50"
          placeholder="请填写具体运动项目，如：椭圆机训练"
          @input="clear('exerciseOther')"
        />
        <p v-if="errors.exerciseOther" class="field-error">{{ errors.exerciseOther }}</p>
      </div>
    </div>

    <div class="field-row">
      <div class="field" :class="{ 'has-error': !!errors.exerciseDate }">
        <label>运动日期 <span class="req">*</span></label>
        <el-date-picker
          v-model="model.exerciseDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="请选择日期"
          :disabled-date="d => d.getTime() > Date.now()"
          style="width: 100%"
          @change="clear('exerciseDate')"
        />
        <p v-if="errors.exerciseDate" class="field-error">{{ errors.exerciseDate }}</p>
      </div>
      <div class="field" :class="{ 'has-error': !!errors.duration }">
        <label>运动时长（分钟） <span class="req">*</span></label>
        <el-input-number
          v-model="model.duration"
          :min="1"
          :max="600"
          :step="1"
          :step-strictly="true"
          :value-on-clear="null"
          controls-position="right"
          placeholder="如 30"
          style="width: 100%"
          @change="clear('duration')"
        />
        <p v-if="errors.duration" class="field-error">{{ errors.duration }}</p>
      </div>
    </div>

    <div class="field-row">
      <div class="field" :class="{ 'has-error': !!errors.sets }">
        <label>组数（选填）</label>
        <el-input-number
          v-model="model.sets"
          :min="1"
          :max="999"
          :step="1"
          :step-strictly="true"
          :value-on-clear="null"
          controls-position="right"
          placeholder="如 3"
          style="width: 100%"
          @change="clear('sets')"
        />
        <p v-if="errors.sets" class="field-error">{{ errors.sets }}</p>
      </div>
      <div class="field" :class="{ 'has-error': !!errors.reps }">
        <label>每组次数（选填）</label>
        <el-input-number
          v-model="model.reps"
          :min="1"
          :max="9999"
          :step="1"
          :step-strictly="true"
          :value-on-clear="null"
          controls-position="right"
          placeholder="如 12"
          style="width: 100%"
          @change="clear('reps')"
        />
        <p v-if="errors.reps" class="field-error">{{ errors.reps }}</p>
      </div>
    </div>

    <div class="field">
      <label>运动强度 <span class="req">*</span></label>
      <div class="seg-group" :class="{ 'has-error': !!errors.intensity }">
        <button
          v-for="o in options.intensityOptions || []"
          :key="o.code"
          type="button"
          class="seg-btn"
          :class="{ active: model.intensity === o.code }"
          :aria-pressed="model.intensity === o.code"
          @click="pick('intensity', o.code)"
        >{{ o.name }}</button>
      </div>
      <p v-if="errors.intensity" class="field-error">{{ errors.intensity }}</p>
    </div>

    <div class="field">
      <label>完成情况 <span class="req">*</span></label>
      <div class="seg-group" :class="{ 'has-error': !!errors.completionStatus }">
        <button
          v-for="o in options.completionStatusOptions || []"
          :key="o.code"
          type="button"
          class="seg-btn"
          :class="{ active: model.completionStatus === o.code }"
          :aria-pressed="model.completionStatus === o.code"
          @click="pick('completionStatus', o.code)"
        >{{ o.name }}</button>
      </div>
      <p v-if="errors.completionStatus" class="field-error">{{ errors.completionStatus }}</p>
      <div
        v-if="model.completionStatus && model.completionStatus !== 'completed'"
        class="other-box"
        :class="{ 'has-error': !!errors.stopReason }"
      >
        <el-input
          v-model="model.stopReason"
          maxlength="500"
          placeholder="请填写未完成或中途停止的原因"
          @input="clear('stopReason')"
        />
        <p v-if="errors.stopReason" class="field-error">{{ errors.stopReason }}</p>
      </div>
    </div>

    <div class="section-title">
      训练反应
      <span>选填；未测量请留空，不会默认记为 0 分</span>
    </div>

    <div class="field">
      <label>主观疲劳度（RPE，1-10）</label>
      <ScoreScale
        v-model="model.rpe"
        :min="1"
        :max="10"
        low-label="1 很轻松"
        mid-label="5 有些吃力"
        high-label="10 极限"
        clearable
        :error="errors.rpe"
        @update:model-value="clear('rpe')"
      />
    </div>

    <div class="field">
      <label>训练前疼痛评分（0-10）</label>
      <ScoreScale
        v-model="model.painBefore"
        :error="errors.painBefore"
        clearable
        low-label="0 无痛"
        mid-label="5 中度疼痛"
        high-label="10 最痛"
        @update:model-value="clear('painBefore')"
      />
    </div>

    <div class="field">
      <label>训练后疼痛评分（0-10）</label>
      <ScoreScale
        v-model="model.painAfter"
        :error="errors.painAfter"
        clearable
        low-label="0 无痛"
        mid-label="5 中度疼痛"
        high-label="10 最痛"
        @update:model-value="clear('painAfter')"
      />
    </div>

    <div class="field" :class="{ 'has-error': !!errors.remark }">
      <label>备注（选填）</label>
      <el-input
        v-model="model.remark"
        type="textarea"
        :rows="2"
        maxlength="500"
        show-word-limit
        placeholder="可记录训练感受、动作调整等"
        @input="clear('remark')"
      />
      <p v-if="errors.remark" class="field-error">{{ errors.remark }}</p>
    </div>
  </div>
</template>

<script setup>
import ScoreScale from './ScoreScale.vue'

const props = defineProps({
  model: { type: Object, required: true },
  options: { type: Object, default: () => ({}) },
  errors: { type: Object, default: () => ({}) }
})
const emit = defineEmits(['clear-error'])

function clear(key) {
  emit('clear-error', key)
}

function selectExercise(code) {
  props.model.exerciseCode = code
  if (code !== 'other') props.model.exerciseOther = ''
  clear('exerciseCode')
  clear('exerciseOther')
}

function pick(key, value) {
  props.model[key] = value
  if (key === 'completionStatus' && value === 'completed') props.model.stopReason = ''
  clear(key)
}
</script>

<style scoped>
.rehab-fields { display: flex; flex-direction: column; gap: 14px; }
.field { min-width: 0; }
.field > label { display: block; margin-bottom: 6px; font-size: 12px; color: var(--text-2); }
.field-row { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.req { color: #c0392b; }
.section-title { display: flex; align-items: baseline; gap: 8px; flex-wrap: wrap; padding-top: 4px; border-top: 1px dashed var(--line); font-size: 12.5px; font-weight: 600; color: var(--text); }
.section-title span { font-size: 11px; font-weight: 400; color: var(--text-3); }
.chip-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 6px; }
.chip { min-height: 32px; padding: 4px 6px; border: 1px solid var(--line); background: #fff; color: var(--text-2); font-family: inherit; font-size: 12px; line-height: 1.4; cursor: pointer; word-break: break-word; }
.chip:hover { border-color: var(--g); color: var(--g-dark); }
.chip.active { border-color: var(--g); background: var(--g-light); color: var(--g-dark); font-weight: 600; }
.chip-grid.has-error .chip { border-color: #e3aaa4; }
.seg-group { display: flex; gap: 6px; }
.seg-btn { flex: 1; min-height: 34px; padding: 4px 8px; border: 1px solid var(--line); background: #fff; color: var(--text-2); font-family: inherit; font-size: 12.5px; cursor: pointer; }
.seg-btn:hover { border-color: var(--g); color: var(--g-dark); }
.seg-btn.active { border-color: var(--g); background: var(--g-light); color: var(--g-dark); font-weight: 600; }
.seg-group.has-error .seg-btn { border-color: #e3aaa4; }
.other-box { margin-top: 8px; }
.field-error { margin-top: 5px; font-size: 11.5px; line-height: 1.5; color: #c0392b; }
.has-error :deep(.el-input__wrapper),
.has-error :deep(.el-textarea__inner) { box-shadow: 0 0 0 1px #d96b5f inset !important; }
</style>
