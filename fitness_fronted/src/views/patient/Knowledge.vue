<template>
  <div class="kb-page">
    <!-- 页面标题 + 搜索 -->
    <div class="kb-head">
      <div class="kb-head-text">
        <h1>康复知识库</h1>
        <p>运动康复指南、损伤恢复与科学训练知识储备</p>
      </div>
      <div class="kb-tools">
        <div class="kb-search">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"
            stroke-linecap="round" stroke-linejoin="round">
            <circle cx="11" cy="11" r="7" />
            <path d="M20 20l-3.6-3.6" />
          </svg>
          <input v-model="keyword" type="text" placeholder="搜索康复知识标题或描述..." />
          <button v-if="keyword" class="kb-clear" @click="keyword = ''">×</button>
        </div>
        <button class="kb-filter" title="重置筛选" @click="resetFilter">
          <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2"
            stroke-linecap="round" stroke-linejoin="round">
            <path d="M3 5h18l-7.2 8.2V19l-3.6-1.8v-4L3 5z" />
          </svg>
        </button>
      </div>
    </div>

    <!-- 分类 -->
    <div class="kb-tabs">
      <button v-for="c in categories" :key="c" :class="{ active: category === c }" @click="category = c">
        {{ c }}
      </button>
    </div>

    <!-- 卡片网格 -->
    <div v-loading="loading" class="kb-body-wrap">
      <div v-if="docs.length" class="kb-grid">
        <article class="kb-card" v-for="d in docs" :key="d.id" @click="openDetail(d)">
          <div class="kb-cover" :class="'cat-' + (coverIndex(d.category) % 4)">
            <span class="kb-cover-cat">{{ d.category }}</span>
            <span class="kb-cover-icon">{{ (d.title || '知').slice(0, 1) }}</span>
          </div>
          <div class="kb-info">
            <h3>{{ d.title }}</h3>
            <p class="kb-desc">{{ d.description || '暂无描述' }}</p>
            <div class="kb-meta">
              <span>{{ fmtDate(d.updatedAt) }}</span>
              <span class="kb-arrow">阅读详情 →</span>
            </div>
          </div>
        </article>
      </div>
      <div v-else-if="!loading" class="kb-empty">暂无匹配的知识文档，请调整筛选条件</div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { getKnowledgeList, getKnowledgeCategories } from '../../api/patient'
import { fmtDate } from '../../utils/format'

const router = useRouter()
const loading = ref(true)
const keyword = ref('')
const category = ref('全部')
const categories = ref(['全部'])
const docs = ref([])
let timer = null
let seq = 0

function coverIndex(text) {
  let n = 0
  for (const ch of String(text || '')) n += ch.charCodeAt(0)
  return n
}

async function load() {
  const cur = ++seq
  loading.value = true
  try {
    const params = {}
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (category.value && category.value !== '全部') params.category = category.value
    const data = await getKnowledgeList(params)
    if (cur === seq) docs.value = data || []
  } catch (e) {
    if (cur === seq) docs.value = []
  } finally {
    if (cur === seq) loading.value = false
  }
}

function resetFilter() {
  keyword.value = ''
  category.value = '全部'
}
function openDetail(d) {
  router.push('/patient/knowledge/' + d.id)
}

watch(keyword, () => {
  clearTimeout(timer)
  timer = setTimeout(load, 300)
})
watch(category, load)

onMounted(async () => {
  try {
    const list = (await getKnowledgeCategories()) || []
    categories.value = ['全部', ...list]
  } catch (e) { /* 保持默认分类 */ }
  load()
})
onUnmounted(() => clearTimeout(timer))
</script>

<style scoped>
.kb-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 24px; }
.kb-head-text h1 { font-size: 24px; font-weight: 600; color: var(--text); line-height: 1.3; }
.kb-head-text p { font-size: 12.5px; color: var(--text-3); margin-top: 6px; }
.kb-tools { display: flex; align-items: center; gap: 10px; padding-top: 4px; }
.kb-search { position: relative; display: flex; align-items: center; width: 320px; height: 38px; padding: 0 12px; background: #fff; border: 1px solid var(--g); border-radius: 6px; color: var(--g); }
.kb-search input { flex: 1; height: 100%; border: 0; outline: none; background: transparent; margin-left: 8px; font-size: 12.5px; color: var(--text); }
.kb-search input::placeholder { color: var(--text-3); }
.kb-clear { border: 0; background: transparent; color: var(--text-3); font-size: 16px; line-height: 1; cursor: pointer; padding: 0 2px; }
.kb-filter { width: 38px; height: 38px; flex-shrink: 0; display: flex; align-items: center; justify-content: center; border: 0; border-radius: 6px; background: var(--g); color: #fff; cursor: pointer; }
.kb-filter:hover { background: var(--g-dark); }
.kb-tabs { display: flex; flex-wrap: wrap; gap: 10px; margin: 18px 0; }
.kb-tabs button { height: 32px; padding: 0 18px; border: 1px solid var(--line); border-radius: 16px; background: #fff; color: var(--text-2); font-size: 12.5px; cursor: pointer; transition: all .15s; }
.kb-tabs button:hover { color: var(--g); border-color: var(--g); }
.kb-tabs button.active { background: var(--g); border-color: var(--g); color: #fff; }
.kb-body-wrap { min-height: 140px; }
.kb-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 18px; }
.kb-card { background: #fff; border: 1px solid #e8ece9; border-radius: 8px; overflow: hidden; cursor: pointer; transition: border-color .15s, box-shadow .15s; display: flex; flex-direction: column; }
.kb-card:hover { border-color: #bcdcc9; box-shadow: 0 4px 14px rgba(34, 84, 58, .06); }
.kb-cover { position: relative; height: 118px; display: flex; align-items: center; justify-content: center; }
.kb-cover.cat-0 { background: linear-gradient(135deg, #e8f5ee, #cfe9da); color: #2f7d57; }
.kb-cover.cat-1 { background: linear-gradient(135deg, #eef3fb, #d6e3f5); color: #3b5f96; }
.kb-cover.cat-2 { background: linear-gradient(135deg, #fbf4e8, #f1e0c2); color: #9a6a22; }
.kb-cover.cat-3 { background: linear-gradient(135deg, #f5eef8, #e5d5ee); color: #7a4d92; }
.kb-cover-icon { font-size: 44px; font-weight: 600; opacity: .55; }
.kb-cover-cat { position: absolute; left: 10px; bottom: 10px; padding: 3px 9px; background: rgba(255, 255, 255, .94); border-radius: 3px; font-size: 11px; color: var(--g-dark); }
.kb-info { padding: 13px 14px 12px; display: flex; flex-direction: column; flex: 1; }
.kb-info h3 { font-size: 14.5px; font-weight: 600; line-height: 1.55; color: var(--text); display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; min-height: 45px; }
.kb-desc { font-size: 12px; color: var(--text-2); line-height: 1.7; margin-top: 6px; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; min-height: 40px; }
.kb-meta { display: flex; align-items: center; justify-content: space-between; margin-top: 10px; font-size: 11.5px; color: var(--text-3); }
.kb-arrow { color: var(--g); }
.kb-card:hover .kb-arrow { color: var(--g-dark); }
.kb-empty { text-align: center; padding: 60px 0; color: var(--text-3); font-size: 13px; }
@media (max-width: 900px) {
  .kb-head { flex-direction: column; }
  .kb-search { width: 100%; }
  .kb-tools { width: 100%; }
  .kb-grid { grid-template-columns: repeat(2, 1fr); }
}
</style>
