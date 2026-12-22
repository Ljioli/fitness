<template>
  <div v-if="doctor" class="td-page">
    <!-- 面包屑 -->
    <div class="td-crumb">
      <span @click="$router.push('/patient/home')">首页</span>
      <em>/</em>
      <span @click="$router.push('/patient/therapists')">康复师名录</span>
      <em>/</em>
      <span class="cur">{{ doctor.name }} {{ doctor.title || '康复师' }}</span>
    </div>

    <div class="td-layout">
      <!-- 左侧 -->
      <div class="td-main">
        <!-- 个人资料 -->
        <section class="td-profile">
          <div class="td-avatar">{{ (doctor.name || '康').slice(0, 1) }}</div>
          <div class="td-info">
            <div class="td-name-row">
              <h1>{{ doctor.name }}</h1>
              <span class="td-title">{{ doctor.title || '康复治疗师' }}</span>
              <span class="td-badge">
                <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <circle cx="12" cy="9" r="5" />
                  <path d="M8.5 13.2L7 21l5-2.6L17 21l-1.5-7.8" />
                </svg>
                审核通过
              </span>
              <span class="td-badge">{{ doctor.source === 'admin_created' ? '平台认证' : '自主入驻' }}</span>
            </div>

            <div class="td-stats">
              <div>
                <span>专业方向</span>
                <strong class="stat-text">{{ doctor.specialty || '运动康复' }}</strong>
              </div>
              <div>
                <span>已完成服务</span>
                <strong>{{ doctor.completedCount || 0 }}<small> 次</small></strong>
              </div>
            </div>

            <p class="td-bio">{{ doctor.introduction || '该康复师暂未填写个人简介。' }}</p>
          </div>
        </section>

        <!-- 可提供的服务 -->
        <section class="td-card">
          <h2>服务说明</h2>
          <div class="td-cases">
            <div class="td-case">
              <div class="td-case-head"><h3>提交求助申请</h3></div>
              <p>选择康复师并填写当前康复诉求，提交后等待康复师受理。待处理状态下可随时撤回申请。</p>
            </div>
            <div class="td-case">
              <div class="td-case-head"><h3>数据授权与查看</h3></div>
              <p>基本资料（含当前康复档案）默认授权；您可自主选择是否授权近 30 天运动记录、不适记录，便于康复师评估您的情况。</p>
            </div>
            <div class="td-case">
              <div class="td-case-head"><h3>在线沟通与指导建议</h3></div>
              <p>康复师受理后即开启在线沟通并建立服务关系，可在服务过程中获得康复指导建议。</p>
            </div>
            <div class="td-case">
              <div class="td-case-head"><h3>服务完成与记录保留</h3></div>
              <p>康复师确认服务完成后，聊天记录将保留为只读，可随时回看历史消息与指导建议。</p>
            </div>
          </div>
        </section>
      </div>

      <!-- 右侧申请卡 -->
      <aside class="td-side">
        <div class="td-apply">
          <h2>提交求助申请</h2>
          <p class="td-en">Sports Rehab Help &amp; Consultation Application</p>

          <div class="td-steps">
            <div class="td-step active">
              <i>1</i>
              <div><strong>描述康复诉求</strong><p>填写症状现状、受伤史与康复目标</p></div>
            </div>
            <div class="td-step active">
              <i>2</i>
              <div><strong>授予数据权限</strong><p>基本资料含康复档案默认授权，运动、不适记录与阶段总结自选</p></div>
            </div>
            <div class="td-step">
              <i>3</i>
              <div><strong>确认提交</strong><p>提交后等待康复师受理</p></div>
            </div>
          </div>

          <div class="td-textarea">
            <textarea v-model="desc" maxlength="1000"
              placeholder="例如：前交叉韧带重建术后第4周，目前屈膝角度约90度，伴有轻度肿胀，期望恢复跑跳能力及日常上下楼梯..."></textarea>
            <span>{{ desc.length }}/1000</span>
          </div>

          <div class="td-rehab">
            <div class="td-rehab-title">当前康复档案摘要</div>
            <template v-if="profile?.rehabSummary">
              <strong>{{ profile.rehabSummary }}</strong>
              <p>提交申请后，康复师受理时可在授权数据中查看当前康复档案（受伤部位、损伤类型、康复阶段、日期、目标、症状、禁忌、过敏史等）。</p>
            </template>
            <template v-else>
              <p>{{ profile?.profileCompleted === false ? '您尚未完善康复档案，提交申请时暂无档案摘要可带入。完善后可自动展示。' : '正在读取康复档案…' }}</p>
              <button v-if="profile?.profileCompleted === false" type="button" class="td-rehab-link"
                @click="$router.push('/patient/profile?tab=rehab')">去完善康复档案 →</button>
            </template>
          </div>

          <div class="td-auth">
            <div class="td-auth-title">
              <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                <path d="M12 3l7 3v6c0 4-3 7-7 9-4-2-7-5-7-9V6l7-3z" />
                <path d="M9 12l2 2 4-4" />
              </svg>
              数据授权许可（数据权限授予）
            </div>
            <div class="td-auth-row">
              <div class="td-auth-text">
                <strong>基本资料（含当前康复档案）</strong>
                <p>姓名、性别、出生日期、身高体重、既往病史，以及受伤部位、损伤类型、康复阶段、康复目标、禁忌等当前康复档案信息（默认授权）</p>
              </div>
              <el-tag size="small" type="success">已授权</el-tag>
            </div>
            <div class="td-auth-row">
              <div class="td-auth-text">
                <strong>近 30 天运动记录</strong>
                <p>允许康复师查阅运动项目、时长、强度与备注</p>
              </div>
              <el-switch v-model="exerciseAuth" />
            </div>
            <div class="td-auth-row">
              <div class="td-auth-text">
                <strong>近 30 天不适记录</strong>
                <p>允许康复师查阅不适部位、程度及描述</p>
              </div>
              <el-switch v-model="discomfortAuth" />
            </div>
            <div class="td-auth-row">
              <div class="td-auth-text">
                <strong>阶段总结（可选）</strong>
                <p>允许康复师查看您已生成的阶段总结（统计周期、指标与正文），未生成时为空</p>
              </div>
              <el-switch v-model="aiSummaryAuth" />
            </div>
          </div>

          <button class="td-submit" :disabled="submitting" @click="submit">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="currentColor">
              <path d="M12 2l1.7 5.6L19.5 9l-5.8 1.4L12 16l-1.7-5.6L4.5 9l5.8-1.4L12 2z" />
            </svg>
            {{ submitting ? '提交中…' : '提交求助申请' }}
          </button>

          <div class="td-links">
            <a @click="$router.push('/patient/requests')">查看历史申请记录与进度 →</a>
          </div>
        </div>
      </aside>
    </div>
  </div>

  <div v-else-if="!loading" class="td-empty">康复师信息不存在或已下架</div>
  <div v-else class="td-empty">加载中…</div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getTherapistDetail, getPatientProfile, createHelpRequest } from '../../api/patient'

