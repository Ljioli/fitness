<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">阶段康复总结</div>
        <p class="page-sub">基于康复记录与 AI 辅助分析生成的阶段性进展</p>
      </div>
      <el-button type="primary" @click="$message.success('已根据近期数据生成新总结（演示）')">生成阶段总结</el-button>
    </div>

    <div class="summary-layout">
      <!-- 左列 -->
      <div class="left-col">
        <section class="panel">
          <div class="panel-head">阶段康复摘要<span class="panel-sub">最近 6 周</span></div>
          <div class="metrics">
            <div class="metric" v-for="m in metrics" :key="m.label">
              <div class="metric-label">{{ m.label }}</div>
              <div class="metric-value">{{ m.value }}</div>
              <div class="metric-hint">{{ m.hint }}</div>
            </div>
          </div>
          <div class="chart-wrap">
            <div class="chart-title">恢复进度趋势</div>
            <svg viewBox="0 0 640 200" class="line-chart" preserveAspectRatio="none">
              <line v-for="i in 5" :key="'h'+i" x1="40" :y1="i*35" x2="620" :y2="i*35" stroke="#eef1ef" stroke-width="1" />
              <polyline :points="chartPoints" fill="none" stroke="#2e9b62" stroke-width="2.5" />
              <g v-for="(p, i) in pointList" :key="'p'+i">
                <circle :cx="p.x" :cy="p.y" r="4" fill="#fff" stroke="#2e9b62" stroke-width="2.5" />
                <text :x="p.x" :y="192" text-anchor="middle" class="axis-label">{{ trend[i].week }}</text>
              </g>
            </svg>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">康复师指导建议<span class="update-tag">本周更新</span></div>
          <div class="advice-doctor">
            <span class="avatar">{{ advice.therapist.slice(0,1) }}</span>
            <div class="advice-info">
              <strong>{{ advice.therapist }}</strong>
              <span>{{ advice.title }}</span>
              <div class="advice-tags"><span v-for="t in advice.tags" :key="t">{{ t }}</span></div>
            </div>
            <span class="advice-rating">★★★★★ {{ advice.rating }}.0</span>
          </div>
          <div class="advice-list">
            <div class="advice-item" v-for="(item, i) in advice.items" :key="i">
              <span class="step">{{ i+1 }}</span><span>{{ item }}</span>
            </div>
          </div>
          <div class="advice-extra">
            <span>训练频次：{{ advice.frequency }}</span>
            <span>{{ advice.checkin }}</span>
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
          <div class="panel-head">历史阶段总结</div>
          <div class="summary-item" v-for="s in summaries" :key="s.id">
            <div class="summary-period">{{ s.period }}</div>
            <p>{{ s.content }}</p>
            <div class="summary-time">生成于 {{ s.createdAt }}</div>
          </div>
        </section>
        <section class="panel tip-panel">
          <div class="panel-head">使用说明</div>
          <p>每次生成的阶段总结独立保存，不会覆盖历史记录。总结内容基于您填写的运动记录、不适记录以及 AI 辅助分析结果生成，仅供参考。</p>
        </section>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { summaryMetrics, recoveryTrend, therapistAdvice, stageSummaries } from '../../api/mockData'

const metrics = summaryMetrics
const trend = recoveryTrend
const advice = therapistAdvice
const summaries = stageSummaries

// 将百分比映射到 SVG 坐标（y 从 175 到 35）
const pointList = computed(() => trend.map((d, i) => ({
  x: 40 + i * (580 / (trend.length - 1)),
  y: 175 - (d.value - 50) / 40 * 140
})))
const chartPoints = computed(() => pointList.value.map(p => `${p.x},${p.y}`).join(' '))
</script>

<style>
.page-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; }
.page-sub { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.summary-layout { display: grid; grid-template-columns: 1fr 320px; gap: 16px; align-items: start; }
.left-col, .right-col { display: flex; flex-direction: column; gap: 16px; }
.panel { background: #fff; border: 1px solid var(--line); }
.panel-head { display: flex; align-items: center; justify-content: space-between; padding: 14px 16px; border-bottom: 1px solid var(--line); font-size: 14px; font-weight: 600; }
.panel-sub { font-size: 12px; color: var(--text-3); font-weight: 400; }
.update-tag { font-size: 11px; color: var(--g); background: var(--g-light); border: 1px solid var(--g); padding: 2px 8px; font-weight: 400; }
.metrics { display: grid; grid-template-columns: repeat(4, 1fr); }
.metric { padding: 18px 12px; text-align: center; border-right: 1px solid var(--line); }
.metric:last-child { border-right: 0; }
.metric-label { font-size: 12px; color: var(--text-2); }
.metric-value { font-size: 26px; font-weight: 600; color: var(--g); margin: 6px 0 2px; }
.metric-hint { font-size: 11px; color: var(--text-3); }
.chart-wrap { padding: 8px 16px 16px; border-top: 1px solid var(--line); }
.chart-title { font-size: 12px; color: var(--text-2); margin: 12px 0 6px; }
.line-chart { width: 100%; height: 200px; }
.axis-label { font-size: 11px; fill: #93a2ad; }
.advice-doctor { display: flex; align-items: center; gap: 12px; padding: 16px; border-bottom: 1px solid var(--line); }
.avatar { width: 46px; height: 46px; background: var(--g-light); color: var(--g-dark); display: flex; align-items: center; justify-content: center; font-size: 18px; font-weight: 600; flex-shrink: 0; }
.advice-info { flex: 1; }
.advice-info strong { font-size: 15px; }
.advice-info > span { font-size: 12px; color: var(--text-2); margin-left: 8px; }
.advice-tags { display: flex; gap: 6px; margin-top: 6px; }
.advice-tags span { font-size: 10px; color: var(--text-2); border: 1px solid var(--line); padding: 1px 6px; }
.advice-rating { font-size: 12px; color: #e0a52a; }
.advice-list { padding: 14px 16px; }
.advice-item { display: flex; gap: 10px; align-items: flex-start; padding: 8px 0; font-size: 13px; line-height: 1.7; color: var(--text-2); }
.step { width: 20px; height: 20px; flex-shrink: 0; background: var(--g); color: #fff; display: flex; align-items: center; justify-content: center; font-size: 11px; }
.advice-extra { display: flex; justify-content: space-between; padding: 12px 16px; background: #f7faf8; border-top: 1px solid var(--line); font-size: 12px; color: var(--text-2); }
.advice-actions { display: flex; gap: 10px; padding: 14px 16px; }
.summary-item { padding: 14px 16px; border-bottom: 1px solid var(--line); }
.summary-item:last-child { border-bottom: 0; }
.summary-period { font-size: 13px; font-weight: 600; color: var(--g-dark); }
.summary-item p { font-size: 12px; color: var(--text-2); line-height: 1.8; margin: 8px 0; }
.summary-time { font-size: 11px; color: var(--text-3); }
.tip-panel p { padding: 14px 16px; font-size: 12px; color: var(--text-2); line-height: 1.8; }
@media (max-width: 1000px) { .summary-layout { grid-template-columns: 1fr; } .metrics { grid-template-columns: repeat(2, 1fr); } }
</style>
