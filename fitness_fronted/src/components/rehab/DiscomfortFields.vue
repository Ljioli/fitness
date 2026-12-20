<template>
  <div class="rehab-fields">
    <!-- 不适部位：常用部位快速选择 -->
    <div class="field">
      <label>不适部位 <span class="req">*</span></label>
      <div class="chip-grid" :class="{ 'has-error': !!errors.bodyPartCode }">
        <button
          v-for="o in options.bodyPartOptions || []"
          :key="o.code"
          type="button"
          class="chip"
          :class="{ active: model.bodyPartCode === o.code }"
          :aria-pressed="model.bodyPartCode === o.code"
          @click="selectPart(o.code)"
        >{{ o.name }}</button>
      </div>
      <p v-if="errors.bodyPartCode" class="field-error">{{ errors.bodyPartCode }}</p>
      <div v-if="model.bodyPartCode === 'other'" class="other-box" :class="{ 'has-error': !!errors.bodyPartOther }">
        <el-input
          v-model="model.bodyPartOther"
          maxlength="50"
          placeholder="请填写具体不适部位，如：右手腕"
          @input="clear('bodyPartOther')"
        />
        <p v-if="errors.bodyPartOther" class="field-error">{{ errors.bodyPartOther }}</p>
      </div>
    </div>

    <div class="field" :class="{ 'has-error': !!errors.occurTime }">
      <label>发生时间 <span class="req">*</span></label>
      <el-date-picker
        v-model="model.occurTime"
        type="datetime"
        value-format="YYYY-MM-DD HH:mm:ss"
        placeholder="请选择不适发生时间"
        :disabled-date="d => d.getTime() > Date.now()"
        style="width: 100%"
        @change="clear('occurTime')"
      />
      <p v-if="errors.occurTime" class="field-error">{{ errors.occurTime }}</p>
    </div>

    <div class="field-row">
      <div class="field" :class="{ 'has-error': !!errors.symptomType }">
        <label>症状类型 <span class="req">*</span></label>
        <el-select
          v-model="model.symptomType"
          placeholder="请选择症状类型"
          style="width: 100%"
          @change="clear('symptomType')"
        >
          <el-option v-for="o in options.symptomTypeOptions || []" :key="o.code" :label="o.name" :value="o.code" />
        </el-select>
        <p v-if="errors.symptomType" class="field-error">{{ errors.symptomType }}</p>
      </div>
      <div class="field">
        <label>严重程度 <span class="req">*</span></label>
        <div class="seg-group" :class="{ 'has-error': !!errors.severity }">
          <button
            v-for="o in options.severityOptions || []"
            :key="o.code"
            type="button"
            class="seg-btn"
            :class="{ active: model.severity === o.code }"
            :aria-pressed="model.severity === o.code"
            @click="pick('severity', o.code)"
          >{{ o.name }}</button>
        </div>
        <p v-if="errors.severity" class="field-error">{{ errors.severity }}</p>
      </div>
    </div>

    <div class="field">
      <label>疼痛评分（0-10） <span class="req">*</span></label>
      <ScoreScale
        v-model="model.painScore"
        :error="errors.painScore"
        low-label="0 无痛"
        mid-label="5 中度疼痛"
        high-label="10 最痛（难以忍受）"
        @update:model-value="clear('painScore')"
      />
    </div>

    <div class="field-row">
      <div class="field" :class="{ 'has-error': !!errors.durationMinutes }">
        <label>持续时间（分钟，选填）</label>
        <el-input-number
          v-model="model.durationMinutes"
          :min="0"
          :max="1440"
          :step="1"
          :step-strictly="true"
          :value-on-clear="null"
          controls-position="right"
          placeholder="如 30"
          style="width: 100%"
          @change="clear('durationMinutes')"
        />
        <p v-if="errors.durationMinutes" class="field-error">{{ errors.durationMinutes }}</p>
      </div>
      <div class="field" :class="{ 'has-error': !!errors.triggerScene }">
        <label>触发场景 <span class="req">*</span></label>
        <el-select
          v-model="model.triggerScene"
          placeholder="请选择触发场景"
          style="width: 100%"
          @change="clear('triggerScene')"
        >
          <el-option v-for="o in options.triggerSceneOptions || []" :key="o.code" :label="o.name" :value="o.code" />
        </el-select>
        <p v-if="errors.triggerScene" class="field-error">{{ errors.triggerScene }}</p>
      </div>
    </div>

    <div class="field" :class="{ 'has-error': !!errors.description }">
      <label>
        症状描述
        <span v-if="model.symptomType === 'other'" class="req">*（选择“其他症状”时必填）</span>
        <span v-else class="optional">（选填）</span>
      </label>
      <el-input
        v-model="model.description"
        type="textarea"
        :rows="3"
        maxlength="1000"
        show-word-limit
        placeholder="如：屈膝时髌骨下方隐痛，休息后缓解"
        @input="clear('description')"
      />
      <p v-if="errors.description" class="field-error">{{ errors.description }}</p>
    </div>

    <div class="field" :class="{ 'has-error': !!errors.remark }">
      <label>备注（选填）</label>
      <el-input
        v-model="model.remark"
        type="textarea"
        :rows="2"
        maxlength="500"
        show-word-limit
        placeholder="其他补充信息"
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

function selectPart(code) {
  props.model.bodyPartCode = code
  if (code !== 'other') props.model.bodyPartOther = ''
  clear('bodyPartCode')
  clear('bodyPartOther')
}

function pick(key, value) {
  props.model[key] = value
  clear(key)
}
</script>

<style scoped>
.rehab-fields { display: flex; flex-direction: column; gap: 14px; }
.field { min-width: 0; }
.field > label { display: block; margin-bottom: 6px; font-size: 12px; color: var(--text-2); }
.field-row { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.req { color: #c0392b; }
.optional { color: var(--text-3); }
.chip-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 6px; }
.chip { min-height: 32px; padding: 4px 8px; border: 1px solid var(--line); background: #fff; color: var(--text-2); font-family: inherit; font-size: 12px; line-height: 1.4; cursor: pointer; word-break: break-word; }
.chip:hover { border-color: var(--g); color: var(--g-dark); }
.chip.active { border-color: var(--g); background: var(--g-light); color: var(--g-dark); font-weight: 600; }
.chip-grid.has-error .chip { border-color: #e3aaa4; }
.seg-group { display: flex; gap: 6px; }
.seg-btn { flex: 1; min-height: 34px; padding: 4px 6px; border: 1px solid var(--line); background: #fff; color: var(--text-2); font-family: inherit; font-size: 12.5px; cursor: pointer; }
.seg-btn:hover { border-color: var(--g); color: var(--g-dark); }
.seg-btn.active { border-color: var(--g); background: var(--g-light); color: var(--g-dark); font-weight: 600; }
.seg-group.has-error .seg-btn { border-color: #e3aaa4; }
.other-box { margin-top: 8px; }
.field-error { margin-top: 5px; font-size: 11.5px; line-height: 1.5; color: #c0392b; }
.has-error :deep(.el-input__wrapper),
.has-error :deep(.el-textarea__inner),
.has-error :deep(.el-select__wrapper) { box-shadow: 0 0 0 1px #d96b5f inset !important; }
</style>