const route = useRoute()
const router = useRouter()
const doctor = ref(null)
const profile = ref(null)
const loading = ref(true)
const submitting = ref(false)
const desc = ref('')
const exerciseAuth = ref(true)
const discomfortAuth = ref(true)
const aiSummaryAuth = ref(true)

async function load() {
  loading.value = true
  doctor.value = null
  const [doctorRes, profileRes] = await Promise.allSettled([
    getTherapistDetail(route.params.id),
    getPatientProfile()
  ])
  if (doctorRes.status === 'fulfilled') {
    doctor.value = doctorRes.value
  }
  if (profileRes.status === 'fulfilled') {
    profile.value = profileRes.value || null
  }
  loading.value = false
}

async function submit() {
  if (!desc.value.trim()) return ElMessage.warning('请先填写康复诉求')
  if (desc.value.trim().length > 1000) return ElMessage.warning('求助描述不能超过1000字')
  submitting.value = true
  try {
    const authTypes = ['basic']
    if (exerciseAuth.value) authTypes.push('exercise')
    if (discomfortAuth.value) authTypes.push('discomfort')
    if (aiSummaryAuth.value) authTypes.push('ai_summary')
    await createHelpRequest({
      therapistId: Number(doctor.value.id),
      description: desc.value.trim(),
      authTypes
    })
    ElMessage.success('求助申请已提交，等待' + doctor.value.name + '受理')
    router.push('/patient/requests')
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    submitting.value = false
  }
}

watch(() => route.params.id, () => {
  if (route.name === 'PatientTherapistDetail') load()
})
onMounted(load)
</script>

