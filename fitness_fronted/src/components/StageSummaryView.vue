<template>
  <div v-if="summary" class="ssv" :data-summary-id="summary.id">
    <template v-if="metrics">
      <div class="metric-grid" data-role="metric-grid">
        <div
          v-for="card in cards"
          :key="card.label"
          class="metric-card"
          :class="[card.tone, { compact: card.compact }]"
          :data-metric="card.label"
        >
          <div class="metric-label">{{ card.label }}</div>
          <div class="metric-value">
            {{ card.value }}<small v-if="card.unit">{{ card.unit }}</small>
          </div>
          <div class="metric-sub">{{ card.sub }}</div>
        </div>
      </div>

      <div v-if="latestDiscomfort || latestRisk" class="highlight-row">
        <div v-if="latestDiscomfort" class="highlight-box">
          <div class="highlight-title">最近一次不适</div>
          <p>
            <strong>{{ latestDiscomfort.occurTime || '时间未记录' }}</strong>
            · {{ latestDiscomfort.bodyPart || '部位未记录' }}
            <template v-if="latestDiscomfort.severityText"> · {{ latestDiscomfort.severityText }}</template>
            <template v-if="latestDiscomfort.painScore != null"> · 疼痛 {{ latestDiscomfort.painScore }}/10</template>
            <template v-if="latestDiscomfort.symptomTypeText"> · {{ latestDiscomfort.symptomTypeText }}</template>
          </p>
          <p v-if="latestDiscomfort.description" class="highlight-desc">{{ latestDiscomfort.description }}</p>
        </div>
        <div v-if="latestRisk" class="highlight-box" :class="latestRisk.riskLevel">
          <div class="highlight-title">最近一次风险提示</div>
          <p>
            <strong>{{ latestRisk.riskLevelText || '风险提示' }}</strong>
            · {{ latestRisk.createdAt || '时间未记录' }}
            · {{ latestRisk.statusText || '状态未记录' }}
          </p>
          <p class="highlight-desc">{{ latestRisk.message || '—' }}</p>
        </div>
      </div>

      <div class="chart-box" data-role="trend-chart">
        <div class="chart-head">
          <strong>周期内每日趋势</strong>
          <div class="chart-legend">
            <span><i class="lg lg-ex"></i>运动次数</span>
            <span><i class="lg lg-dis"></i>不适次数</span>
            <span><i class="lg lg-pain"></i>平均训练后疼痛（右轴 0–10 分）</span>
          </div>
        </div>
        <div v-if="trend.length" class="chart-scroll">
          <svg
            :viewBox="`0 0 ${chart.width} ${chart.height}`"
            class="trend-svg"
            role="img"
            aria-label="周期内每日运动次数、不适次数与平均训练后疼痛趋势"
          >
            <!-- 网格与左轴（次数） -->
            <g class="chart-grid">
              <template v-for="g in chart.gridLines" :key="'g' + g.ratio">
                <line
                  :x1="chart.left"
                  :x2="chart.width - chart.right"
                  :y1="g.y"
                  :y2="g.y"
                />
                <text :x="chart.left - 6" :y="g.y + 3" text-anchor="end">{{ g.countLabel }}</text>
              </template>
              <text :x="chart.left - 6" :y="chart.top - 4" text-anchor="end" class="axis-unit">次</text>
              <text :x="chart.width - chart.right + 6" :y="chart.top - 4" class="axis-unit">分</text>
              <text :x="chart.width - chart.right + 6" :y="chart.top + 3">10</text>
              <text :x="chart.width - chart.right + 6" :y="chart.top + chart.plotH + 3">0</text>
            </g>

            <!-- 柱：运动次数 / 不适次数 -->
            <g>
              <template v-for="b in chart.bars" :key="b.date">
                <rect
                  v-if="b.exerciseCount > 0"
                  class="bar-ex"
                  :x="b.exerciseX"
                  :y="b.exerciseY"
                  :width="b.barW"
                  :height="b.exerciseH"
                >
                  <title>{{ b.date }} 运动 {{ b.exerciseCount }} 次，时长 {{ b.duration }} 分钟</title>
                </rect>
                <rect
                  v-if="b.discomfortCount > 0"
                  class="bar-dis"
                  :x="b.discomfortX"
                  :y="b.discomfortY"
                  :width="b.barW"
                  :height="b.discomfortH"
                >
                  <title>{{ b.date }} 不适 {{ b.discomfortCount }} 次</title>
                </rect>
              </template>
            </g>

            <!-- 折线：平均训练后疼痛 -->
            <g v-if="chart.painPoints.length">
              <polyline v-if="chart.painPoints.length > 1" class="pain-line" :points="chart.painPolyline" />
              <template v-for="p in chart.painPoints" :key="'p' + p.date">
                <circle class="pain-dot" :cx="p.x" :cy="p.y" r="3">
                  <title>{{ p.date }} 平均训练后疼痛 {{ p.value }} 分</title>
                </circle>
              </template>
            </g>

            <!-- 横轴日期 -->
            <g class="chart-x">
              <template v-for="x in chart.xLabels" :key="x.date">
                <text :x="x.x" :y="chart.height - 10" text-anchor="middle">{{ x.label }}</text>
              </template>
            </g>
          </svg>
        </div>
        <div v-else class="chart-empty">本周期暂无趋势数据</div>
      </div>
    </template>
    <div v-else class="legacy-note">该总结为旧版生成，未保存结构化指标与趋势数据；以下为原始总结正文。</div>

    <div v-if="latestGuidance" class="guidance-card" data-role="latest-guidance">
      <div class="guidance-head">
        <strong>最新康复师指导摘要</strong>
        <span class="guidance-time">
          第 {{ latestGuidance.versionNo || 1 }} 版 · 更新于 {{ latestGuidance.updatedAt || '时间未记录' }}
        </span>
      </div>
      <p class="guidance-meta">
        {{ latestGuidance.therapistName || '康复师' }}<template v-if="latestGuidance.therapistTitle">（{{ latestGuidance.therapistTitle }}）</template>
        <template v-if="latestGuidance.scopeText"> · {{ latestGuidance.scopeText }}</template>
      </p>
      <p class="guidance-content">{{ latestGuidance.content }}</p>
      <div class="guidance-foot">
        <span>阶段总结仅引用最新一条指导摘要，完整指导与历史版本请前往“我的求助-求助详情”查看。</span>
        <el-button v-if="latestGuidance.requestId" type="primary" link size="small" @click="openRequestDetail">
          求助详情（申请 #{{ latestGuidance.requestId }}）→
        </el-button>
      </div>
    </div>

    <div class="content-sections" data-role="summary-content">
      <div v-for="(sec, idx) in sections" :key="idx" class="content-section">
        <h3 v-if="sec.title">{{ sec.title }}</h3>
        <p>{{ sec.body }}</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'

