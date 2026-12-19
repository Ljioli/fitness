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
          <span class="line">{{ doc.bodyPart }}</span>
        </div>

        <h1>{{ doc.title }}</h1>

        <div class="kb-author">
          <div class="kb-author-main">
            <span class="kb-avatar">{{ doc.author.slice(0, 1) }}</span>
            <div class="kb-author-info">
              <strong>{{ doc.author }}</strong>
              <p class="kb-author-title">{{ doc.authorTitle }}</p>
              <p class="kb-pub">审核时间：{{ doc.reviewTime }} · 阅读时长 {{ doc.readTime }} · {{ formatCount(doc.readCount) }}
                阅读 · {{ doc.collectCount }} 收藏</p>
            </div>
          </div>
          <div class="kb-actions">
            <button title="点赞">
              <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8"
                stroke-linecap="round" stroke-linejoin="round">
                <path d="M7 10v10H4a1 1 0 0 1-1-1V11a1 1 0 0 1 1-1h3z" />
                <path d="M7 10l4-7c1.4 0 2 1.1 2 2.2V9h5.2a2 2 0 0 1 2 2.4l-1.4 6.8a2 2 0 0 1-2 1.8H7" />
              </svg>
            </button>
            <button title="收藏">
              <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8"
                stroke-linecap="round" stroke-linejoin="round">
                <path d="M6 3h12v18l-6-4.2L6 21V3z" />
              </svg>
            </button>
            <button title="分享">
              <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8"
                stroke-linecap="round" stroke-linejoin="round">
                <circle cx="18" cy="5" r="2.6" />
                <circle cx="6" cy="12" r="2.6" />
                <circle cx="18" cy="19" r="2.6" />
                <path d="M8.3 10.7l7.4-4.3M8.3 13.3l7.4 4.3" />
              </svg>
            </button>
            <button class="kb-font" :class="{ on: large }" title="调整字号" @click="large = !large">AA</button>
          </div>
        </div>

        <p class="kb-intro" id="sec-0">{{ doc.summary }}</p>

        <template v-for="(s, si) in doc.stages" :key="si">
          <h2 :id="'sec-' + (si + 1)" class="kb-stage-title">{{ s.title }}</h2>

          <div v-if="s.items" class="kb-stage-one">
            <div class="kb-stage-img">
              <img :src="s.image" :alt="s.title" loading="lazy" />
            </div>
            <ul class="kb-check-list">
              <li v-for="(it, i) in s.items" :key="i">
                <span class="kb-check">
                  <svg viewBox="0 0 24 24" width="11" height="11" fill="none" stroke="currentColor" stroke-width="3.4"
                    stroke-linecap="round" stroke-linejoin="round">
                    <path d="M4 12.5l5 5L20 6.5" />
                  </svg>
                </span>
                <div class="kb-check-text">
                  <strong>{{ i + 1 }}. {{ it.name }}<em>({{ it.en }})</em></strong>
                  <p>{{ it.desc }}</p>
                </div>
              </li>
            </ul>
          </div>

          <div v-else-if="s.cards" class="kb-stage-two">
            <div class="kb-mini" v-for="(c, i) in s.cards" :key="i">
              <img :src="c.image" :alt="c.name" loading="lazy" />
              <div class="kb-mini-text">
                <strong>{{ c.name }}<em>({{ c.en }})</em></strong>
                <p>{{ c.desc }}</p>
              </div>
            </div>
          </div>

          <p v-else class="kb-stage-text">{{ s.body }}</p>
        </template>

        <div class="kb-warning" :id="'sec-' + (doc.stages.length + 1)">
          <div class="kb-warning-title">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2"
              stroke-linecap="round" stroke-linejoin="round">
              <path d="M12 3.5L21.5 20H2.5L12 3.5z" />
              <path d="M12 10v4.2M12 17.4v.2" />
            </svg>
            训练注意事项与高风险提示
          </div>
          <ul>
            <li v-for="(w, i) in doc.warnings" :key="i">{{ w }}</li>
          </ul>
        </div>

        <div class="kb-followup" :id="'sec-' + (doc.stages.length + 2)">
          <h2 class="kb-stage-title">复诊评估与进阶指标</h2>
          <p>建议每 2-4 周进行一次复诊评估，由康复师结合关节活动度、肌力、肿胀程度与步态表现调整训练方案。出现疼痛加重、关节不稳或活动度停滞时，应提前复诊，不要自行加大训练负荷。</p>
        </div>
      </article>

      <!-- 右侧栏 -->
      <aside class="kb-side">
        <div class="kb-side-card">
          <div class="kb-side-title">目录导航</div>
          <ul class="kb-catalog">
            <li v-for="(c, i) in catalog" :key="i" :class="{ active: active === i }" @click="goSection(i)">
              <i></i>{{ c }}
            </li>
          </ul>
        </div>

        <div class="kb-ai-card">
          <svg class="kb-spark" viewBox="0 0 24 24" width="26" height="26" fill="currentColor">
            <path d="M12 2l1.7 5.6L19.5 9l-5.8 1.4L12 16l-1.7-5.6L4.5 9l5.8-1.4L12 2z" />
            <path d="M19 15l.9 2.6 2.6.9-2.6.9L19 22l-.9-2.6-2.6-.9 2.6-.9L19 15z" opacity=".75" />
          </svg>
          <h3>仍有疑问？一键带入本文向 AI 康复助手提问</h3>
          <p>智能分析本文训练要点，解答您的个性化康复疑惑</p>
          <el-button type="primary" class="kb-ai-btn" @click="askAI">向 AI 康复助手提问</el-button>
          <span class="kb-ai-tip">带入本文向 AI 提问</span>
        </div>

        <div class="kb-side-card">
          <div class="kb-side-title">相关康复师推荐</div>
          <div class="kb-doctor" v-for="t in recommend" :key="t.id">
            <span class="kb-doctor-avatar">{{ t.avatarText }}</span>
            <div class="kb-doctor-info">
              <strong>{{ t.name }}<em>{{ t.title }}</em></strong>
              <p>华西运动医学中心 · {{ t.specialty }}</p>
              <p>评分 {{ t.rating }} · {{ t.years }}</p>
            </div>
            <el-button type="primary" size="small" @click="$router.push('/patient/therapists')">预约咨询</el-button>
          </div>
        </div>
      </aside>
    </div>
  </div>

  <div v-else class="kb-empty">知识文档不存在或已下架</div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { knowledgeDocs, therapists } from '../../api/mockData'