<style scoped>
.td-crumb { display: flex; align-items: center; gap: 8px; font-size: 12.5px; color: var(--text-3); margin-bottom: 14px; }
.td-crumb span { cursor: pointer; }
.td-crumb span:first-child { color: var(--g); }
.td-crumb span:hover { color: var(--g); }
.td-crumb em { font-style: normal; color: #c3cec8; }
.td-crumb .cur { color: var(--text-2); cursor: default; }

.td-layout { display: grid; grid-template-columns: minmax(0, 1fr) 340px; gap: 16px; align-items: start; }
.td-main { display: flex; flex-direction: column; gap: 16px; }

.td-profile { display: flex; gap: 22px; padding: 20px; background: #fff; border: 1px solid #e8ece9; border-radius: 8px; }
.td-avatar { width: 120px; height: 120px; flex-shrink: 0; border-radius: 6px; background: var(--g-light); color: var(--g-dark); display: flex; align-items: center; justify-content: center; font-size: 46px; font-weight: 600; }
.td-info { flex: 1; min-width: 0; }
.td-name-row { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; }
.td-name-row h1 { font-size: 25px; font-weight: 600; color: var(--text); }
.td-title { font-size: 13px; color: var(--text-2); }
.td-badge { display: inline-flex; align-items: center; gap: 4px; padding: 3px 9px; background: var(--g-light); color: var(--g-dark); border-radius: 3px; font-size: 11px; }
.td-stats { display: flex; margin: 18px 0 16px; }
.td-stats > div { padding-right: 30px; margin-right: 30px; border-right: 1px solid var(--line); }
.td-stats > div:last-child { padding-right: 0; margin-right: 0; border-right: 0; }
.td-stats span { display: block; font-size: 12px; color: var(--text-3); }
.td-stats strong { display: block; margin-top: 5px; font-size: 22px; font-weight: 600; color: var(--g); line-height: 1.3; }
.td-stats strong small { font-size: 12px; font-weight: 400; color: var(--text-2); }
.td-stats .stat-text { font-size: 16px; }
.td-bio { font-size: 12.5px; line-height: 1.9; color: var(--text-2); white-space: pre-wrap; }

.td-card { background: #fff; border: 1px solid #e8ece9; border-radius: 8px; padding: 20px; }
.td-card h2 { font-size: 16px; font-weight: 600; color: var(--text); }
.td-cases { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; margin-top: 16px; }
.td-case { border: 1px solid var(--line); border-radius: 4px; padding: 14px 16px; }
.td-case-head h3 { font-size: 13.5px; font-weight: 600; line-height: 1.6; color: var(--text); }
.td-case p { font-size: 12px; line-height: 1.8; color: var(--text-2); margin-top: 8px; }

.td-side { position: sticky; top: 16px; }
.td-apply { background: #fff; border: 1.5px solid #b9e3cb; border-radius: 8px; padding: 20px; box-shadow: 0 0 0 4px rgba(46, 155, 98, .04); }
.td-apply h2 { font-size: 18px; font-weight: 600; color: var(--text); }
.td-en { font-size: 10.5px; color: var(--text-3); margin-top: 4px; letter-spacing: .2px; }

.td-steps { margin: 18px 0 14px; }
.td-step { position: relative; display: flex; gap: 11px; padding-bottom: 16px; }
.td-step:last-child { padding-bottom: 0; }
.td-step:not(:last-child)::after { content: ''; position: absolute; left: 9.5px; top: 24px; bottom: 2px; width: 1px; background: #cfe8da; }
.td-step i { width: 20px; height: 20px; flex-shrink: 0; border-radius: 50%; background: #eef1ef; color: #a7b5ae; display: flex; align-items: center; justify-content: center; font-size: 11px; font-style: normal; }
.td-step.active i { background: var(--g); color: #fff; }
.td-step strong { display: block; font-size: 12.5px; color: var(--text); line-height: 1.4; }
.td-step.active strong { color: var(--g-dark); }
.td-step p { font-size: 11px; color: var(--text-3); margin-top: 3px; line-height: 1.5; }

.td-textarea { position: relative; border: 1px solid var(--line); border-radius: 4px; background: #f8faf9; padding: 10px 12px 24px; }
.td-textarea textarea { width: 100%; height: 92px; border: 0; outline: none; resize: none; background: transparent; font-size: 12px; line-height: 1.7; color: var(--text); font-family: inherit; }
.td-textarea textarea::placeholder { color: var(--text-3); }
.td-textarea > span { position: absolute; right: 10px; bottom: 7px; font-size: 10.5px; color: var(--text-3); }

.td-rehab { margin-top: 12px; padding: 12px 14px; background: #f7faf8; border: 1px solid var(--line); border-radius: 6px; }
.td-rehab-title { font-size: 11.5px; font-weight: 600; color: var(--text-2); }
.td-rehab strong { display: block; margin-top: 5px; font-size: 13px; line-height: 1.6; color: var(--g-dark); word-break: break-word; }
.td-rehab p { margin-top: 5px; font-size: 11px; line-height: 1.65; color: var(--text-3); word-break: break-word; }
.td-rehab-link { min-height: 32px; margin-top: 4px; padding: 0; border: 0; background: none; color: var(--g-dark); font-family: inherit; font-size: 12px; cursor: pointer; }

.td-auth { margin-top: 12px; padding: 14px; background: #eef8f2; border: 1px solid #d9eee2; border-radius: 6px; }
.td-auth-title { display: flex; align-items: center; gap: 6px; font-size: 12px; font-weight: 600; color: var(--g-dark); }
.td-auth-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-top: 12px; }
.td-auth-text { flex: 1; }
.td-auth-text strong { display: block; font-size: 11.5px; color: var(--text); line-height: 1.5; }
.td-auth-text p { font-size: 10.5px; color: var(--text-3); margin-top: 3px; line-height: 1.5; }

.td-submit { width: 100%; height: 42px; margin-top: 16px; border: 0; border-radius: 5px; display: flex; align-items: center; justify-content: center; gap: 6px; background: linear-gradient(90deg, #4cc38a, #1c8f5b); color: #fff; font-size: 13.5px; cursor: pointer; }
.td-submit:hover { opacity: .92; }
.td-submit:disabled { opacity: .6; cursor: not-allowed; }
.td-links { text-align: center; margin-top: 14px; }
.td-links a { font-size: 11.5px; color: var(--g); cursor: pointer; }
.td-empty { text-align: center; padding: 60px 0; color: var(--text-3); font-size: 13px; }

@media (max-width: 1000px) {
  .td-layout { grid-template-columns: 1fr; }
  .td-side { position: static; }
  .td-profile { flex-direction: column; }
  .td-cases { grid-template-columns: 1fr; }
}
</style>
