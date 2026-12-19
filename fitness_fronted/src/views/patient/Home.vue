<template>
  <div class="portal-full home-page">
    <!-- 首屏 -->
    <section class="hero">
      <div class="hero-deco"></div>
      <div class="portal-inner hero-inner">
        <div class="hero-copy">
          <div class="hero-tag">运动康复 · 专业协作服务平台</div>
          <h1>科学康复<br />安心回归运动</h1>
          <p>记录康复过程，连接专业康复师，借助智能知识问答获取可靠的康复参考信息。</p>
          <div class="hero-actions">
            <button class="hero-btn-solid" @click="$router.push('/patient/requests')">发起求助申请</button>
            <button class="hero-btn-line" @click="$router.push('/patient/ai')">体验 AI 咨询</button>
          </div>
        </div>
        <div class="hero-booking">
          <div class="booking-title">快速联系康复师</div>
          <div class="booking-field">
            <label>选择康复师</label>
            <el-select v-model="selected" placeholder="请选择康复师" style="width:100%">
              <el-option v-for="t in therapists" :key="t.id" :label="t.name + ' · ' + (t.specialty || '康复师')" :value="t.id" />
            </el-select>
          </div>
          <div class="booking-field">
            <label>希望咨询的问题</label>
            <el-input v-model="problem" type="textarea" :rows="2" maxlength="1000" placeholder="简单描述您的情况" />
          </div>
          <div class="booking-field">
            <label>授权范围（基本资料默认授权）</label>
            <div class="booking-checks">
              <span class="fixed">基本资料</span>
              <el-checkbox v-model="auth.exercise">运动记录</el-checkbox>
              <el-checkbox v-model="auth.discomfort">不适记录</el-checkbox>
            </div>
          </div>
          <button class="booking-submit" :disabled="submitting" @click="submitBooking">
            {{ submitting ? '提交中…' : '提交预约申请' }}
          </button>
          <p class="booking-note">待康复师受理前可在“求助申请”中撤回</p>
        </div>
      </div>
    </section>

    <!-- 我的康复概况 -->
    <div class="portal-inner">
      <div class="my-stats">
        <div class="my-stats-label">我的康复概况</div>
        <div class="my-stats-item" v-for="s in statsList" :key="s.label">
          <strong>{{ s.value }}</strong><span>{{ s.label }}</span>
        </div>
        <button class="my-stats-link" @click="$router.push('/patient/records')">查看全部记录 →</button>
      </div>
    </div>

    <!-- 快捷服务 -->
    <section class="portal-inner section">
      <div class="section-head">
        <h2>快捷服务</h2>
        <span>常用功能一步直达</span>
      </div>
      <div class="quick-grid">
        <button class="quick-item" v-for="q in quick" :key="q.title" @click="$router.push(q.path)">
          <span class="quick-no">{{ q.no }}</span>
          <span class="quick-text"><strong>{{ q.title }}</strong><small>{{ q.desc }}</small></span>
          <span class="quick-arrow">→</span>
        </button>
      </div>
    </section>

    <!-- 服务流程 -->
    <section class="section flow-wrap">
      <div class="portal-inner">
        <div class="section-head">
          <h2>服务流程</h2>
          <span>四步开启康复协作</span>
        </div>
        <div class="flow-grid">
          <div class="flow-item" v-for="(f, i) in flow" :key="f.title">
            <div class="flow-line" v-if="i < flow.length - 1"></div>
            <span class="flow-no">{{ i + 1 }}</span>
            <strong>{{ f.title }}</strong>
            <p>{{ f.desc }}</p>
          </div>
        </div>
      </div>
    </section>

    <!-- 康复师与知识 -->
    <section class="portal-inner section two-col">
      <div>
        <div class="section-head">
          <h2>推荐康复师</h2>
          <button class="section-more" @click="$router.push('/patient/therapists')">查看全部 →</button>
        </div>
        <div class="list-box">
          <div class="list-row" v-for="t in therapists" :key="t.id">
            <div class="list-main"><strong>{{ t.name }}</strong><span>{{ t.title || '康复师' }}</span></div>
            <div class="list-sub">{{ t.specialty }}</div>
            <button class="list-link" @click="$router.push('/patient/therapists/' + t.id)">查看</button>
          </div>
          <div v-if="!loading && therapists.length === 0" class="list-empty">暂无可预约的康复师</div>
        </div>
      </div>
      <div>
        <div class="section-head">
          <h2>康复知识</h2>
          <button class="section-more" @click="$router.push('/patient/knowledge')">更多知识 →</button>
        </div>
        <div class="list-box">
          <div class="list-row" v-for="d in knowledge" :key="d.id">
            <div class="list-main"><strong>{{ d.title }}</strong></div>
            <div class="list-sub">{{ d.category }} · {{ fmtDate(d.updatedAt) }}</div>
            <button class="list-link" @click="$router.push('/patient/knowledge/' + d.id)">阅读</button>
          </div>
          <div v-if="!loading && knowledge.length === 0" class="list-empty">暂无康复知识文档</div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getPatientHome, createHelpRequest } from '../../api/patient'
