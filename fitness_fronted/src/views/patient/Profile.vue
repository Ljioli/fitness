<template>
  <div class="pc-page">
    <!-- 面包屑 -->
    <div class="pc-crumb">
      <span @click="$router.push('/patient/home')">首页</span>
      <em>/</em>
      <span @click="tab = 'summary'">个人中心</span>
      <em>/</em>
      <span class="cur">资料维护与阶段报告</span>
    </div>

    <!-- 页头 + 选项卡 -->
    <div class="pc-head">
      <div>
        <h1>个人中心与阶段报告</h1>
        <p>管理您的基本信息并查看各阶段专业康复数据摘要</p>
      </div>
      <div class="pc-tabs">
        <button :class="{ on: tab === 'basic' }" @click="tab = 'basic'">
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="1.8"
            stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="8" r="3.6" />
            <path d="M4.5 20c.8-3.6 3.8-5.6 7.5-5.6s6.7 2 7.5 5.6" />
          </svg>
          基本信息维护
        </button>
        <button :class="{ on: tab === 'summary' }" @click="tab = 'summary'">
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="1.8"
            stroke-linecap="round" stroke-linejoin="round">
            <path d="M12 3l2.8 6 6.2.7-4.7 4.2 1.4 6.1L12 17l-5.7 3 1.4-6.1L3 9.7l6.2-.7L12 3z" />
          </svg>
          阶段康复摘要详情
        </button>
        <button :class="{ on: tab === 'security' }" @click="tab = 'security'">
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="1.8"
            stroke-linecap="round" stroke-linejoin="round">
            <rect x="4.5" y="10" width="15" height="10" rx="2" />
            <path d="M8 10V7.5a4 4 0 018 0V10" />
          </svg>
          账号安全(修改密码)
        </button>
      </div>
    </div>

    <div class="pc-layout" :class="{ 'is-single': tab !== 'summary' }">
      <!-- 左：维护个人信息 / 修改密码 -->
      <aside v-if="tab !== 'security'" class="pc-card pc-form">
        <div class="pc-card-title">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8"
            stroke-linecap="round" stroke-linejoin="round">
            <path d="M4 20h4l10-10-4-4L4 16v4z" />
            <path d="M13.5 6.5l4 4" />
          </svg>
          维护个人信息
        </div>
        <p class="pc-card-sub">请保持个人基础信息及康复状态最新，以便系统调整训练方案</p>

        <div class="pc-avatar-row">
          <span class="pc-avatar">{{ form.avatarText }}</span>
          <span class="pc-avatar-info">
            <strong>{{ form.realName }}</strong>
            <small @click="changeAvatar">
              <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="1.8"
                stroke-linecap="round" stroke-linejoin="round">
                <path d="M4 8h3l1.5-2h7L17 8h3v11H4V8z" />
                <circle cx="12" cy="13" r="3.2" />
              </svg>
              更换头像
            </small>
          </span>
        </div>

        <div class="pc-field">
          <label>姓名</label>
          <el-input v-model="form.realName" placeholder="请输入姓名" />
        </div>
        <div class="pc-field">
          <label>伤病部位</label>
          <el-select v-model="form.injury" placeholder="请选择伤病部位" style="width:100%">
            <el-option v-for="o in injuryOptions" :key="o" :label="o" :value="o" />
          </el-select>
        </div>
        <div class="pc-field">
          <label>康复阶段目标</label>
          <el-input v-model="form.goal" type="textarea" :rows="3" resize="none" />
        </div>
        <div class="pc-field">
          <label>联系电话</label>
          <el-input v-model="form.phone" placeholder="请输入联系电话" />
        </div>

        <div class="pc-tip">
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="1.8"
            stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="12" r="9" />
            <path d="M12 8.2v.2M12 11.5v4" />
          </svg>
          提示：更新伤病部位与阶段目标后，康复系统将自动重新评估并优化下一阶段的定制化训练方案。
        </div>

        <div class="pc-actions">
          <button class="pc-save" @click="save">保存修改</button>
          <button class="pc-reset" @click="reset">重置</button>
        </div>
      </aside>

      <!-- 右：阶段康复摘要 -->
      <section v-if="tab === 'summary'" class="pc-card pc-summary">
        <div class="pc-summary-head">
          <div class="pc-card-title">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8"
              stroke-linecap="round" stroke-linejoin="round">
              <rect x="4" y="3.5" width="16" height="17" rx="2" />
              <path d="M8 8h8M8 12h8M8 16h5" />
            </svg>
            阶段康复摘要
          </div>
          <button class="pc-gen" @click="generate">
            <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="1.9"
              stroke-linecap="round" stroke-linejoin="round">
              <path d="M12 16V4M7 9l5-5 5 5" />
              <path d="M4 17v2a2 2 0 002 2h12a2 2 0 002-2v-2" />
            </svg>
            生成最新阶段摘要
          </button>
        </div>
        <p class="pc-summary-sub">{{ stage.stageTitle }}（{{ stage.period }}）</p>

        <div class="pc-summary-box">
          <div class="pc-score">
            <div class="pc-ring">
              <svg viewBox="0 0 60 60">
                <circle cx="30" cy="30" r="25" fill="none" stroke="#e6f1ea" stroke-width="6" />
                <circle cx="30" cy="30" r="25" fill="none" stroke="#2e9b62" stroke-width="6" stroke-linecap="round"
                  :stroke-dasharray="ringDash" transform="rotate(-90 30 30)" />
              </svg>
              <span class="pc-ring-val"><strong>{{ stage.score }}</strong>分</span>
            </div>
            <div class="pc-score-info">
              <span class="pc-kv-label">康复评分</span>
              <span class="pc-score-line">
                <em>{{ stage.scoreLevel }}</em>
                <small>{{ stage.scoreDelta }}</small>
              </span>
            </div>
          </div>
          <div class="pc-kv-col">
            <p><span>当前周次：</span><strong>{{ stage.week }}</strong></p>
            <p><span>康复进度：</span><strong>{{ stage.progress }}</strong></p>
          </div>
          <div class="pc-kv-col">
            <p><span>评估结论：</span><em class="pc-ok">{{ stage.conclusion }}</em></p>
            <p><span>主观疼痛(VAS)：</span><strong>{{ stage.vas }}</strong></p>
          </div>
        </div>

        <div class="pc-chart-head">
          <h3>
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8"
              stroke-linecap="round" stroke-linejoin="round">
              <path d="M4 19V5M4 19h16" />
              <path d="M7 14l4-4 3 3 4-6" />
            </svg>
            疼痛趋势与关节活动度变化 (VAS &amp; ROM Trend)
          </h3>
          <div class="pc-legend">
            <span class="d1">VAS 疼痛评分</span>
            <span class="d2">膝关节活动度 (ROM)</span>
          </div>
        </div>

        <svg class="pc-chart" viewBox="0 0 760 190">
          <line v-for="i in 4" :key="i" x1="26" :y1="26 + (i - 1) * 46" x2="734" :y2="26 + (i - 1) * 46" stroke="#eef2ef"
            stroke-dasharray="4 5" />
          <polygon :points="chart.vasArea" fill="rgba(46,155,98,.08)" />
          <polyline :points="chart.romLine" fill="none" stroke="#7cc9a1" stroke-width="2" />
          <polyline :points="chart.vasLine" fill="none" stroke="#618c78" stroke-width="2" />
          <g v-for="p in chart.romPts" :key="'rom' + p.x">
            <circle :cx="p.x" :cy="p.y" r="3.2" fill="#7cc9a1" />
            <text :x="p.x" :y="p.y - 9" text-anchor="middle" font-size="10.5" fill="#58a781">{{ p.v }}°</text>
          </g>
          <g v-for="p in chart.vasPts" :key="'vas' + p.x">
            <circle :cx="p.x" :cy="p.y" r="3.2" fill="#618c78" />
            <text :x="p.x" :y="p.y + 16" text-anchor="middle" font-size="10.5" fill="#4b6b5b">{{ p.v }}</text>
          </g>
          <text v-for="(w, i) in chart.weeks" :key="w" :x="chart.x(i)" y="182" text-anchor="middle" font-size="10.5"
            fill="#9aa8a0">{{ w }}</text>
        </svg>

        <div class="pc-chart-head pc-bars-head">
          <h3>
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8"
              stroke-linecap="round" stroke-linejoin="round">
              <path d="M5 20V10M12 20V4M19 20v-6" />
            </svg>
            训练完成度拆解
          </h3>
        </div>
        <div class="pc-bars">
          <div class="pc-bar-row" v-for="t in stage.training" :key="t.name">
            <span class="pc-bar-name">{{ t.name }}</span>
            <span class="pc-bar-track"><i :style="{ width: t.percent + '%' }"></i></span>
            <span class="pc-bar-val">{{ t.detail }}</span>
          </div>
        </div>

        <h4 class="pc-advice-title">专家康复建议总结</h4>
        <p class="pc-advice">{{ stage.advice }}</p>
      </section>

      <!-- 右：账号安全 -->
      <section v-else-if="tab === 'security'" class="pc-card pc-security">
        <div class="pc-card-title">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8"
            stroke-linecap="round" stroke-linejoin="round">
            <rect x="4.5" y="10" width="15" height="10" rx="2" />
            <path d="M8 10V7.5a4 4 0 018 0V10" />
          </svg>
          修改登录密码
        </div>
        <p class="pc-card-sub">为保障账号安全，建议定期更换登录密码（不少于 6 位）</p>
        <div class="pc-field">
          <label>原密码</label>
          <el-input v-model="pwd.old" type="password" show-password placeholder="请输入原密码" />
        </div>
        <div class="pc-field">
          <label>新密码</label>
          <el-input v-model="pwd.next" type="password" show-password placeholder="请输入新密码" />
        </div>
        <div class="pc-field">
          <label>确认新密码</label>
          <el-input v-model="pwd.confirm" type="password" show-password placeholder="请再次输入新密码" />
        </div>
        <div class="pc-actions">
          <button class="pc-save" @click="changePwd">保存修改</button>
          <button class="pc-reset" @click="resetPwd">重置</button>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { patientProfile, injuryOptions, stageReport } from '../../api/mockData'