const props = defineProps({
  summary: { type: Object, default: null }
})

const router = useRouter()
const metrics = computed(() => props.summary?.metrics || null)
const latestDiscomfort = computed(() => metrics.value?.latestDiscomfort || null)
const latestRisk = computed(() => metrics.value?.latestRiskEvent || null)
const trend = computed(() => Array.isArray(metrics.value?.trend) ? metrics.value.trend : [])
const latestGuidance = computed(() => {
  const list = metrics.value?.guidances
  return Array.isArray(list) && list.length ? list[0] : null
})

function openRequestDetail() {
  if (latestGuidance.value?.requestId) {
    router.push(`/patient/requests/${latestGuidance.value.requestId}`)
  }
}

function num(v) {
  return v == null || Number.isNaN(Number(v)) ? 0 : Number(v)
}

function fmtNum(v) {
  if (v == null || v === '') return '—'
  const n = Number(v)
  if (Number.isNaN(n)) return String(v)
  return String(Math.round(n * 10) / 10)
}

function fmtSigned(v) {
  if (v == null || v === '') return '—'
  const n = Number(v)
  if (Number.isNaN(n)) return String(v)
  const s = String(Math.round(n * 10) / 10)
  return n > 0 ? `+${s}` : s
}

function completionSub(m) {
  const parts = []
  if (m.completionRate != null) parts.push(`完成率 ${fmtNum(m.completionRate)}%`)
  const partial = num(m.partialCount)
  const stopped = num(m.stoppedCount)
  const unset = num(m.completionUnsetCount)
  if (partial) parts.push(`部分完成 ${partial}`)
  if (stopped) parts.push(`中途停止 ${stopped}`)
  if (unset) parts.push(`未填写 ${unset}`)
  return parts.length ? parts.join(' · ') : '暂无完成情况记录'
}