import { fmtDate } from '../../utils/format'

const router = useRouter()
const loading = ref(true)
const submitting = ref(false)
const selected = ref(null)
const problem = ref('')
const auth = reactive({ exercise: true, discomfort: true })
const stats = reactive({ records: 0, requests: 0, serving: 0, summaries: 0 })
const therapists = ref([])
const knowledge = ref([])

const statsList = computed(() => [
  { label: '康复记录', value: stats.records },
  { label: '求助申请', value: stats.requests },
  { label: '服务中', value: stats.serving },
  { label: '阶段总结', value: stats.summaries }
])
const quick = [
  { no: '01', title: '记录康复情况', desc: '运动与不适记录', path: '/patient/records' },
  { no: '02', title: 'AI 智能咨询', desc: '康复知识问答', path: '/patient/ai' },
  { no: '03', title: '寻找康复师', desc: '浏览并发起求助', path: '/patient/therapists' },
  { no: '04', title: '在线沟通', desc: '与服务中康复师交流', path: '/patient/chat' }
]
const flow = [
  { title: '记录康复情况', desc: '填写运动与不适记录' },
  { title: '选择康复师', desc: '浏览资料并发起求助' },
  { title: '授权并沟通', desc: '受理后开启在线交流' },
  { title: '查看阶段总结', desc: '持续跟踪康复进展' }
]

