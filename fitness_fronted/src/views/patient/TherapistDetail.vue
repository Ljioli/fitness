<template>
  <div v-if="doctor" class="td-page">
    <!-- 面包屑 -->
    <div class="td-crumb">
      <span @click="$router.push('/patient/home')">首页</span>
      <em>/</em>
      <span @click="$router.push('/patient/therapists')">康复师名录</span>
      <em>/</em>
      <span class="cur">{{ doctor.name }} {{ doctor.title }}</span>
    </div>

    <div class="td-layout">
      <!-- 左侧 -->
      <div class="td-main">
        <!-- 个人资料 -->
        <section class="td-profile">
          <div class="td-photo">
            <img :src="doctor.photo" :alt="doctor.name" />
          </div>
          <div class="td-info">
            <div class="td-name-row">
              <h1>{{ doctor.name }}</h1>
              <span class="td-title">{{ doctor.title }}</span>
              <span class="td-badge">
                <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <circle cx="12" cy="9" r="5" />
                  <path d="M8.5 13.2L7 21l5-2.6L17 21l-1.5-7.8" />
                </svg>
                {{ doctor.years }}
              </span>
              <span class="td-badge">
                <svg viewBox="0 0 24 24" width="12" height="12" fill="currentColor">
                  <path d="M12 2l2.9 6.6 7.1.7-5.4 4.8 1.6 7-6.2-3.7-6.2 3.7 1.6-7L2 9.3l7.1-.7L12 2z" />
                </svg>
                {{ doctor.expertTag }}
              </span>
            </div>
            <p class="td-org">{{ doctor.org }}</p>

            <div class="td-stats">
              <div v-for="s in doctor.stats" :key="s.label">
                <span>{{ s.label }}</span>
                <strong>{{ s.value }}</strong>
              </div>
            </div>

            <div class="td-expertise">
              <span class="td-label">擅长领域</span>
              <div class="td-tags">
                <span v-for="t in doctor.expertise" :key="t">{{ t }}</span>
              </div>
            </div>

            <p class="td-bio">{{ doctor.bio }}</p>
          </div>
        </section>

        <!-- 临床康复案例 -->
        <section class="td-card">
          <h2>临床康复案例</h2>
          <div class="td-cases">
            <div class="td-case" v-for="c in doctor.cases" :key="c.title">
              <div class="td-case-head">
                <h3>{{ c.title }}</h3>
                <svg viewBox="0 0 24 24" width="26" height="26" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M4 19V5M4 19h16" />
                  <path d="M7 15l4-5 3 3 4-6" />
                </svg>
              </div>
              <div class="td-case-tags">
                <span v-for="t in c.tags" :key="t">{{ t }}</span>
              </div>
              <p>{{ c.desc }}</p>
            </div>
          </div>
        </section>

        <!-- 患者评价 -->
        <section class="td-card">
          <div class="td-review-head">
            <h2>患者评价与反馈</h2>
            <div class="td-score">
              综合评分 <strong>{{ doctor.rating }}</strong> / 5.0
              <span class="td-stars">★★★★★</span>
            </div>
          </div>
          <div class="td-reviews">
            <div class="td-review" v-for="r in doctor.reviews" :key="r.name">
              <div class="td-review-name">
                <strong>{{ r.name }}</strong>
                <span>{{ r.tag }}</span>
              </div>
              <p>{{ r.content }}</p>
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
              <div><strong>授予数据权限</strong><p>授予运动与健康数据查看权限</p></div>
            </div>
            <div class="td-step">
              <i>
                <svg viewBox="0 0 24 24" width="11" height="11" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M22 2L11 13" />
                  <path d="M22 2l-7 20-4-9-9-4 20-7z" />
                </svg>
              </i>
              <div><strong>确认提交</strong><p>提交后等待康复师受理</p></div>
            </div>
          </div>

          <div class="td-textarea">
            <textarea v-model="form.desc" maxlength="500"
              placeholder="例如：前交叉韧带(ACL)重建术后第4周，目前屈膝角度约90度，伴有轻度肿胀，期望恢复跑跳能力及日常上下楼梯..."></textarea>
            <span>{{ form.desc.length }}/500</span>
          </div>

          <div class="td-upload" @click="pickFile">
            <input ref="fileInput" type="file" multiple accept="image/*,.pdf" hidden @change="onFile" />
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <path d="M12 16V4M7 9l5-5 5 5" />
              <path d="M4 17v2a2 2 0 002 2h12a2 2 0 002-2v-2" />
            </svg>
            <span>{{ fileName || '点击或拖拽上传 MRI / 出院小结 / 诊断片（限制10MB以内）' }}</span>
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
                <strong>授予运动记录与不适记录权限</strong>
                <p>允许康复师查阅近 30 天记录、运动频率及疼痛自评记录</p>
              </div>
              <el-switch v-model="form.exerciseAuth" />
            </div>
            <div class="td-auth-row">
              <div class="td-auth-text">
                <strong>授予智能可穿戴设备及体征监测数据权限</strong>
                <p>允许查看心率、步态及日常运动轨迹</p>
              </div>
              <el-switch v-model="form.deviceAuth" />
            </div>
          </div>

          <button class="td-submit" @click="submit">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="currentColor">
              <path d="M12 2l1.7 5.6L19.5 9l-5.8 1.4L12 16l-1.7-5.6L4.5 9l5.8-1.4L12 2z" />
            </svg>
            提交求助申请
          </button>

          <div class="td-links">
            <span @click="$router.push('/patient/requests')">
              <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                <circle cx="12" cy="12" r="9" />
                <path d="M12 11v5M12 8v.2" />
              </svg>
              查看申请状态 / 重新提交
            </span>
            <a @click="$router.push('/patient/requests')">查看历史申请记录</a>
          </div>
        </div>
      </aside>
    </div>
  </div>

  <div v-else class="td-empty">康复师信息不存在或已下架</div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { therapists } from '../../api/mockData'