const route = useRoute()
const router = useRouter()
const doc = computed(() => knowledgeDocs.find(d => String(d.id) === route.params.id && d.enabled))
const recommend = therapists.slice(0, 2)
const active = ref(0)
const large = ref(false)

const catalog = computed(() => {
  if (!doc.value) return []
  return [
    '前言 · 康复原则',
    ...doc.value.stages.map(s => s.nav),
    '注意事项与风险提示',
    '复诊评估与进阶指标'
  ]
})

function formatCount(n) {
  return n >= 1000 ? (n / 1000).toFixed(1).replace(/\.0$/, '') + 'k' : String(n)
}
function goSection(i) {
  active.value = i
  const el = document.getElementById('sec-' + i)
  if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' })
}
function askAI() {
  router.push({ path: '/patient/ai', query: { q: '请介绍《' + doc.value.title + '》的关键要点' } })
}
</script>

<style scoped>
.kb-crumb {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: var(--text-3);
  margin-bottom: 14px;
}

.kb-crumb span {
  cursor: pointer;
}

.kb-crumb span:first-child {
  color: var(--g);
}

.kb-crumb span:hover {
  color: var(--g);
}

.kb-crumb em {
  font-style: normal;
  color: #c3cec8;
}

.kb-crumb .cur {
  color: var(--text-2);
  cursor: default;
}

