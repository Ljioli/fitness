<template>
  <div class="kb-page">
    <!-- 页面标题 + 搜索 -->
    <div class="kb-head">
      <div class="kb-head-text">
        <h1>康复知识库</h1>
        <p>专业的运动康复指南、损伤恢复与科学训练知识储备</p>
      </div>
      <div class="kb-tools">
        <div class="kb-search">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"
            stroke-linecap="round" stroke-linejoin="round">
            <circle cx="11" cy="11" r="7" />
            <path d="M20 20l-3.6-3.6" />
          </svg>
          <input v-model="keyword" type="text" placeholder="搜索康复知识、动作指导或疑问..." />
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
    <div v-if="filtered.length" class="kb-grid">
      <article class="kb-card" v-for="d in filtered" :key="d.id" @click="openDetail(d)">
        <div class="kb-cover">
          <img :src="d.cover" :alt="d.title" loading="lazy" />
          <span class="kb-cat">{{ d.category }}</span>
        </div>
        <div class="kb-body">
          <h3>{{ d.title }}</h3>
          <div class="kb-meta">
            <span>阅读 {{ formatCount(d.readCount) }} · 点赞 {{ d.likeCount }} · {{ d.updatedAt.slice(0, 7) }}</span>
            <span class="kb-arrow">→</span>
          </div>
        </div>
      </article>
    </div>
    <div v-else class="kb-empty">暂无匹配的知识文档，请调整筛选条件</div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { knowledgeDocs, knowledgeCategories } from '../../api/mockData'

const router = useRouter()
const keyword = ref('')
const category = ref('全部')
const categories = knowledgeCategories

const filtered = computed(() => knowledgeDocs.filter(d => {
  if (!d.enabled) return false
  const kw = keyword.value.trim().toLowerCase()
  const matchKw = !kw || d.title.toLowerCase().includes(kw) || d.summary.toLowerCase().includes(kw)
  const matchCat = category.value === '全部' || d.category === category.value
  return matchKw && matchCat
}))

function formatCount(n) {
  return n >= 1000 ? (n / 1000).toFixed(1).replace(/\.0$/, '') + 'k' : String(n)
}
function resetFilter() {
  keyword.value = ''
  category.value = '全部'
}
function openDetail(d) {
  router.push('/patient/knowledge/' + d.id)
}
</script>

<style scoped>
.kb-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
}

.kb-head-text h1 {
  font-size: 24px;
  font-weight: 600;
  color: var(--text);
  line-height: 1.3;
}

.kb-head-text p {
  font-size: 12.5px;
  color: var(--text-3);
  margin-top: 6px;
}

.kb-tools {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-top: 4px;
}

.kb-search {
  position: relative;
  display: flex;
  align-items: center;
  width: 320px;
  height: 38px;
  padding: 0 12px;
  background: #fff;
  border: 1px solid var(--g);
  border-radius: 6px;
  color: var(--g);
}

.kb-search input {
  flex: 1;
  height: 100%;
  border: 0;
  outline: none;
  background: transparent;
  margin-left: 8px;
  font-size: 12.5px;
  color: var(--text);
}

.kb-search input::placeholder {
  color: var(--text-3);
}

.kb-clear {
  border: 0;
  background: transparent;
  color: var(--text-3);
  font-size: 16px;
  line-height: 1;
  cursor: pointer;
  padding: 0 2px;
}

.kb-filter {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: 6px;
  background: var(--g);
  color: #fff;
  cursor: pointer;
}

.kb-filter:hover {
  background: var(--g-dark);
}

.kb-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin: 18px 0 18px;
}

.kb-tabs button {
  height: 32px;
  padding: 0 18px;
  border: 1px solid var(--line);
  border-radius: 16px;
  background: #fff;
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  transition: all .15s;
}

.kb-tabs button:hover {
  color: var(--g);
  border-color: var(--g);
}

.kb-tabs button.active {
  background: var(--g);
  border-color: var(--g);
  color: #fff;
}

.kb-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 18px;
}

.kb-card {
  background: #fff;
  border: 1px solid #e8ece9;
  border-radius: 8px;
  overflow: hidden;
  cursor: pointer;
  transition: border-color .15s, box-shadow .15s;
}

.kb-card:hover {
  border-color: #bcdcc9;
  box-shadow: 0 4px 14px rgba(34, 84, 58, .06);
}

.kb-cover {
  position: relative;
  height: 150px;
  overflow: hidden;
  background: #eef2ef;
}

.kb-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform .3s;
}

.kb-card:hover .kb-cover img {
  transform: scale(1.03);
}

.kb-cat {
  position: absolute;
  left: 10px;
  bottom: 10px;
  padding: 3px 9px;
  background: rgba(255, 255, 255, .96);
  border-radius: 3px;
  font-size: 11px;
  color: var(--g);
}

.kb-body {
  padding: 13px 14px 12px;
}

.kb-body h3 {
  font-size: 14.5px;
  font-weight: 600;
  line-height: 1.55;
  color: var(--text);
  height: 45px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.kb-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
  font-size: 11.5px;
  color: var(--text-3);
}

.kb-arrow {
  font-size: 14px;
  color: var(--text-2);
  line-height: 1;
}

.kb-card:hover .kb-arrow {
  color: var(--g);
}

.kb-empty {
  text-align: center;
  padding: 60px 0;
  color: var(--text-3);
  font-size: 13px;
}

@media (max-width: 900px) {
  .kb-head {
    flex-direction: column;
  }

  .kb-search {
    width: 100%;
  }

  .kb-tools {
    width: 100%;
  }

  .kb-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>