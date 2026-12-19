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
          <span class="line">{{ processText(doc.processStatus) }}</span>
        </div>

        <h1>{{ doc.title }}</h1>

        <div class="kb-meta-line">
          <span>最近更新：{{ fmtDateTime(doc.updatedAt) }}</span>
          <div class="kb-font-switch">
            <button :class="{ on: large }" @click="large = !large">调整字号 AA</button>
          </div>
        </div>

        <p class="kb-intro">{{ doc.description || '该文档暂无描述内容。' }}</p>

        <div class="kb-body">
          <h2>文档内容说明</h2>
          <p v-if="doc.processStatus === 'completed'">
            本文档已完成处理，可结合康复师指导进行学习与训练。如训练过程中出现明显疼痛、肿胀加重或其他不适，请暂停训练并及时联系康复师或就医。
          </p>
          <p v-else>
            本文档已上传至康复知识库，详细正文内容待管理员完成文档处理后展示。当前您可先阅读上方文档摘要，或向康复师咨询相关内容。
          </p>
        </div>

        <div class="kb-warning">
          <div class="kb-warning-title">康复训练注意事项</div>
          <ul>
            <li>训练前充分热身，训练中循序渐进，避免突发加量。</li>
            <li>出现剧烈疼痛、关节明显肿胀或活动受限加重时应立即停止。</li>
            <li>康复计划需结合个人情况调整，必要时请咨询专业康复师或就医。</li>
          </ul>
        </div>
      </article>

      <!-- 右侧栏 -->
      <aside class="kb-side">
        <div class="kb-side-card">
          <div class="kb-side-title">文档信息</div>
          <ul class="kb-info-list">
            <li><span>所属分类</span><strong>{{ doc.category }}</strong></li>
            <li><span>处理状态</span><strong>{{ processText(doc.processStatus) }}</strong></li>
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
import { useRoute, useRouter } from 'vue-router'
import { getKnowledgeDetail } from '../../api/patient'
import { fmtDateTime } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const doc = ref(null)
const loading = ref(true)
const large = ref(false)

function processText(s) {
  if (s === 'completed') return '已处理'
  if (s === 'pending') return '待处理'
  return s || '待处理'
}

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
.kb-tags { display: flex; gap: 8px; }
.kb-tags .solid { padding: 4px 10px; background: var(--g-light); color: var(--g); font-size: 11.5px; border-radius: 3px; }
.kb-tags .line { padding: 4px 10px; border: 1px solid #bcdcc9; color: var(--g); font-size: 11.5px; border-radius: 3px; }
.kb-article h1 { font-size: 25px; line-height: 1.5; font-weight: 600; color: var(--text); margin: 14px 0 12px; }
.kb-meta-line { display: flex; align-items: center; justify-content: space-between; padding-bottom: 14px; border-bottom: 1px solid var(--line); font-size: 12px; color: var(--text-3); }
.kb-font-switch button { border: 1px solid var(--line); background: #fff; color: var(--text-2); font-size: 11.5px; padding: 4px 10px; border-radius: 4px; cursor: pointer; }
.kb-font-switch button.on { border-color: var(--g); color: var(--g); background: var(--g-light); }
.kb-intro { font-size: 14px; line-height: 2; color: var(--text); padding: 16px 0 4px; white-space: pre-wrap; word-break: break-word; }
.kb-body h2 { font-size: 17px; font-weight: 600; color: var(--text); margin: 22px 0 10px; }
.kb-body p { font-size: 13px; line-height: 2; color: var(--text-2); }
.kb-warning { margin-top: 24px; padding: 14px 18px; background: #eef7f2; border: 1px solid #dcefe3; border-radius: 6px; }
.kb-warning-title { font-size: 13.5px; font-weight: 600; color: #2f7d57; }
.kb-warning ul { margin-top: 8px; display: flex; flex-direction: column; gap: 6px; }
.kb-warning li { position: relative; padding-left: 12px; font-size: 12.5px; line-height: 1.9; color: var(--text-2); }
.kb-warning li::before { content: ''; position: absolute; left: 2px; top: 10px; width: 4px; height: 4px; border-radius: 50%; background: #6fb693; }
.is-large .kb-intro, .is-large .kb-body p { font-size: 16px; }

.kb-side-card { background: #fff; border: 1px solid #e8ece9; border-radius: 8px; padding: 18px 20px; margin-bottom: 16px; }
.kb-side-title { font-size: 14px; font-weight: 600; color: var(--text); margin-bottom: 10px; }
.kb-info-list li { display: flex; justify-content: space-between; gap: 10px; padding: 8px 0; border-bottom: 1px solid var(--line); font-size: 12.5px; }
.kb-info-list li:last-child { border-bottom: 0; }
.kb-info-list span { color: var(--text-3); }
.kb-info-list strong { color: var(--text); font-weight: 500; text-align: right; }
.kb-links { display: flex; flex-direction: column; gap: 10px; }
.kb-links a { font-size: 12.5px; color: var(--g); cursor: pointer; }
.kb-links a:hover { text-decoration: underline; }
.kb-empty { text-align: center; padding: 60px 0; color: var(--text-3); font-size: 13px; }

@media (max-width: 900px) {
  .kb-layout { grid-template-columns: 1fr; }
}
</style>
