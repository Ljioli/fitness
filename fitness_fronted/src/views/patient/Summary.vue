<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">阶段康复总结</div>
        <p class="page-sub">基于近 14 天的运动记录、不适记录与康复师指导建议自动生成，每次生成独立保存</p>
      </div>
      <el-button type="primary" :loading="generating" @click="generate">生成阶段总结</el-button>
    </div>

    <div class="summary-layout">
      <!-- 左列 -->
      <div class="left-col">
        <section class="panel">
          <div class="panel-head">最近一次阶段总结<span class="panel-sub" v-if="latest">{{ periodText(latest) }}</span></div>
          <div v-loading="loading" class="summary-body">
            <template v-if="latest">
              <div class="summary-meta">
                <span>生成时间：{{ fmtDateTime(latest.createdAt) }}</span>
                <span v-if="latest.dataBasis">数据依据：{{ latest.dataBasis }}</span>
              </div>
              <div class="summary-content">{{ latest.content }}</div>
            </template>
            <div v-else-if="!loading" class="empty-block">
              暂无阶段总结。点击右上角「生成阶段总结」，系统将根据您近 14 天的康复记录生成总结。
            </div>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            康复师指导建议
            <span class="panel-sub">{{ guidances.length }} 条</span>
          </div>
          <div v-loading="loading" class="guidance-list">
            <div v-for="g in guidances" :key="g.id" class="guidance-item">
              <div class="advice-doctor">
                <span class="avatar">{{ (g.therapistName || '康').slice(0, 1) }}</span>
                <div class="advice-info">
                  <strong>{{ g.therapistName }}</strong>
                  <span>{{ g.therapistTitle || '康复师' }}</span>
                  <span class="req-tag">申请 #{{ g.requestId }} · {{ g.requestStatusText }}</span>
                </div>
                <span class="advice-time">{{ fmtDateTime(g.updatedAt) }}</span>
              </div>
              <div class="guidance-content">{{ g.content }}</div>
            </div>
            <div v-if="!loading && guidances.length === 0" class="empty-block">
              暂无指导建议。康复师受理您的求助申请后填写的指导建议会显示在这里。
            </div>
          </div>
          <div class="advice-actions">
            <el-button @click="$router.push('/patient/chat')">在线沟通</el-button>
            <el-button type="primary" @click="$router.push('/patient/records')">查看康复记录</el-button>
          </div>
        </section>
      </div>

      <!-- 右列 -->
      <div class="right-col">
        <section class="panel">
          <div class="panel-head">历史阶段总结<span class="panel-sub">{{ summaries.length }} 条</span></div>
          <div v-loading="loading" class="history-list">
            <div class="summary-item" v-for="s in summaries" :key="s.id" :class="{ active: latest && latest.id === s.id }">
              <div class="summary-period">{{ periodText(s) }}</div>
              <p>{{ s.content }}</p>
              <div class="summary-time">生成于 {{ fmtDateTime(s.createdAt) }}</div>
            </div>
            <div v-if="!loading && summaries.length === 0" class="empty-block">暂无历史总结</div>
          </div>
        </section>
        <section class="panel tip-panel">
          <div class="panel-head">使用说明</div>
          <p>每次生成的阶段总结独立保存，不会覆盖历史记录。总结内容自动汇总近 14 天填写的运动记录、不适记录以及最新的康复师指导建议生成；已删除的记录不再计入重新生成的总结。内容仅供康复参考，不构成医疗诊断。</p>
        </section>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getPatientSummaries, generatePatientSummary, getPatientGuidances } from '../../api/patient'
import { fmtDate, fmtDateTime } from '../../utils/format'

const loading = ref(true)
const generating = ref(false)
const summaries = ref([])
const guidances = ref([])

const latest = computed(() => summaries.value[0] || null)

function periodText(s) {
  if (!s) return ''
  return `${fmtDate(s.periodStart)} 至 ${fmtDate(s.periodEnd)}`
}

async function load() {
  loading.value = true
  try {
    const [s, g] = await Promise.all([getPatientSummaries(), getPatientGuidances()])
    summaries.value = s || []
    guidances.value = g || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

async function generate() {
  generating.value = true
  try {
    await generatePatientSummary()
    ElMessage.success('已根据近14天记录生成阶段总结')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    generating.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.page-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; }
.page-sub { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.summary-layout { display: grid; grid-template-columns: 1fr 340px; gap: 16px; align-items: start; }
.left-col, .right-col { display: flex; flex-direction: column; gap: 16px; }
.panel { background: #fff; border: 1px solid var(--line); }
.panel-head { display: flex; align-items: center; justify-content: space-between; padding: 14px 16px; border-bottom: 1px solid var(--line); font-size: 14px; font-weight: 600; }
.panel-sub { font-size: 12px; color: var(--text-3); font-weight: 400; }
.summary-body { padding: 16px; min-height: 80px; }
.summary-meta { display: flex; flex-wrap: wrap; gap: 8px 24px; font-size: 12px; color: var(--text-3); margin-bottom: 12px; }
.summary-content { font-size: 13.5px; line-height: 1.95; color: var(--text); white-space: pre-wrap; word-break: break-word; }
.empty-block { padding: 28px 16px; text-align: center; font-size: 12.5px; color: var(--text-3); line-height: 1.8; }
.guidance-list { padding: 0 16px; }
.guidance-item { padding: 16px 0; border-bottom: 1px solid var(--line); }
.guidance-item:last-child { border-bottom: 0; }
.advice-doctor { display: flex; align-items: center; gap: 12px; }
.avatar { width: 40px; height: 40px; background: var(--g-light); color: var(--g-dark); display: flex; align-items: center; justify-content: center; font-size: 16px; font-weight: 600; flex-shrink: 0; }
.advice-info { flex: 1; display: flex; flex-wrap: wrap; align-items: baseline; gap: 4px 10px; }
.advice-info strong { font-size: 14px; }
.advice-info > span { font-size: 12px; color: var(--text-2); }
.req-tag { font-size: 11px; color: var(--g) !important; background: var(--g-light); padding: 1px 7px; }
.advice-time { font-size: 11.5px; color: var(--text-3); white-space: nowrap; }
.guidance-content { margin-top: 10px; padding: 12px 14px; background: #f7faf8; border-left: 3px solid var(--g); font-size: 13px; line-height: 1.85; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
.advice-actions { display: flex; gap: 10px; padding: 14px 16px; border-top: 1px solid var(--line); }
.history-list { max-height: 560px; overflow-y: auto; }
.summary-item { padding: 14px 16px; border-bottom: 1px solid var(--line); }
.summary-item:last-child { border-bottom: 0; }
.summary-item.active { background: #f7faf8; }
.summary-period { font-size: 13px; font-weight: 600; color: var(--g-dark); }
.summary-item p { font-size: 12px; color: var(--text-2); line-height: 1.8; margin: 8px 0; white-space: pre-wrap; word-break: break-word; display: -webkit-box; -webkit-line-clamp: 6; -webkit-box-orient: vertical; overflow: hidden; }
.summary-time { font-size: 11px; color: var(--text-3); }
.tip-panel p { padding: 14px 16px; font-size: 12px; color: var(--text-2); line-height: 1.8; }
@media (max-width: 1000px) { .summary-layout { grid-template-columns: 1fr; } }
</style>
