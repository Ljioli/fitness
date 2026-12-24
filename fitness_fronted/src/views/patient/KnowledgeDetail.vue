<template>
  <div v-if="doc" class="kb-detail">
    <!-- 面包屑 -->
    <div class="kb-crumb">
      <span @click="$router.push('/patient/home')">首页</span>
      <em>/</em>
      <span @click="$router.push('/patient/knowledge')">康复知识库</span>
      <em>/</em>
      <span class="cur">{{ doc.title }}</span>
    </div>

    <div class="kb-layout">
      <!-- 正文 -->
      <article class="kb-article" :class="{ 'is-large': large }">
        <div class="kb-tags">
          <span class="solid">{{ doc.category }}</span>
          <span v-if="doc.bodyPartText" class="line">{{ doc.bodyPartText }}</span>
          <span v-if="doc.rehabStageText" class="line">{{ doc.rehabStageText }}</span>
        </div>

        <h1>{{ doc.title }}</h1>

        <div class="kb-meta-line">
          <span>最近更新：{{ fmtDateTime(doc.updatedAt) }}</span>
          <div class="kb-font-switch">
            <button :class="{ on: large }" @click="large = !large">调整字号 AA</button>
          </div>
        </div>

        <div v-if="doc.recommended && doc.recommendReason" class="kb-rec-banner">
          <span class="kb-rec-badge">推荐依据</span>
          <span>{{ doc.recommendReason }}</span>
        </div>

        <section class="kb-section">
          <h2>适用情况</h2>
          <p class="kb-intro">{{ doc.description || '暂未填写适用情况说明，具体请遵医嘱或咨询康复师。' }}</p>
        </section>

        <section class="kb-section">
          <h2>知识正文</h2>
          <div class="kb-content">{{ doc.content }}</div>
        </section>

        <div class="kb-warning">
          <div class="kb-warning-title">禁忌与注意事项</div>
          <p class="kb-warning-text">{{ doc.contraindications || '暂未填写特别禁忌说明；训练中如有明显疼痛、肿胀加重或其他不适，请暂停训练并及时咨询康复师或就医。' }}</p>
        </div>

        <div v-if="doc.tags && doc.tags.length" class="kb-doc-tags">
          <span v-for="t in doc.tags" :key="t">{{ t }}</span>
        </div>

        <div class="kb-source">
          <span>来源：</span>
          <strong>{{ doc.source || '未注明来源' }}</strong>
        </div>

        <!-- 底部动作入口：记录训练 / 咨询康复师 / 后续 AI 咨询入口位置 -->
        <div class="kb-actions">
          <button type="button" class="kb-action kb-action--primary" @click="$router.push('/patient/records')">记录训练</button>
          <button type="button" class="kb-action" @click="$router.push('/patient/therapists')">咨询康复师</button>
          <button type="button" class="kb-action kb-action--reserved" disabled title="AI 咨询功能将在后续版本开放">AI 咨询（后续开放）</button>
        </div>
        <p class="kb-actions-note">AI 咨询入口已预留，后续版本开放；知识内容仅作康复教育参考，不能替代康复师或医生的专业意见。</p>
      </article>

      <!-- 右侧栏 -->
      <aside class="kb-side">
        <div class="kb-side-card">
          <div class="kb-side-title">文档信息</div>
          <ul class="kb-info-list">
            <li><span>所属分类</span><strong>{{ doc.category || '—' }}</strong></li>
            <li><span>适用部位</span><strong>{{ doc.bodyPartText || '通用' }}</strong></li>
            <li><span>损伤类型</span><strong>{{ doc.injuryType || '—' }}</strong></li>
            <li><span>康复阶段</span><strong>{{ doc.rehabStageText || '通用' }}</strong></li>
            <li><span>来源</span><strong>{{ doc.source || '未注明来源' }}</strong></li>
            <li><span>更新时间</span><strong>{{ fmtDateTime(doc.updatedAt) }}</strong></li>
          </ul>
        </div>

        <div class="kb-side-card">
          <div class="kb-side-title">继续浏览</div>
          <div class="kb-links">
            <a @click="$router.push('/patient/knowledge')">返回知识库列表 →</a>
            <a @click="$router.push('/patient/therapists')">寻找康复师咨询 →</a>
            <a @click="$router.push('/patient/records')">记录我的康复情况 →</a>
          </div>
        </div>
      </aside>
    </div>
  </div>

  <div v-else-if="!loading" class="kb-empty">知识文档不存在或已下架</div>
  <div v-else class="kb-empty">加载中…</div>
</template>

<script setup>
import { ref, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getKnowledgeDetail } from '../../api/patient'
import { fmtDateTime } from '../../utils/format'

const route = useRoute()
const doc = ref(null)
const loading = ref(true)
const large = ref(false)

async function load() {
  loading.value = true
  doc.value = null
  try {
    doc.value = await getKnowledgeDetail(route.params.id)
  } catch (e) {
    doc.value = null
  } finally {
    loading.value = false
  }
}

watch(() => route.params.id, () => {
  if (route.name === 'PatientKnowledgeDetail') load()
})
onMounted(load)
</script>