const tab = ref('summary')
const stage = stageReport

const form = reactive({ ...patientProfile })
const pwd = reactive({ old: '', next: '', confirm: '' })

const ringDash = computed(() => {
  const c = 2 * Math.PI * 25
  return `${(c * stageReport.score) / 100} ${c}`
})

const chart = computed(() => {
  const w = 760
  const h = 190
  const padL = 26
  const padR = 26
  const padT = 26
  const padB = 26
  const { weeks, vas, rom } = stageReport.trend
  const stepX = (w - padL - padR) / (weeks.length - 1)
  const x = i => padL + stepX * i
  const yVas = v => padT + (1 - v / 8) * (h - padT - padB)
  const yRom = v => padT + (1 - (v - 70) / 70) * (h - padT - padB)
  const vasPts = vas.map((v, i) => ({ x: x(i), y: yVas(v), v }))
  const romPts = rom.map((v, i) => ({ x: x(i), y: yRom(v), v }))
  const line = pts => pts.map(p => `${p.x},${p.y}`).join(' ')
  return {
    weeks,
    x,
    vasPts,
    romPts,
    vasLine: line(vasPts),
    romLine: line(romPts),
    vasArea: `${padL},${h - padB} ${line(vasPts)} ${w - padR},${h - padB}`
  }
})