const route = useRoute()
const router = useRouter()
const doctor = computed(() => therapists.find(t => String(t.id) === route.params.id))

const form = ref({ desc: '', exerciseAuth: true, deviceAuth: true })
const fileName = ref('')
const fileInput = ref(null)

function pickFile() {
  fileInput.value?.click()
}
function onFile(e) {
  const files = Array.from(e.target.files || [])
  if (!files.length) return
  const tooBig = files.find(f => f.size > 10 * 1024 * 1024)
  if (tooBig) {
    ElMessage.warning('单个文件不能超过 10MB')
    e.target.value = ''
    return
  }
  fileName.value = files.map(f => f.name).join('、')
}
function submit() {
  if (!form.value.desc.trim()) {
    ElMessage.warning('请先填写康复诉求')
    return
  }
  ElMessage.success('求助申请已提交，等待' + doctor.value.name + '受理')
  router.push('/patient/requests')
}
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

/* 个人资料 */
.td-profile { display: flex; gap: 22px; padding: 20px; background: #fff; border: 1px solid #e8ece9; border-radius: 8px; }
.td-photo { width: 196px; height: 236px; flex-shrink: 0; border-radius: 4px; overflow: hidden; background: #eef2ef; }
.td-photo img { width: 100%; height: 100%; object-fit: cover; display: block; }
.td-info { flex: 1; min-width: 0; }
.td-name-row { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; }
.td-name-row h1 { font-size: 25px; font-weight: 600; color: var(--text); }
.td-title { font-size: 13px; color: var(--text-2); }
.td-badge { display: inline-flex; align-items: center; gap: 4px; padding: 3px 9px; background: var(--g-light); color: var(--g-dark); border-radius: 3px; font-size: 11px; }
.td-org { font-size: 12.5px; color: var(--text-2); margin-top: 9px; }

.td-stats { display: flex; margin: 18px 0 16px; }
.td-stats > div { padding-right: 30px; margin-right: 30px; border-right: 1px solid var(--line); }
.td-stats > div:last-child { padding-right: 0; margin-right: 0; border-right: 0; }
.td-stats span { display: block; font-size: 12px; color: var(--text-3); }
.td-stats strong { display: block; margin-top: 5px; font-size: 22px; font-weight: 600; color: var(--g); line-height: 1.2; }

.td-expertise { margin-bottom: 14px; }
.td-label { font-size: 12.5px; font-weight: 600; color: var(--text); }
.td-tags { display: flex; flex-wrap: wrap; gap: 7px; margin-top: 9px; }
.td-tags span { padding: 4px 10px; background: #f6f8f7; border: 1px solid var(--line); border-radius: 3px; font-size: 11.5px; color: var(--text-2); }
.td-bio { font-size: 12.5px; line-height: 1.9; color: var(--text-2); }

/* 通用卡片 */
.td-card { background: #fff; border: 1px solid #e8ece9; border-radius: 8px; padding: 20px; }
.td-card h2 { font-size: 16px; font-weight: 600; color: var(--text); }

/* 案例 */
.td-cases { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; margin-top: 16px; }
.td-case { border: 1px solid var(--line); border-radius: 4px; padding: 14px 16px; }
.td-case-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; }
.td-case-head h3 { font-size: 13.5px; font-weight: 600; line-height: 1.6; color: var(--text); }
.td-case-head svg { flex-shrink: 0; color: #7cc9a1; }
.td-case-tags { display: flex; flex-wrap: wrap; gap: 6px; margin: 10px 0 9px; }
.td-case-tags span { padding: 2px 8px; background: #f6f8f7; border: 1px solid var(--line); border-radius: 3px; font-size: 10.5px; color: var(--text-2); }
.td-case p { font-size: 12px; line-height: 1.8; color: var(--text-2); }

/* 评价 */
.td-review-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.td-score { font-size: 12px; color: var(--text-2); }
.td-score strong { font-size: 16px; color: var(--g); }
.td-stars { color: #e0a52a; letter-spacing: 1px; margin-left: 4px; }
.td-reviews { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; margin-top: 16px; }
.td-review { border: 1px solid var(--line); border-radius: 4px; padding: 14px 16px; }
.td-review-name { display: flex; align-items: center; gap: 8px; }
.td-review-name strong { font-size: 12.5px; color: var(--text); }
.td-review-name span { font-size: 11px; color: var(--text-3); }
.td-review p { font-size: 12px; line-height: 1.8; color: var(--text-2); margin-top: 8px; }

/* 右侧申请卡 */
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
.td-textarea textarea { width: 100%; height: 82px; border: 0; outline: none; resize: none; background: transparent; font-size: 12px; line-height: 1.7; color: var(--text); font-family: inherit; }
.td-textarea textarea::placeholder { color: var(--text-3); }
.td-textarea > span { position: absolute; right: 10px; bottom: 7px; font-size: 10.5px; color: var(--text-3); }

.td-upload { display: flex; align-items: center; justify-content: center; gap: 6px; margin-top: 12px; padding: 12px 10px; border: 1px dashed #d5ded8; border-radius: 4px; color: var(--text-3); font-size: 11.5px; cursor: pointer; text-align: center; line-height: 1.5; }
.td-upload:hover { border-color: var(--g); color: var(--g); }

.td-auth { margin-top: 12px; padding: 14px; background: #eef8f2; border: 1px solid #d9eee2; border-radius: 6px; }
.td-auth-title { display: flex; align-items: center; gap: 6px; font-size: 12px; font-weight: 600; color: var(--g-dark); }
.td-auth-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-top: 12px; }
.td-auth-text strong { display: block; font-size: 11.5px; color: var(--text); line-height: 1.5; }
.td-auth-text p { font-size: 10.5px; color: var(--text-3); margin-top: 3px; line-height: 1.5; }

.td-submit { width: 100%; height: 42px; margin-top: 16px; border: 0; border-radius: 5px; display: flex; align-items: center; justify-content: center; gap: 6px; background: linear-gradient(90deg, #4cc38a, #1c8f5b); color: #fff; font-size: 13.5px; cursor: pointer; }
.td-submit:hover { opacity: .92; }
.td-links { text-align: center; margin-top: 14px; }
.td-links span { display: inline-flex; align-items: center; gap: 5px; font-size: 11.5px; color: var(--text-2); cursor: pointer; }
.td-links span:hover { color: var(--g); }
.td-links a { display: block; margin-top: 8px; font-size: 11.5px; color: var(--g); cursor: pointer; }
.td-empty { text-align: center; padding: 60px 0; color: var(--text-3); font-size: 13px; }

@media (max-width: 1000px) {
  .td-layout { grid-template-columns: 1fr; }
  .td-side { position: static; }
  .td-profile { flex-direction: column; }
  .td-photo { width: 100%; height: 240px; }
  .td-cases, .td-reviews { grid-template-columns: 1fr; }
}
</style>