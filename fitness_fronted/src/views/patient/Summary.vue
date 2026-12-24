<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">阶段总结</div>
        <p class="page-sub">选择近 7 / 14 / 30 天生成阶段总结：由数据库统计运动、不适、风险与康复师建议生成；同一周期重复生成会更新原总结，不产生重复记录。</p>
      </div>
    </div>

    <section class="panel period-panel">
      <div class="period-bar">
        <div class="period-field">
          <span class="period-label">统计周期</span>
          <el-radio-group v-model="periodDays" :disabled="generating" data-role="period-switch" @change="onPeriodChange">
            <el-radio-button :value="7">近 7 天</el-radio-button>
            <el-radio-button :value="14">近 14 天</el-radio-button>
            <el-radio-button :value="30">近 30 天</el-radio-button>
          </el-radio-group>
        </div>
        <div class="period-dates" data-role="period-range">
          本次统计周期：<strong>{{ currentRange.start }}</strong> 至 <strong>{{ currentRange.end }}</strong>
          <span>（近 {{ periodDays }} 天，共 {{ periodDays }} 个自然日）</span>
        </div>
        <el-button type="primary" :loading="generating" data-role="generate" @click="generate">
          {{ latest ? '重新生成近' + periodDays + '天总结' : '生成近' + periodDays + '天总结' }}
        </el-button>
      </div>

      <div v-if="insufficient" class="insufficient-box" data-role="insufficient">
        <div class="insufficient-head">
          <strong>数据不足，暂不生成正式总结</strong>
          <button type="button" class="box-close" @click="insufficient = null">知道了</button>
        </div>
        <p class="insufficient-msg">{{ insufficient.message }}</p>
        <ul class="insufficient-list">
          <li v-for="(tip, idx) in (insufficient.needRecords || [])" :key="idx">{{ tip }}</li>
        </ul>
        <p class="insufficient-meta">
          统计周期：{{ fmtDate(insufficient.periodStart) }} 至 {{ fmtDate(insufficient.periodEnd) }}（近 {{ insufficient.periodDays }} 天）；
          当前运动记录 {{ insufficient.exerciseCount }} 条、不适记录 {{ insufficient.discomfortCount }} 条，合计 {{ insufficient.recordCount }} 条，
          至少需要 {{ insufficient.requiredCount }} 条，还差 {{ insufficient.missingCount }} 条。
          <template v-if="insufficient.oldSummaryExpired">
            原同周期阶段总结已标记为过期，不再在列表、详情与康复师授权查看中展示；继续记录后可重新生成替换原记录。
          </template>
          <template v-else>本次未生成或修改任何总结记录。</template>
        </p>
      </div>
    </section>

    <div class="summary-layout">
      <!-- 左列：最近一次总结 -->
      <div class="left-col">
        <section class="panel">
          <div class="panel-head">
            <span>
              最近一次阶段总结
              <span class="panel-sub" v-if="latest">近 {{ latest.periodDays }} 天 · {{ periodRange(latest) }}</span>
            </span>
            <span v-if="latest" class="head-tags">
              <el-tag size="small" :type="riskTagType(latest.riskLevel)">{{ latest.riskLevelText || '无风险事件' }}</el-tag>
              <span class="type-tag">{{ latest.generatedTypeText || '旧版总结' }}</span>
            </span>
          </div>
          <div v-loading="loading" class="summary-body">
            <div v-if="loadError" class="load-error" data-role="load-error">
              <p class="load-error-title">阶段总结加载失败</p>
              <p class="load-error-msg">{{ loadError }}</p>
              <el-button size="small" type="primary" data-role="retry-load" @click="load">重试</el-button>
            </div>
            <template v-else-if="latest">
              <div class="summary-meta" data-role="summary-meta">
                <span>周期起止：<strong>{{ fmtDate(latest.periodStart) }} 至 {{ fmtDate(latest.periodEnd) }}</strong>（近 {{ latest.periodDays }} 天）</span>
                <span>有效记录：{{ latest.recordCount ?? 0 }} 条</span>
                <span>首次生成：{{ fmtDateTime(latest.createdAt) }}</span>
                <span v-if="latest.updatedAt && latest.updatedAt !== latest.createdAt">最近更新：{{ fmtDateTime(latest.updatedAt) }}</span>
                <span v-if="latest.dataBasis" class="meta-basis">数据依据：{{ latest.dataBasis }}</span>
              </div>
              <StageSummaryView :summary="latest" />
            </template>
            <div v-else-if="!loading" class="empty-block" data-role="empty-summary">
              暂无近 {{ periodDays }} 天阶段总结。点击上方「生成近 {{ periodDays }} 天总结」，系统将根据该周期内的运动与不适记录生成结构化的阶段总结；
              运动与不适记录合计少于 3 条时不会生成正式总结，并会明确提示需要继续记录的内容。
            </div>
            <div v-else class="empty-block">正在读取阶段总结…</div>
          </div>
          <div class="panel-actions">
            <el-button @click="$router.push('/patient/records')">查看康复记录</el-button>
            <el-button @click="$router.push('/patient/requests')">查看我的求助</el-button>
            <el-button type="primary" @click="$router.push('/patient/chat')">在线沟通</el-button>
          </div>
        </section>
      </div>

      <!-- 右列：历史总结 -->
      <div class="right-col">
        <section class="panel">
          <div class="panel-head">
            <span>历史阶段总结</span>
            <span class="panel-sub">近 {{ periodDays }} 天 · {{ summaries.length }} 条</span>
          </div>
          <div v-loading="loading" class="history-list" data-role="history-list">
            <div v-if="loadError" class="load-error load-error--compact" data-role="load-error-history">
              <p class="load-error-msg">{{ loadError }}</p>
              <el-button size="small" @click="load">重试</el-button>
            </div>
            <template v-else>
              <div
                v-for="s in summaries"
                :key="s.id"
                class="summary-item"
                :class="{ active: latest && latest.id === s.id }"
                data-role="history-item"
                @click="openDetail(s)"
              >
                <div class="summary-period">{{ periodRange(s) }}（近 {{ s.periodDays || '—' }} 天）</div>
                <div class="history-meta">
                  <el-tag size="small" :type="riskTagType(s.riskLevel)">{{ s.riskLevelText || '无风险事件' }}</el-tag>
                  <span>有效记录 {{ s.recordCount ?? 0 }} 条</span>
                </div>
                <p>{{ excerpt(s.content) }}</p>
                <div class="summary-time">
                  生成于 {{ fmtDateTime(s.createdAt) }}<span v-if="s.updatedAt && s.updatedAt !== s.createdAt"> · 更新于 {{ fmtDateTime(s.updatedAt) }}</span>
                </div>
                <div class="summary-more">点击查看详情 →</div>
              </div>
              <div v-if="!loading && summaries.length === 0" class="empty-block">暂无近 {{ periodDays }} 天历史总结</div>
            </template>
          </div>
        </section>

        <section class="panel tip-panel">
          <div class="panel-head">统计口径说明</div>
          <ul class="tip-list">
            <li>周期按自然日计算：结束日期为今天，开始日期为往前 N-1 天，页面会明确显示起止日期。</li>
            <li>同一患者、同一周期重复生成时更新原总结记录，不新增重复记录，并保留首次生成时间。</li>
            <li>已软删除的运动/不适记录不计入统计；运动与不适记录合计少于 3 条时不生成正式总结，同周期旧总结会标记过期并隐藏。</li>
            <li>风险预警按来源记录日期（运动日期 / 不适发生时间）归入周期统计，已关闭预警不计入。</li>
            <li>所有指标、趋势与正文数字均来自数据库统计，未调用大模型，不构成医疗诊断或处方。</li>
            <li>阶段总结仅引用最新一条康复师指导摘要（本周期内或当前有效），并标注康复师、版本与更新时间；完整指导与历史版本请前往“我的求助-求助详情”查看。</li>
          </ul>
        </section>
      </div>
    </div>

    <el-dialog v-model="detailVisible" title="阶段总结详情" width="860px" top="5vh">
      <div v-loading="detailLoading" class="detail-wrap">
        <template v-if="detail">
          <div class="detail-meta">
            <span>统计周期：<strong>{{ fmtDate(detail.periodStart) }} 至 {{ fmtDate(detail.periodEnd) }}</strong>（近 {{ detail.periodDays || '—' }} 天）</span>
            <span>有效记录：{{ detail.recordCount ?? 0 }} 条</span>
            <span>生成时间：{{ fmtDateTime(detail.createdAt) }}</span>
            <span v-if="detail.updatedAt && detail.updatedAt !== detail.createdAt">最近更新：{{ fmtDateTime(detail.updatedAt) }}</span>
          </div>
          <div class="detail-tags">
            <el-tag size="small" :type="riskTagType(detail.riskLevel)">{{ detail.riskLevelText || '无风险事件' }}</el-tag>
            <span class="type-tag">{{ detail.generatedTypeText || '旧版总结' }}</span>
            <span v-if="detail.dataBasis" class="detail-basis">{{ detail.dataBasis }}</span>
          </div>
          <StageSummaryView :summary="detail" />
        </template>
        <div v-else-if="!detailLoading" class="empty-block">未读取到总结详情</div>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  getPatientSummaries,
  getPatientSummaryDetail,
  generatePatientSummary
} from '../../api/patient'
import { fmtDate, fmtDateTime, pad } from '../../utils/format'
import StageSummaryView from '../../components/StageSummaryView.vue'

