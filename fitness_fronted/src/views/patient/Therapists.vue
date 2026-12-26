<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">康复师信息</div>
        <p class="page-sub">浏览康复师资料，选择合适的康复师发起求助申请</p>
      </div>
      <span class="count-badge">{{ therapists.length }} 名可预约康复师</span>
    </div>

    <!-- 筛选栏 -->
    <div class="filter-bar">
      <el-input v-model="keyword" placeholder="搜索康复师姓名或擅长方向" clearable style="width:260px" />
      <el-select v-model="specialty" placeholder="专业方向" clearable style="width:190px">
        <el-option v-for="s in specialties" :key="s" :label="s" :value="s" />
      </el-select>
      <el-button @click="resetFilter">重置</el-button>
    </div>

    <!-- 康复师卡片列表 -->
    <div v-loading="loading" class="therapist-grid">
      <div class="therapist-card" v-for="t in therapists" :key="t.id" @click="openDetail(t)">
        <div class="card-top">
          <img v-if="t.avatarUrl" :src="t.avatarUrl" class="avatar avatar-img" alt="康复师照片" />
          <div v-else class="avatar">{{ (t.name || '康').slice(0, 1) }}</div>
          <div class="card-identity">
            <div class="name-row">
              <strong>{{ t.name }}</strong>
              <span class="verified">审核通过</span>
            </div>
            <div class="title-row">{{ t.title || '康复师' }} · {{ t.specialty }}</div>
            <div class="source-row">{{ t.source === 'admin_created' ? '平台认证康复师' : '自主入驻康复师' }}</div>
          </div>
        </div>
        <p class="intro">{{ t.introduction || '该康复师暂未填写个人简介。' }}</p>
        <div class="tags">
          <span class="tag">{{ t.specialty }}</span>
          <span class="tag" v-if="t.title">{{ t.title }}</span>
        </div>
        <div class="card-bottom">
          <span class="consult">已完成服务 {{ t.completedCount || 0 }} 次</span>
          <el-button type="primary" size="small" @click.stop="openDetail(t)">提交求助申请</el-button>
        </div>
      </div>
    </div>

    <div v-if="!loading && therapists.length === 0" class="empty">没有匹配的康复师，请调整筛选条件</div>
  </div>
</template>

<script setup>
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getTherapists, getTherapistSpecialties } from '../../api/patient'

const router = useRouter()
const loading = ref(false)
const keyword = ref('')
const specialty = ref('')
const specialties = ref([])
const therapists = ref([])
let timer = null

async function load() {
  loading.value = true
  try {
    const params = {}
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (specialty.value) params.specialty = specialty.value
    const data = await getTherapists(params)
    therapists.value = data || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function resetFilter() {
  keyword.value = ''
  specialty.value = ''
}

function openDetail(t) {
  router.push('/patient/therapists/' + t.id)
}

watch(keyword, () => {
  clearTimeout(timer)
  timer = setTimeout(load, 300)
})
watch(specialty, load)

onMounted(async () => {
  load()
  try {
    specialties.value = (await getTherapistSpecialties()) || []
  } catch (e) { /* 忽略 */ }
})
onUnmounted(() => clearTimeout(timer))
</script>

<style scoped>
.page-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; }
.page-sub { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.count-badge { display: inline-block; padding: 5px 12px; background: var(--g-light); color: var(--g-dark); font-size: 12px; }
.filter-bar { display: flex; align-items: center; gap: 10px; padding: 14px 0 18px; border-bottom: 1px solid var(--line); margin-bottom: 18px; }
.therapist-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; min-height: 120px; }
.therapist-card { border: 1px solid var(--line); background: #fff; padding: 18px; display: flex; flex-direction: column; cursor: pointer; transition: border-color .15s, box-shadow .15s; }
.therapist-card:hover { border-color: var(--g); box-shadow: 0 4px 14px rgba(34, 84, 58, .06); }
.card-top { display: flex; gap: 12px; }
.avatar { width: 56px; height: 56px; flex-shrink: 0; background: var(--g-light); color: var(--g-dark); display: flex; align-items: center; justify-content: center; font-size: 22px; font-weight: 600; }
.avatar-img { object-fit: cover; border-radius: 6px; border: 1px solid var(--line); }
.card-identity { min-width: 0; }
.name-row { display: flex; align-items: center; gap: 8px; }
.name-row strong { font-size: 17px; }
.verified { font-size: 11px; color: var(--g); border: 1px solid var(--g); padding: 1px 6px; }
.title-row { font-size: 12px; color: var(--text-2); margin-top: 4px; }
.source-row { font-size: 11px; color: var(--text-3); margin-top: 5px; }
.intro { font-size: 13px; color: var(--text-2); line-height: 1.7; margin: 14px 0; min-height: 44px; flex: 1; }
.tags { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 14px; }
.tag { font-size: 11px; color: var(--text-2); background: #f5f7f6; border: 1px solid var(--line); padding: 3px 8px; }
.card-bottom { margin-top: auto; border-top: 1px solid var(--line); padding-top: 14px; display: flex; align-items: center; justify-content: space-between; }
.consult { font-size: 12px; color: var(--text-2); }
.empty { text-align: center; padding: 50px; color: var(--text-3); }
@media (max-width: 1000px) { .therapist-grid { grid-template-columns: repeat(2, 1fr); } }
</style>
