<template>
  <div class="score-scale" :class="{ 'has-error': !!error }">
    <div class="score-head">
      <span v-if="hasValue" class="score-current">已选：<strong>{{ modelValue }}</strong> 分</span>
      <span v-else class="score-current score-current--empty">未选择</span>
      <button v-if="clearable && hasValue" type="button" class="score-clear" @click="$emit('update:modelValue', null)">
        清除
      </button>
    </div>
    <div class="score-buttons" :style="{ gridTemplateColumns: `repeat(${values.length}, minmax(0, 1fr))` }">
      <button
        v-for="n in values"
        :key="n"
        type="button"
        class="score-btn"
        :class="{ active: modelValue === n }"
        :aria-pressed="modelValue === n"
        @click="$emit('update:modelValue', n)"
      >{{ n }}</button>
    </div>
    <div class="score-ends">
      <span>{{ lowLabel }}</span>
      <span>{{ midLabel }}</span>
      <span>{{ highLabel }}</span>
    </div>
    <p v-if="error" class="field-error">{{ error }}</p>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  modelValue: { type: Number, default: null },
  min: { type: Number, default: 0 },
  max: { type: Number, default: 10 },
  lowLabel: { type: String, default: '0 无痛' },
  midLabel: { type: String, default: '5 中度疼痛' },
  highLabel: { type: String, default: '10 最痛' },
  clearable: { type: Boolean, default: false },
  error: { type: String, default: '' }
})
defineEmits(['update:modelValue'])

const values = computed(() => {
  const list = []
  for (let n = props.min; n <= props.max; n++) list.push(n)
  return list
})
const hasValue = computed(() => props.modelValue !== null && props.modelValue !== undefined)
</script>

<style scoped>
.score-scale { min-width: 0; }
.score-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 6px; min-height: 20px; }
.score-current { font-size: 12px; color: var(--text-2); }
.score-current strong { color: var(--g-dark); font-size: 13px; }
.score-current--empty { color: var(--text-3); }
.score-clear { border: 0; background: none; padding: 0; color: var(--g-dark); font-size: 11px; cursor: pointer; }
.score-clear:hover { text-decoration: underline; }
.score-buttons { display: grid; gap: 4px; }
.score-btn { height: 30px; padding: 0; border: 1px solid var(--line); background: #fff; color: var(--text-2); font-family: inherit; font-size: 12px; cursor: pointer; }
.score-btn:hover { border-color: var(--g); color: var(--g-dark); }
.score-btn.active { background: var(--g); border-color: var(--g); color: #fff; font-weight: 600; }
.score-ends { display: flex; justify-content: space-between; gap: 6px; margin-top: 5px; font-size: 10.5px; line-height: 1.5; color: var(--text-3); }
.score-ends span:nth-child(2) { text-align: center; }
.score-ends span:last-child { text-align: right; }
.has-error .score-btn { border-color: #e3aaa4; }
.field-error { margin-top: 5px; font-size: 11.5px; line-height: 1.5; color: #c0392b; }
</style>