function save() {
  if (!form.realName.trim()) return ElMessage.warning('请填写姓名')
  ElMessage.success('个人信息已保存（演示）')
}

function reset() {
  Object.assign(form, patientProfile)
  ElMessage.info('已重置为原始信息')
}

function changeAvatar() {
  ElMessage.info('头像上传功能演示中，暂未开放')
}

function generate() {
  ElMessage.success('已生成最新阶段康复摘要（演示）')
}

function changePwd() {
  if (!pwd.old || !pwd.next || !pwd.confirm) return ElMessage.warning('请完整填写密码信息')
  if (pwd.next.length < 6) return ElMessage.warning('新密码长度不能少于 6 位')
  if (pwd.next !== pwd.confirm) return ElMessage.warning('两次输入的新密码不一致')
  ElMessage.success('密码修改成功（演示）')
  resetPwd()
}

function resetPwd() {
  pwd.old = ''
  pwd.next = ''
  pwd.confirm = ''
}
</script>

<style scoped>
.pc-crumb { display: flex; align-items: center; gap: 8px; font-size: 12.5px; color: var(--text-3); margin-bottom: 14px; }
.pc-crumb span { cursor: pointer; }
.pc-crumb span:first-child { color: var(--g); }
.pc-crumb span:hover { color: var(--g); }
.pc-crumb em { font-style: normal; color: #c3cec8; }
.pc-crumb .cur { color: var(--text-2); cursor: default; }

.pc-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 24px; margin-bottom: 18px; }
.pc-head h1 { font-size: 23px; font-weight: 600; color: var(--text); }
.pc-head p { font-size: 12.5px; color: var(--text-2); margin-top: 7px; }