async function loadHome() {
  loading.value = true
  try {
    const data = await getPatientHome()
    Object.assign(stats, data.stats || {})
    therapists.value = data.therapists || []
    knowledge.value = data.knowledge || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

async function submitBooking() {
  if (!selected.value) return ElMessage.warning('请先选择康复师')
  if (!problem.value.trim()) return ElMessage.warning('请填写希望咨询的问题')
  submitting.value = true
  try {
    const authTypes = ['basic']
    if (auth.exercise) authTypes.push('exercise')
    if (auth.discomfort) authTypes.push('discomfort')
    await createHelpRequest({
      therapistId: selected.value,
      description: problem.value.trim(),
      authTypes
    })
    ElMessage.success('求助申请已提交，请等待康复师受理')
    problem.value = ''
    selected.value = null
    router.push('/patient/requests')
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    submitting.value = false
  }
}

onMounted(loadHome)
</script>

<style>
.home-page { background: #fff; }
.hero { position: relative; background: var(--g-dark); color: #fff; overflow: hidden; }
.hero-deco { position: absolute; width: 520px; height: 520px; border: 1px solid rgba(255,255,255,.13); border-radius: 50%; right: -100px; top: -190px; }
.hero-deco::after { content: ''; position: absolute; width: 340px; height: 340px; border: 1px solid rgba(255,255,255,.13); border-radius: 50%; left: 50%; top: 50%; transform: translate(-50%,-50%); }
.hero-inner { position: relative; display: flex; align-items: center; gap: 60px; padding: 54px 0 58px; }
.hero-copy { flex: 1; }
.hero-tag { display: inline-block; border: 1px solid rgba(255,255,255,.4); padding: 5px 12px; font-size: 12px; letter-spacing: 1px; margin-bottom: 20px; }
.hero-copy h1 { font-size: 42px; line-height: 1.35; font-weight: 600; letter-spacing: 2px; }
.hero-copy p { margin-top: 18px; font-size: 14px; line-height: 1.9; color: #cfe7d8; max-width: 460px; }
.hero-actions { display: flex; gap: 12px; margin-top: 30px; }
.hero-btn-solid { height: 40px; padding: 0 24px; border: 1px solid #fff; background: #fff; color: var(--g-dark); font-size: 14px; cursor: pointer; }
.hero-btn-line { height: 40px; padding: 0 24px; border: 1px solid rgba(255,255,255,.65); background: transparent; color: #fff; font-size: 14px; cursor: pointer; }
.hero-btn-solid:hover { background: #f0f8f3; }
.hero-btn-line:hover { border-color: #fff; }
.hero-booking { width: 340px; flex-shrink: 0; background: #fff; padding: 22px 24px; color: var(--text); }
.booking-title { font-size: 16px; font-weight: 600; padding-bottom: 14px; border-bottom: 1px solid var(--line); margin-bottom: 18px; }
.booking-field { margin-bottom: 15px; }
.booking-field label { display: block; font-size: 12px; color: var(--text-2); margin-bottom: 7px; }
.booking-checks { display: flex; gap: 12px; align-items: center; flex-wrap: wrap; }
.booking-checks .fixed { padding: 4px 10px; border: 1px solid var(--g); font-size: 12px; color: var(--g); background: var(--g-light); }
.booking-submit { width: 100%; height: 40px; background: var(--g); color: #fff; border: 0; font-size: 14px; cursor: pointer; margin-top: 4px; }
.booking-submit:hover { background: var(--g-dark); }
.booking-submit:disabled { opacity: .7; cursor: not-allowed; }
.booking-note { font-size: 11px; color: var(--text-3); margin-top: 10px; text-align: center; }
.my-stats { display: flex; align-items: center; border: 1px solid var(--line); border-top: 0; background: #fff; }
.my-stats-label { font-size: 14px; font-weight: 600; padding: 18px 26px; border-right: 1px solid var(--line); white-space: nowrap; }
.my-stats-item { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: center; padding: 16px 8px; border-right: 1px solid var(--line); }
.my-stats-item strong { font-size: 22px; color: var(--g); line-height: 1.2; }
.my-stats-item span { font-size: 12px; color: var(--text-2); margin-top: 4px; }
.my-stats-link { border: 0; background: none; color: var(--g); font-size: 13px; cursor: pointer; padding: 0 22px; white-space: nowrap; }
.section { padding-top: 34px; }
.section-head { display: flex; align-items: baseline; gap: 14px; margin-bottom: 16px; }
.section-head h2 { font-size: 19px; font-weight: 600; position: relative; padding-left: 12px; }
.section-head h2::before { content: ''; position: absolute; left: 0; top: 4px; bottom: 4px; width: 3px; background: var(--g); }
.section-head span { font-size: 12px; color: var(--text-3); }
.section-more { margin-left: auto; border: 0; background: none; color: var(--g); font-size: 13px; cursor: pointer; }
.quick-grid { display: grid; grid-template-columns: repeat(4, 1fr); border: 1px solid var(--line); }
.quick-item { display: flex; align-items: center; gap: 12px; text-align: left; padding: 20px 18px; background: #fff; border: 0; border-right: 1px solid var(--line); cursor: pointer; }
.quick-item:last-child { border-right: 0; }
.quick-item:hover { background: var(--g-light); }
.quick-no { font-size: 18px; color: var(--g); font-weight: 600; }
.quick-text { display: flex; flex-direction: column; }
.quick-text strong { font-size: 14px; color: var(--text); }
.quick-text small { font-size: 12px; color: var(--text-3); margin-top: 4px; }
.quick-arrow { margin-left: auto; color: var(--g); font-size: 16px; }
.flow-wrap { background: #f7faf8; padding: 32px 0; border-top: 1px solid var(--line); border-bottom: 1px solid var(--line); }
.flow-grid { display: grid; grid-template-columns: repeat(4,1fr); }
.flow-item { position: relative; text-align: center; padding: 4px 10px; }
.flow-line { position: absolute; top: 19px; left: 50%; width: 100%; height: 1px; background: #d3e4d9; }
.flow-no { position: relative; display: inline-flex; align-items: center; justify-content: center; width: 38px; height: 38px; border: 1px solid var(--g); background: #fff; color: var(--g); font-size: 15px; font-weight: 600; }
.flow-item strong { display: block; margin-top: 14px; font-size: 14px; }
.flow-item p { font-size: 12px; color: var(--text-2); margin-top: 6px; }
.two-col { display: grid; grid-template-columns: 1fr 1fr; gap: 26px; }
.list-box { border: 1px solid var(--line); }
.list-row { display: flex; align-items: center; gap: 14px; padding: 13px 16px; border-bottom: 1px solid var(--line); }
.list-row:last-child { border-bottom: 0; }
.list-main { display: flex; align-items: baseline; gap: 8px; min-width: 150px; }
.list-main strong { font-size: 14px; }
.list-main span { font-size: 12px; color: var(--text-3); }
.list-sub { flex: 1; font-size: 12px; color: var(--text-2); }
.list-link { border: 0; background: none; color: var(--g); font-size: 12px; cursor: pointer; }
.list-empty { padding: 22px; text-align: center; font-size: 12px; color: var(--text-3); }
@media (max-width: 1000px) {
  .hero-inner { flex-direction: column; align-items: stretch; }
  .hero-booking { width: 100%; }
  .quick-grid, .flow-grid { grid-template-columns: repeat(2,1fr); }
  .two-col { grid-template-columns: 1fr; }
}
</style>