function painChangeSub(m) {
  if (m.painChange == null) return '需同时填写训练前后疼痛'
  return `基于 ${num(m.painChangeRecordedCount)} 条记录（后 − 前）`
}

function toneForPains(v, inverted) {
  if (v == null) return 'primary'
  const n = Number(v)
  if (n === 0) return 'primary'
  if (inverted) return n > 0 ? 'danger' : 'good'
  return n >= 4 ? 'danger' : (n >= 2 ? 'warn' : 'good')
}

const cards = computed(() => {
  const m = metrics.value || {}
  const exCount = num(m.exerciseCount)
  const painChange = m.painChange
  return [
    {
      label: '运动次数',
      value: exCount,
      unit: '次',
      sub: `训练天数 ${num(m.trainingDays)} 天`,
      tone: 'primary'
    },
    {
      label: '训练天数',
      value: num(m.trainingDays),
      unit: '天',
      sub: `统计周期近 ${props.summary?.periodDays || '—'} 天`,
      tone: 'primary'
    },
    {
      label: '总时长',
      value: num(m.totalDuration),
      unit: '分钟',
      sub: `已填时长 ${num(m.durationRecordedCount)} 条`,
      tone: 'primary'
    },
    {
      label: '平均时长',
      value: fmtNum(m.avgDuration),
      unit: m.avgDuration == null ? '' : '分钟/次',
      sub: m.avgDuration == null ? '暂无已填时长的运动记录' : '按已填时长的运动记录计算',
      tone: 'primary'
    },
    {
      label: '完成情况',
      value: `${num(m.completedCount)}/${exCount}`,
      unit: '次已完成',
      sub: completionSub(m),
      tone: 'primary'
    },
    {
      label: '平均训练后疼痛',
      value: m.avgPainAfter == null ? '—' : fmtNum(m.avgPainAfter),
      unit: m.avgPainAfter == null ? '' : '分',
      sub: m.avgPainAfter == null ? '暂无训练后疼痛记录' : `已记录 ${num(m.painAfterRecordedCount)} 条`,
      tone: toneForPains(m.avgPainAfter, false)
    },
    {
      label: '疼痛变化',
      value: fmtSigned(painChange),
      unit: painChange == null ? '' : '分',
      sub: painChangeSub(m),
      tone: toneForPains(painChange, true)
    },
    {
      label: '不适次数',
      value: num(m.discomfortCount),
      unit: '次',
      sub: `轻度 ${num(m.mildCount)} · 中度 ${num(m.moderateCount)} · 重度 ${num(m.severeCount)}`,
      tone: num(m.discomfortCount) > 0 ? 'warn' : 'primary'
    },
    {
      label: '高频不适部位',
      value: m.topBodyPart || '—',
      unit: m.topBodyPart ? `${num(m.topBodyPartCount)} 次` : '',
      sub: m.topBodyPart ? '本周期记录次数最多的部位' : '本周期无不适记录',
      tone: 'primary',
      compact: true
    },
    {
      label: '中重度不适次数',
      value: num(m.moderateSevereCount),
      unit: '次',
      sub: `中度 ${num(m.moderateCount)} + 重度 ${num(m.severeCount)}`,
      tone: num(m.moderateSevereCount) > 0 ? 'danger' : 'good'
    },
    {
      label: '风险事件数',
      value: num(m.riskEventCount),
      unit: '次',
      sub: `高 ${num(m.riskHighCount)} · 中 ${num(m.riskMediumCount)} · 低风险预警 ${num(m.riskLowCount)}`,
      tone: num(m.riskHighCount) > 0 ? 'danger' : (num(m.riskMediumCount) > 0 ? 'warn' : 'good')
    },
    {
      label: '最高风险等级',
      value: m.highestRiskLevelText || '无风险事件',
      unit: '',
      sub: `风险预警共 ${num(m.riskAlertCount)} 条`,
      tone: m.highestRiskLevel === 'high' ? 'danger' : (m.highestRiskLevel === 'medium' ? 'warn' : 'primary'),
      compact: true
    }
  ]
})

