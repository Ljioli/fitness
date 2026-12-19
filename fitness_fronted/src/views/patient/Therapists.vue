<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">康复师信息</div>
        <p class="page-sub">浏览康复师资料，选择合适的康复师发起求助申请</p>
      </div>
      <span class="count-badge">{{ therapists.length }} 名在线康复师</span>
    </div>

    <!-- 筛选栏 -->
    <div class="filter-bar">
      <el-input v-model="keyword" placeholder="搜索康复师姓名或擅长方向" clearable style="width:260px" />
      <el-select v-model="specialty" placeholder="专业方向" clearable style="width:180px">
        <el-option v-for="s in specialties" :key="s" :label="s" :value="s" />
      </el-select>
      <el-button @click="keyword = ''; specialty = ''">重置</el-button>
    </div>

    <!-- 康复师卡片列表 -->
    <div class="therapist-grid">
      <div class="therapist-card" v-for="t in filtered" :key="t.id" @click="openDetail(t)">
        <div class="card-top">
          <div class="avatar">{{ t.avatarText }}</div>
          <div class="card-identity">
            <div class="name-row">
              <strong>{{ t.name }}</strong>
              <span class="verified">审核通过</span>
            </div>
            <div class="title-row">{{ t.title }} · {{ t.years }}</div>
            <div class="rating-row">
              <span class="stars">★★★★★</span>
              <strong>{{ t.rating }}</strong>
              <span class="rating-count">({{ t.ratingCount }} 人评价)</span>
            </div>
          </div>
        </div>
        <p class="intro">{{ t.intro }}</p>
        <div class="tags">
          <span class="tag" v-for="tag in t.tags" :key="tag">{{ tag }}</span>
        </div>
        <div class="card-bottom">
          <span class="consult">咨询量 {{ t.consultCount }}</span>
          <el-button type="primary" size="small" @click.stop="openDetail(t)">提交求助申请</el-button>
        </div>
      </div>
    </div>

    <div v-if="filtered.length === 0" class="empty">没有匹配的康复师，请调整筛选条件</div>
    <div class="demo-tip">以上为演示数据。康复师均需通过管理员审核后才能提供服务。</div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { therapists } from '../../api/mockData'

const router = useRouter()
const keyword = ref('')
const specialty = ref('')
const specialties = ['运动损伤康复', '脊柱与体态康复', '术后康复']
const filtered = computed(() => therapists.filter(t => {
  const kw = keyword.value.trim().toLowerCase()
  const matchKw = !kw || t.name.toLowerCase().includes(kw) || t.tags.some(tag => tag.toLowerCase().includes(kw))
  const matchSp = !specialty.value || t.specialty === specialty.value
  return matchKw && matchSp
}))

function openDetail(t) {
  router.push('/patient/therapists/' + t.id)
}
</script>

<style>
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 16px;
}

.page-sub {
  font-size: 13px;
  color: var(--text-2);
  margin-top: 4px;
}

.count-badge {
  display: inline-block;
  padding: 5px 12px;
  background: var(--g-light);
  color: var(--g-dark);
  font-size: 12px;
}

.filter-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 0 18px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 18px;
}

.therapist-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}

.therapist-card {
  border: 1px solid var(--line);
  background: #fff;
  padding: 18px;
  display: flex;
  flex-direction: column;
  cursor: pointer;
  transition: border-color .15s, box-shadow .15s;
}

.therapist-card:hover {
  border-color: var(--g);
  box-shadow: 0 4px 14px rgba(34, 84, 58, .06);
}

.card-top {
  display: flex;
  gap: 12px;
}

.avatar {
  width: 56px;
  height: 56px;
  flex-shrink: 0;
  background: var(--g-light);
  color: var(--g-dark);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  font-weight: 600;
}

.card-identity {
  min-width: 0;
}

.name-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.name-row strong {
  font-size: 17px;
}

.verified {
  font-size: 11px;
  color: var(--g);
  border: 1px solid var(--g);
  padding: 1px 6px;
}

.title-row {
  font-size: 12px;
  color: var(--text-2);
  margin-top: 4px;
}

.rating-row {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 5px;
  font-size: 12px;
}

.stars {
  color: #e0a52a;
  letter-spacing: 1px;
}

.rating-row strong {
  color: var(--text);
}

.rating-count {
  color: var(--text-3);
}

.intro {
  font-size: 13px;
  color: var(--text-2);
  line-height: 1.7;
  margin: 14px 0;
  min-height: 44px;
}

.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 14px;
}

.tag {
  font-size: 11px;
  color: var(--text-2);
  background: #f5f7f6;
  border: 1px solid var(--line);
  padding: 3px 8px;
}

.card-bottom {
  margin-top: auto;
  border-top: 1px solid var(--line);
  padding-top: 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.consult {
  font-size: 12px;
  color: var(--text-2);
}

.empty {
  text-align: center;
  padding: 50px;
  color: var(--text-3);
}

@media (max-width: 1000px) {
  .therapist-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