const loading = ref(true)
const generating = ref(false)
const periodDays = ref(14)
const summaries = ref([])
const loadError = ref('')
const insufficient = ref(null)
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)
let loadSeq = 0

const latest = computed(() => (loadError.value ? null : summaries.value[0] || null))

function localDateStr(offsetDays) {
  const d = new Date()
  d.setDate(d.getDate() + offsetDays)
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

const currentRange = computed(() => ({
  start: localDateStr(-(periodDays.value - 1)),
  end: localDateStr(0)
}))

function periodRange(s) {
  if (!s) return ''
  return `${fmtDate(s.periodStart)} 至 ${fmtDate(s.periodEnd)}`
}

function excerpt(text) {
  const t = String(text || '').replace(/\s+/g, ' ').trim()
  return t.length > 140 ? `${t.slice(0, 140)}…` : t
}

function riskTagType(level) {
  if (level === 'high') return 'danger'
  if (level === 'medium') return 'warning'
  if (level === 'low') return 'success'
  return 'info'
}

async function load() {
  // 请求序号：快速切换 7/14/30 天时只采纳最后一次请求的结果，避免旧响应覆盖新周期列表
  const seq = ++loadSeq
  const days = periodDays.value
  loading.value = true
  loadError.value = ''
  try {
    const data = await getPatientSummaries({ periodDays: days })
    if (seq !== loadSeq) return
    summaries.value = Array.isArray(data) ? data : []
  } catch (e) {
    if (seq !== loadSeq) return
    summaries.value = []
    loadError.value = e?.message
      ? `阶段总结加载失败：${e.message}`
      : '阶段总结加载失败，请检查网络或稍后重试。'
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

function onPeriodChange() {
  insufficient.value = null
  load()
}

async function generate() {
  if (generating.value) return
  generating.value = true
  try {
    const res = await generatePatientSummary(periodDays.value)
    if (res && (res.insufficient || res.generated === false)) {
      insufficient.value = res
      ElMessage.warning(res.message || '当前周期数据不足，暂不生成正式总结')
      if (res.oldSummaryExpired) await load()
      return
    }
    insufficient.value = null
    ElMessage.success((res && res.message) || `已生成近${periodDays.value}天阶段总结`)
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    generating.value = false
  }
}

async function openDetail(s) {
  if (!s) return
  detailVisible.value = true
  detailLoading.value = true
  detail.value = s
  try {
    const full = await getPatientSummaryDetail(s.id)
    if (full) detail.value = full
  } catch (e) {
    // 错误提示由拦截器统一处理，仍展示列表中的已有内容
  } finally {
    detailLoading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.page-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 14px; }
.page-sub { max-width: 920px; margin-top: 4px; font-size: 13px; line-height: 1.7; color: var(--text-2); }

.panel { background: #fff; border: 1px solid var(--line); }
.panel-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap; padding: 14px 16px; border-bottom: 1px solid var(--line); font-size: 14px; font-weight: 600; }
.panel-sub { margin-left: 4px; font-size: 12px; font-weight: 400; color: var(--text-3); }
.panel-actions { display: flex; flex-wrap: wrap; gap: 10px; padding: 12px 16px; border-top: 1px solid var(--line); }

.period-panel { margin-bottom: 16px; }
.period-bar { display: flex; align-items: center; flex-wrap: wrap; gap: 10px 18px; padding: 14px 16px; }
.period-field { display: flex; align-items: center; gap: 10px; }
.period-label { font-size: 13px; font-weight: 600; color: var(--text); white-space: nowrap; }
.period-dates { flex: 1; min-width: 260px; font-size: 13px; line-height: 1.7; color: var(--text-2); }
.period-dates strong { color: var(--g-dark); }
.period-dates span { color: var(--text-3); font-size: 12px; }

.insufficient-box { margin: 0 16px 16px; padding: 12px 14px; background: #fff7e6; border: 1px solid #f0d39a; border-left: 4px solid #d98b3a; }
.insufficient-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 6px; }
.insufficient-head strong { font-size: 13.5px; color: #8a5a00; }
.box-close { border: 0; background: none; padding: 0; font-family: inherit; font-size: 12px; color: #8a5a00; cursor: pointer; text-decoration: underline; }
.insufficient-msg { font-size: 13px; line-height: 1.75; color: #6f4a00; word-break: break-word; }
.insufficient-list { margin: 8px 0 8px 18px; list-style: disc; }
.insufficient-list li { margin: 3px 0; font-size: 12.5px; line-height: 1.7; color: #6f4a00; word-break: break-word; }
.insufficient-meta { padding-top: 6px; border-top: 1px dashed #ead39e; font-size: 12px; line-height: 1.7; color: #8a6a2d; word-break: break-word; }

.summary-layout { display: grid; grid-template-columns: minmax(0, 1fr) 340px; gap: 16px; align-items: start; }
.left-col, .right-col { display: flex; flex-direction: column; gap: 16px; min-width: 0; }
.head-tags { display: inline-flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.type-tag { padding: 1px 7px; font-size: 11px; color: var(--text-2); background: #f2f6f4; border: 1px solid var(--line); white-space: nowrap; }
.summary-body { padding: 16px; min-height: 100px; }
.summary-meta { display: flex; flex-wrap: wrap; gap: 6px 20px; margin-bottom: 12px; font-size: 12px; line-height: 1.7; color: var(--text-3); }
.summary-meta strong { color: var(--g-dark); }
.meta-basis { flex-basis: 100%; }
.empty-block { padding: 30px 16px; text-align: center; font-size: 12.5px; line-height: 1.9; color: var(--text-3); }
.load-error { padding: 24px 16px; text-align: center; background: #fdf5f3; border: 1px solid #efc2bc; }
.load-error--compact { margin: 12px; padding: 16px 12px; }
.load-error-title { margin-bottom: 4px; font-size: 13.5px; font-weight: 600; color: #a33a2b; }
.load-error-msg { margin-bottom: 10px; font-size: 12.5px; line-height: 1.7; color: #8a4b40; word-break: break-word; }

.history-list { max-height: 620px; overflow-y: auto; }
.summary-item { padding: 13px 16px; border-bottom: 1px solid var(--line); cursor: pointer; transition: background 0.15s; }
.summary-item:last-child { border-bottom: 0; }
.summary-item:hover { background: #f6faf8; }
.summary-item.active { background: #f1f8f4; box-shadow: inset 3px 0 0 var(--g); }
.summary-period { font-size: 13px; font-weight: 600; line-height: 1.6; color: var(--g-dark); }
.history-meta { display: flex; align-items: center; flex-wrap: wrap; gap: 6px 10px; margin-top: 6px; font-size: 11.5px; color: var(--text-3); }
.summary-item p { margin: 7px 0; font-size: 12px; line-height: 1.75; color: var(--text-2); word-break: break-word; display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; }
.summary-time { font-size: 11px; line-height: 1.6; color: var(--text-3); }
.summary-more { margin-top: 4px; font-size: 11.5px; color: var(--g-dark); }

.tip-panel .panel-head { border-bottom: 0; padding-bottom: 4px; }
.tip-list { margin: 0; padding: 4px 16px 14px 30px; list-style: disc; }
.tip-list li { margin: 5px 0; font-size: 12px; line-height: 1.75; color: var(--text-2); word-break: break-word; }

.detail-wrap { min-height: 160px; }
.detail-meta { display: flex; flex-wrap: wrap; gap: 6px 20px; font-size: 12px; line-height: 1.7; color: var(--text-3); }
.detail-meta strong { color: var(--g-dark); }
.detail-tags { display: flex; align-items: center; flex-wrap: wrap; gap: 6px 8px; margin: 8px 0 14px; }
.detail-basis { flex-basis: 100%; font-size: 11.5px; line-height: 1.65; color: var(--text-3); word-break: break-word; }

@media (max-width: 1000px) {
  .summary-layout { grid-template-columns: 1fr; }
}
</style>