.kb-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  gap: 16px;
  align-items: start;
}

/* ---------- 正文卡片 ---------- */
.kb-article {
  background: #fff;
  border: 1px solid #e8ece9;
  border-radius: 8px;
  padding: 24px 30px 30px;
}

.kb-tags {
  display: flex;
  gap: 8px;
}

.kb-tags .solid {
  padding: 4px 10px;
  background: var(--g-light);
  color: var(--g);
  font-size: 11.5px;
  border-radius: 3px;
}

.kb-tags .line {
  padding: 4px 10px;
  border: 1px solid #bcdcc9;
  color: var(--g);
  font-size: 11.5px;
  border-radius: 3px;
}

.kb-article h1 {
  font-size: 25px;
  line-height: 1.5;
  font-weight: 600;
  color: var(--text);
  margin: 14px 0 16px;
}

.kb-author {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--line);
}

.kb-author-main {
  display: flex;
  gap: 12px;
  min-width: 0;
}

.kb-avatar {
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--g-light);
  color: var(--g-dark);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  font-weight: 600;
}

.kb-author-info strong {
  font-size: 13.5px;
  color: var(--text);
}

.kb-author-title {
  font-size: 11.5px;
  color: var(--text-2);
  margin-top: 3px;
}

.kb-pub {
  font-size: 11.5px;
  color: var(--text-3);
  margin-top: 5px;
}

.kb-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  padding-top: 4px;
}

.kb-actions button {
  width: 30px;
  height: 30px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 0;
  background: transparent;
  border-radius: 4px;
  color: var(--text-2);
  cursor: pointer;
}

.kb-actions button:hover {
  background: var(--g-light);
  color: var(--g);
}

.kb-actions .kb-font {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: -.5px;
}

.kb-actions .kb-font.on {
  background: var(--g-light);
  color: var(--g);
}

.kb-intro {
  font-size: 13px;
  line-height: 2;
  color: var(--text-2);
  padding: 16px 0 0;
}

.kb-stage-title {
  font-size: 17px;
  font-weight: 600;
  color: var(--text);
  margin: 24px 0 14px;
  scroll-margin-top: 18px;
}

.kb-stage-one {
  display: grid;
  grid-template-columns: 210px minmax(0, 1fr);
  gap: 24px;
  align-items: start;
}

.kb-stage-img {
  border: 1px solid var(--line);
  border-radius: 4px;
  overflow: hidden;
  background: #f2f5f3;
}

.kb-stage-img img {
  width: 100%;
  height: 132px;
  object-fit: cover;
  display: block;
}

.kb-check-list li {
  display: flex;
  gap: 10px;
  margin-bottom: 15px;
}

.kb-check-list li:last-child {
  margin-bottom: 0;
}

.kb-check {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  margin-top: 2px;
  border-radius: 50%;
  background: var(--g);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
}

.kb-check-text strong {
  font-size: 13.5px;
  color: var(--text);
}

.kb-check-text em,
.kb-mini-text em {
  font-style: normal;
  font-size: 11.5px;
  color: var(--text-3);
  margin-left: 4px;
}

.kb-check-text p {
  font-size: 12px;
  color: var(--text-2);
  margin-top: 4px;
}

.kb-stage-two {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.kb-mini {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border: 1px solid var(--line);
  border-radius: 4px;
}

.kb-mini img {
  width: 92px;
  height: 64px;
  flex-shrink: 0;
  object-fit: cover;
  border-radius: 3px;
  display: block;
  background: #f2f5f3;
}

.kb-mini-text strong {
  font-size: 13px;
  color: var(--text);
  line-height: 1.5;
}

.kb-mini-text p {
  font-size: 11.5px;
  color: var(--text-2);
  margin-top: 4px;
}

.kb-stage-text {
  font-size: 13px;
  line-height: 2;
  color: var(--text-2);
}

.is-large .kb-intro,
.is-large .kb-stage-text,
.is-large .kb-check-text p,
.is-large .kb-mini-text p {
  font-size: 14px;
}

.kb-warning {
  margin-top: 24px;
  padding: 14px 18px;
  background: #eef7f2;
  border: 1px solid #dcefe3;
  border-radius: 6px;
  scroll-margin-top: 18px;
}

.kb-warning-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13.5px;
  font-weight: 600;
  color: #2f7d57;
}