.pc-tabs { display: flex; align-items: center; gap: 6px; border-bottom: 1px solid var(--line); }
.pc-tabs button {
  position: relative;
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 9px 14px;
  border: 0;
  background: none;
  font-size: 12.5px;
  color: var(--text-2);
  cursor: pointer;
}
.pc-tabs button:hover { color: var(--g); }
.pc-tabs button.on { color: var(--g-dark); font-weight: 600; }
.pc-tabs button.on::after { content: ''; position: absolute; left: 10px; right: 10px; bottom: -1px; height: 2px; background: var(--g); }

.pc-layout { display: grid; grid-template-columns: minmax(0, 400px) minmax(0, 1fr); gap: 16px; align-items: start; }
.pc-layout.is-single { grid-template-columns: minmax(0, 520px); }

.pc-card { background: #fff; border: 1px solid #e8ece9; border-radius: 8px; padding: 20px; }
.pc-card-title { display: flex; align-items: center; gap: 7px; font-size: 15px; font-weight: 600; color: var(--text); }
.pc-card-title svg { color: var(--g); }
.pc-card-sub { font-size: 11.5px; color: var(--text-3); line-height: 1.7; margin-top: 7px; }

/* 表单 */
.pc-avatar-row { display: flex; align-items: center; gap: 13px; margin: 16px 0 18px; }
.pc-avatar {
  width: 54px; height: 54px; flex-shrink: 0; border-radius: 50%;
  background: var(--g-light); color: var(--g-dark);
  display: flex; align-items: center; justify-content: center;
  font-size: 20px; font-weight: 600;
}
.pc-avatar-info { display: flex; flex-direction: column; gap: 5px; }
.pc-avatar-info strong { font-size: 15px; color: var(--text); }
.pc-avatar-info small { display: inline-flex; align-items: center; gap: 4px; font-size: 11.5px; color: var(--g); cursor: pointer; }

.pc-field { margin-bottom: 14px; }
.pc-field label { display: block; font-size: 12px; color: var(--text-2); margin-bottom: 7px; }

.pc-tip {
  display: flex; gap: 7px; margin-top: 4px; padding: 11px 13px;
  background: #eef8f2; border: 1px solid #d9eee2; border-radius: 6px;
  font-size: 11.5px; line-height: 1.7; color: var(--text-2);
}
.pc-tip svg { flex-shrink: 0; margin-top: 2px; color: var(--g); }

.pc-actions { display: flex; gap: 10px; margin-top: 18px; }
.pc-save {
  flex: 1; height: 38px; border: 0; border-radius: 5px;
  background: linear-gradient(90deg, #4cc38a, #1c8f5b); color: #fff;
  font-size: 13px; cursor: pointer;
}
.pc-save:hover { opacity: .93; }
.pc-reset { width: 82px; height: 38px; border: 1px solid var(--line); border-radius: 5px; background: #fff; color: var(--text-2); font-size: 13px; cursor: pointer; }
.pc-reset:hover { border-color: var(--g); color: var(--g); }

/* 阶段摘要 */
.pc-summary-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.pc-gen {
  display: inline-flex; align-items: center; gap: 6px;
  height: 30px; padding: 0 13px; border: 0; border-radius: 5px;
  background: linear-gradient(90deg, #3fb87e, #1f9159); color: #fff; font-size: 12px; cursor: pointer;
}
.pc-gen:hover { opacity: .93; }
.pc-summary-sub { font-size: 11.5px; color: var(--text-3); margin-top: 7px; }

.pc-summary-box {
  display: grid; grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr) minmax(0, 1.15fr);
  gap: 18px; align-items: center;
  margin-top: 14px; padding: 14px 18px;
  background: #f8faf9; border: 1px solid #eef2ef; border-radius: 6px;
}
.pc-score { display: flex; align-items: center; gap: 13px; }
.pc-ring { position: relative; width: 62px; height: 62px; flex-shrink: 0; }
.pc-ring svg { width: 100%; height: 100%; }
.pc-ring-val { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; font-size: 10px; color: var(--text-2); }
.pc-ring-val strong { font-size: 17px; color: var(--g-dark); margin-right: 1px; }
.pc-score-info { display: flex; flex-direction: column; gap: 5px; }
.pc-kv-label { font-size: 11.5px; color: var(--text-3); }
.pc-score-line { display: flex; align-items: center; gap: 7px; }
.pc-score-line em { font-style: normal; font-size: 11.5px; color: var(--g-dark); background: var(--g-light); border-radius: 3px; padding: 1px 6px; }
.pc-score-line small { font-size: 11px; color: var(--text-3); }

.pc-kv-col { display: flex; flex-direction: column; gap: 9px; }
.pc-kv-col p { font-size: 11.5px; color: var(--text-2); }
.pc-kv-col strong { color: var(--text); font-size: 12px; }
.pc-ok { font-style: normal; font-size: 11.5px; color: var(--g-dark); background: var(--g-light); border-radius: 3px; padding: 1px 6px; }

.pc-chart-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-top: 18px; }
.pc-chart-head h3 { display: flex; align-items: center; gap: 6px; font-size: 13px; font-weight: 600; color: var(--text); }
.pc-chart-head h3 svg { color: var(--g); }
.pc-legend { display: flex; align-items: center; gap: 14px; font-size: 11px; color: var(--text-3); }
.pc-legend span { display: inline-flex; align-items: center; gap: 5px; }
.pc-legend span::before { content: ''; width: 7px; height: 7px; border-radius: 50%; }
.pc-legend .d1::before { background: #618c78; }
.pc-legend .d2::before { background: #7cc9a1; }

.pc-chart { width: 100%; height: auto; margin-top: 6px; }

.pc-bars-head { margin-top: 12px; }
.pc-bars { margin-top: 12px; display: flex; flex-direction: column; gap: 11px; }
.pc-bar-row { display: grid; grid-template-columns: minmax(0, 250px) minmax(0, 1fr) 96px; align-items: center; gap: 12px; }
.pc-bar-name { font-size: 11.5px; color: var(--text-2); }
.pc-bar-track { height: 8px; border-radius: 4px; background: #eef2ef; overflow: hidden; }
.pc-bar-track i { display: block; height: 100%; border-radius: 4px; background: linear-gradient(90deg, #4cc38a, #1c8f5b); }
.pc-bar-val { font-size: 11px; color: var(--text-3); text-align: right; }

.pc-advice-title { font-size: 12.5px; font-weight: 600; color: var(--text); margin-top: 18px; }
.pc-advice { font-size: 12px; line-height: 1.9; color: var(--text-2); margin-top: 7px; }

@media (max-width: 1000px) {
  .pc-head { flex-direction: column; align-items: flex-start; }
  .pc-tabs { width: 100%; overflow-x: auto; }
  .pc-layout { grid-template-columns: 1fr; }
  .pc-summary-box { grid-template-columns: 1fr; }
  .pc-bar-row { grid-template-columns: minmax(0, 1fr) 90px; }
  .pc-bar-track { grid-column: 1 / -1; }
}
</style>