<style scoped>
.kb-crumb { display: flex; align-items: center; gap: 8px; font-size: 12.5px; color: var(--text-3); margin-bottom: 14px; }
.kb-crumb span { cursor: pointer; }
.kb-crumb span:first-child { color: var(--g); }
.kb-crumb span:hover { color: var(--g); }
.kb-crumb em { font-style: normal; color: #c3cec8; }
.kb-crumb .cur { color: var(--text-2); cursor: default; }

.kb-layout { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 16px; align-items: start; }

.kb-article { background: #fff; border: 1px solid #e8ece9; border-radius: 8px; padding: 24px 30px 30px; }
.kb-tags { display: flex; flex-wrap: wrap; gap: 8px; }
.kb-tags .solid { padding: 4px 10px; background: var(--g-light); color: var(--g); font-size: 11.5px; border-radius: 3px; }
.kb-tags .line { padding: 4px 10px; border: 1px solid #bcdcc9; color: var(--g); font-size: 11.5px; border-radius: 3px; }
.kb-article h1 { font-size: 25px; line-height: 1.5; font-weight: 600; color: var(--text); margin: 14px 0 12px; }
.kb-meta-line { display: flex; align-items: center; justify-content: space-between; padding-bottom: 14px; border-bottom: 1px solid var(--line); font-size: 12px; color: var(--text-3); }
.kb-font-switch button { border: 1px solid var(--line); background: #fff; color: var(--text-2); font-size: 11.5px; padding: 4px 10px; border-radius: 4px; cursor: pointer; }
.kb-font-switch button.on { border-color: var(--g); color: var(--g); background: var(--g-light); }
.kb-rec-banner { display: flex; align-items: flex-start; gap: 8px; margin-top: 14px; padding: 10px 12px; background: #f4faf6; border: 1px solid #d9eee2; border-radius: 6px; font-size: 12.5px; line-height: 1.7; color: var(--text-2); }
.kb-rec-badge { flex-shrink: 0; padding: 1px 7px; background: var(--g); border-radius: 3px; font-size: 11px; color: #fff; }
.kb-section h2 { font-size: 17px; font-weight: 600; color: var(--text); margin: 22px 0 10px; }
.kb-intro { font-size: 14px; line-height: 2; color: var(--text); white-space: pre-wrap; word-break: break-word; }
.kb-content { font-size: 13.5px; line-height: 2; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
.kb-warning { margin-top: 22px; padding: 14px 18px; background: #eef7f2; border: 1px solid #dcefe3; border-radius: 6px; }
.kb-warning-title { font-size: 13.5px; font-weight: 600; color: #2f7d57; }
.kb-warning-text { margin-top: 8px; font-size: 12.5px; line-height: 1.9; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
.kb-doc-tags { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 18px; }
.kb-doc-tags span { padding: 3px 10px; border: 1px solid var(--line); border-radius: 12px; font-size: 11.5px; color: var(--text-3); }
.kb-source { margin-top: 16px; padding-top: 12px; border-top: 1px dashed var(--line); font-size: 12.5px; line-height: 1.8; color: var(--text-3); word-break: break-word; }
.kb-source strong { color: var(--text-2); font-weight: 500; }
.kb-actions { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 22px; padding-top: 18px; border-top: 1px solid var(--line); }
.kb-action { height: 38px; padding: 0 20px; border: 1px solid var(--line); border-radius: 6px; background: #fff; color: var(--text-2); font-family: inherit; font-size: 13px; cursor: pointer; transition: all .15s; }
.kb-action:hover:not(:disabled) { border-color: var(--g); color: var(--g); }
.kb-action--primary { background: var(--g); border-color: var(--g); color: #fff; }
.kb-action--primary:hover:not(:disabled) { background: var(--g-dark); border-color: var(--g-dark); color: #fff; }
.kb-action--reserved { border-style: dashed; color: var(--text-3); background: #fafcfb; cursor: not-allowed; }
.kb-actions-note { margin-top: 10px; font-size: 11.5px; line-height: 1.7; color: var(--text-3); }
.is-large .kb-intro { font-size: 16px; }
.is-large .kb-content { font-size: 16px; }
.is-large .kb-warning-text { font-size: 15px; }

.kb-side-card { background: #fff; border: 1px solid #e8ece9; border-radius: 8px; padding: 18px 20px; margin-bottom: 16px; }
.kb-side-title { font-size: 14px; font-weight: 600; color: var(--text); margin-bottom: 10px; }
.kb-info-list li { display: flex; justify-content: space-between; gap: 10px; padding: 8px 0; border-bottom: 1px solid var(--line); font-size: 12.5px; }
.kb-info-list li:last-child { border-bottom: 0; }
.kb-info-list span { flex-shrink: 0; color: var(--text-3); }
.kb-info-list strong { color: var(--text); font-weight: 500; text-align: right; word-break: break-word; }
.kb-links { display: flex; flex-direction: column; gap: 10px; }
.kb-links a { font-size: 12.5px; color: var(--g); cursor: pointer; }
.kb-links a:hover { text-decoration: underline; }
.kb-empty { text-align: center; padding: 60px 0; color: var(--text-3); font-size: 13px; }

@media (max-width: 900px) {
  .kb-layout { grid-template-columns: 1fr; }
}
</style>