.kb-warning ul {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px 24px;
  margin-top: 10px;
}

.kb-warning li {
  position: relative;
  padding-left: 12px;
  font-size: 12.5px;
  line-height: 1.9;
  color: var(--text-2);
}

.kb-warning li::before {
  content: '';
  position: absolute;
  left: 2px;
  top: 10px;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: #6fb693;
}

.kb-followup {
  scroll-margin-top: 18px;
}

.kb-followup p {
  font-size: 13px;
  line-height: 2;
  color: var(--text-2);
}

/* ---------- 右侧栏 ---------- */
.kb-side-card {
  background: #fff;
  border: 1px solid #e8ece9;
  border-radius: 8px;
  padding: 18px 20px;
  margin-bottom: 16px;
}

.kb-side-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--text);
  margin-bottom: 10px;
}

.kb-catalog li {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 0;
  font-size: 12.5px;
  color: var(--text-2);
  cursor: pointer;
  line-height: 1.5;
}

.kb-catalog li i {
  width: 6px;
  height: 6px;
  flex-shrink: 0;
  border-radius: 50%;
  background: #d3ded7;
}

.kb-catalog li:hover {
  color: var(--g);
}

.kb-catalog li.active {
  color: var(--g-dark);
  font-weight: 600;
}

.kb-catalog li.active i {
  background: var(--g);
}

.kb-ai-card {
  background: #eef8f2;
  border: 1px solid #d9eee2;
  border-radius: 8px;
  padding: 20px 18px;
  text-align: center;
  margin-bottom: 16px;
}

.kb-spark {
  color: var(--g);
}

.kb-ai-card h3 {
  font-size: 13px;
  font-weight: 600;
  line-height: 1.7;
  color: var(--text);
  margin: 8px 0 6px;
}

.kb-ai-card p {
  font-size: 11.5px;
  color: var(--text-2);
  line-height: 1.7;
  margin-bottom: 14px;
}

.kb-ai-btn {
  width: 100%;
  height: 36px;
  font-size: 13px;
}

.kb-ai-tip {
  display: block;
  margin-top: 8px;
  font-size: 11px;
  color: var(--text-3);
}

.kb-doctor {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
}

.kb-doctor:last-child {
  border-bottom: 0;
  padding-bottom: 0;
}

.kb-doctor-avatar {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--g-light);
  color: var(--g-dark);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  font-weight: 600;
}

.kb-doctor-info {
  flex: 1;
  min-width: 0;
}

.kb-doctor-info strong {
  display: block;
  font-size: 12.5px;
  color: var(--text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.kb-doctor-info em {
  font-style: normal;
  font-size: 11px;
  color: var(--text-3);
  margin-left: 5px;
  font-weight: 400;
}

.kb-doctor-info p {
  font-size: 11px;
  color: var(--text-3);
  margin-top: 3px;
  line-height: 1.5;
}

.kb-empty {
  text-align: center;
  padding: 60px 0;
  color: var(--text-3);
  font-size: 13px;
}

@media (max-width: 900px) {
  .kb-layout {
    grid-template-columns: 1fr;
  }

  .kb-stage-one {
    grid-template-columns: 1fr;
  }

  .kb-stage-two {
    grid-template-columns: 1fr;
  }

  .kb-warning ul {
    grid-template-columns: 1fr;
  }
}
</style>