const chart = computed(() => {
  const list = trend.value
  const n = Math.max(1, list.length)
  const width = Math.max(600, n * 24 + 76)
  const height = 206
  const left = 42
  const right = 34
  const top = 26
  const bottom = 38
  const plotW = width - left - right
  const plotH = height - top - bottom
  const maxCount = Math.max(1, ...list.map(d => Math.max(num(d.exerciseCount), num(d.discomfortCount))))
  const slot = plotW / n
  const baseY = top + plotH
  const barW = Math.max(3, Math.min(7, slot * 0.26))

  const gridLines = [0, 0.5, 1].map(ratio => ({
    ratio,
    y: top + plotH * (1 - ratio),
    countLabel: String(Math.round(maxCount * ratio))
  }))

  const bars = list
    .map((d, i) => {
      const cx = left + slot * (i + 0.5)
      const ex = num(d.exerciseCount)
      const dis = num(d.discomfortCount)
      const exH = ex > 0 ? Math.max(3, (ex / maxCount) * plotH) : 0
      const disH = dis > 0 ? Math.max(3, (dis / maxCount) * plotH) : 0
      return {
        date: String(d.date || ''),
        duration: num(d.duration),
        exerciseCount: ex,
        discomfortCount: dis,
        barW,
        exerciseX: cx - barW - 1.2,
        exerciseY: baseY - exH,
        exerciseH: exH,
        discomfortX: cx + 1.2,
        discomfortY: baseY - disH,
        discomfortH: disH
      }
    })

  const painPoints = []
  list.forEach((d, i) => {
    if (d.avgPainAfter == null) return
    const v = Math.max(0, Math.min(10, Number(d.avgPainAfter)))
    painPoints.push({
      date: String(d.date || ''),
      value: v,
      x: left + slot * (i + 0.5),
      y: top + plotH * (1 - v / 10)
    })
  })
  const painPolyline = painPoints.map(p => `${p.x},${p.y}`).join(' ')

  const step = Math.max(1, Math.ceil(n / 7))
  const xLabels = list
    .map((d, i) => ({ date: String(d.date || ''), i }))
    .filter(x => x.i % step === 0 || x.i === n - 1)
    .map(x => ({
      date: x.date,
      x: left + slot * (x.i + 0.5),
      label: x.date ? x.date.slice(5) : ''
    }))

  return { width, height, left, right, top, bottom, plotW, plotH, bars, painPoints, painPolyline, xLabels, gridLines }
})

const sections = computed(() => {
  const text = String(props.summary?.content || '').trim()
  if (!text) return []
  const re = /【([^】]+)】/g
  const matches = [...text.matchAll(re)]
  if (!matches.length) return [{ title: '', body: text }]
  const result = []
  const preface = text.slice(0, matches[0].index).trim()
  if (preface) result.push({ title: '', body: preface })
  matches.forEach((m, i) => {
    const start = m.index + m[0].length
    const end = i + 1 < matches.length ? matches[i + 1].index : text.length
    result.push({ title: m[1].trim(), body: text.slice(start, end).trim() })
  })
  return result
})
</script>

<style scoped>
.ssv { display: flex; flex-direction: column; gap: 14px; }
.metric-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 10px; }
.metric-card { padding: 10px 12px; background: #f8faf9; border: 1px solid var(--line); border-left: 3px solid var(--g); min-width: 0; }
.metric-card.warn { border-left-color: #d98b3a; background: #fffaf2; }
.metric-card.danger { border-left-color: #c0392b; background: #fdf5f3; }
.metric-card.good { border-left-color: #3d9970; background: #f5fbf7; }
.metric-label { font-size: 11.5px; color: var(--text-3); }
.metric-value { margin-top: 4px; font-size: 20px; font-weight: 700; line-height: 1.25; color: var(--text); word-break: break-word; }
.metric-value small { margin-left: 4px; font-size: 11px; font-weight: 400; color: var(--text-2); }
.metric-card.compact .metric-value { font-size: 14px; line-height: 1.5; }
.metric-card.compact .metric-value small { white-space: nowrap; }
.metric-sub { margin-top: 4px; font-size: 11px; line-height: 1.55; color: var(--text-2); word-break: break-word; }

.highlight-row { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.highlight-box { padding: 10px 12px; background: #f8faf9; border: 1px solid var(--line); border-radius: 4px; min-width: 0; }
.highlight-box.medium { border-color: #f0d39a; background: #fffaf2; }
.highlight-box.high { border-color: #efc2bc; background: #fdf5f3; }
.highlight-title { margin-bottom: 4px; font-size: 12px; font-weight: 600; color: var(--text); }
.highlight-box p { font-size: 12px; line-height: 1.7; color: var(--text-2); word-break: break-word; }
.highlight-desc { margin-top: 3px; color: var(--text-3) !important; }

.chart-box { padding: 12px 14px; background: #fff; border: 1px solid var(--line); }
.chart-head { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 6px 12px; margin-bottom: 8px; }
.chart-head strong { font-size: 12.5px; color: var(--text); }
.chart-legend { display: flex; align-items: center; flex-wrap: wrap; gap: 4px 12px; font-size: 11px; color: var(--text-2); }
.chart-legend span { display: inline-flex; align-items: center; gap: 4px; white-space: nowrap; }
.lg { display: inline-block; width: 10px; height: 10px; border-radius: 1px; }
.lg-ex { background: #4f9d7a; }
.lg-dis { background: #d98b3a; }
.lg-pain { height: 2px; width: 14px; border-radius: 0; background: #4a78b5; }
.chart-scroll { overflow-x: auto; }
.trend-svg { display: block; width: 100%; min-width: 560px; height: auto; }
.trend-svg text { font-size: 10px; fill: var(--text-3); }
.trend-svg .axis-unit { font-weight: 600; fill: var(--text-2); }
.chart-grid line { stroke: #e6ece8; stroke-width: 1; }
.chart-grid line:last-of-type { stroke: #cfd9d3; }
.bar-ex { fill: #4f9d7a; opacity: 0.88; }
.bar-dis { fill: #d98b3a; opacity: 0.9; }
.pain-line { fill: none; stroke: #4a78b5; stroke-width: 2; stroke-linejoin: round; stroke-linecap: round; }
.pain-dot { fill: #fff; stroke: #4a78b5; stroke-width: 2; }
.chart-empty { padding: 16px; text-align: center; font-size: 12px; color: var(--text-3); background: #f8faf9; }
.legacy-note { padding: 9px 12px; font-size: 12px; line-height: 1.65; color: #8a5a00; background: #fff7e6; border: 1px solid #f0d39a; }

.guidance-card { padding: 12px 14px; background: #f4faf6; border: 1px solid #d5ecdf; border-left: 3px solid var(--g); }
.guidance-head { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 4px 10px; }
.guidance-head strong { font-size: 13px; color: var(--g-dark); }
.guidance-time { font-size: 11.5px; color: var(--text-3); }
.guidance-meta { margin-top: 4px; font-size: 11.5px; color: var(--text-2); }
.guidance-content { margin-top: 6px; font-size: 12.5px; line-height: 1.8; color: var(--text); white-space: pre-wrap; word-break: break-word; }
.guidance-foot { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 4px 10px; margin-top: 8px; padding-top: 7px; border-top: 1px dashed #cfe6d7; font-size: 11.5px; line-height: 1.6; color: var(--text-3); }

.content-sections { display: flex; flex-direction: column; gap: 10px; }
.content-section { padding: 10px 12px; background: #f8faf9; border-left: 3px solid var(--g); }
.content-section h3 { margin: 0 0 4px; font-size: 13px; font-weight: 600; color: var(--g-dark); }
.content-section p { font-size: 13px; line-height: 1.9; color: var(--text); white-space: pre-wrap; word-break: break-word; }

@media (max-width: 1100px) {
  .metric-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 760px) {
  .metric-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .highlight-row { grid-template-columns: 1fr; }
  .trend-svg { min-width: 520px; }
}
</style>
