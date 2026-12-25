<template>
  <div class="admin-home">
    <div class="ws-page-head">
      <div>
        <div class="page-title">工作台</div>
        <p>系统管理与业务概况，当前 {{ stats.pendingAudits }} 项康复师注册申请待审核。</p>
      </div>
      <el-button type="primary" @click="$router.push({ path: '/admin/therapists', query: { status: 'pending' } })">前往审核</el-button>
    </div>

    <div class="stat-strip">
      <div class="stat-strip-item" v-for="s in statsList" :key="s.label">
        <strong>{{ s.value }}</strong><span>{{ s.label }}</span>
      </div>
    </div>

    <div class="ws-grid">
      <div class="page-card">
        <div class="card-title">待审核康复师注册</div>
        <el-table v-loading="loading" :data="audit" border stripe size="small" empty-text="暂无待审核注册申请">
          <el-table-column prop="name" label="姓名" width="100" />
          <el-table-column prop="username" label="登录账号" width="120" />
          <el-table-column prop="specialty" label="专业方向" width="150" />
          <el-table-column label="提交时间" width="160">
            <template #default="{ row }">{{ fmtDateTime(row.submitAt) }}</template>
          </el-table-column>
          <el-table-column label="操作">
            <template #default>
              <el-button type="primary" link size="small" @click="$router.push({ path: '/admin/therapists', query: { status: 'pending' } })">去审核</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="page-card">
        <div class="card-title">快捷入口</div>
        <div class="entry-grid">
          <button v-for="e in entries" :key="e.title" @click="$router.push(e.path)">{{ e.title }}</button>
        </div>
      </div>
    </div>

    <div class="page-card" style="margin-top:16px">
      <div class="card-title">系统概况</div>
      <el-descriptions :column="3" size="small" border>
        <el-descriptions-item label="后端技术">Spring Boot 3.2 + MySQL 8</el-descriptions-item>
        <el-descriptions-item label="前端技术">Vue 3 + Element Plus</el-descriptions-item>
        <el-descriptions-item label="AI 模块">后续阶段接入</el-descriptions-item>
        <el-descriptions-item label="数据表">21 张</el-descriptions-item>
        <el-descriptions-item label="角色">患者 / 康复师 / 管理员</el-descriptions-item>
        <el-descriptions-item label="数据模式">真实数据库</el-descriptions-item>
      </el-descriptions>
      <div class="demo-tip">管理员维护系统环境与账号、审核康复师注册、管理知识文档 / 字典 / 公告、查看业务统计与操作日志，不查看患者健康隐私与聊天正文。</div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getAdminHome } from '../../api/admin'
import { fmtDateTime } from '../../utils/format'

const loading = ref(true)
const stats = ref({ users: 0, patients: 0, therapists: 0, pendingAudits: 0, requests: 0, docs: 0 })
const audit = ref([])

const statsList = computed(() => [
  { label: '用户数', value: stats.value.users },
  { label: '患者', value: stats.value.patients },
  { label: '康复师', value: stats.value.therapists },
  { label: '求助申请', value: stats.value.requests },
  { label: '知识文档', value: stats.value.docs },
  { label: '待审核', value: stats.value.pendingAudits }
])
const entries = [
  { title: '用户管理', path: '/admin/users' },
  { title: '康复师管理', path: '/admin/therapists' },
  { title: '康复知识管理', path: '/admin/knowledge' },
  { title: '求助业务管理', path: '/admin/requests' },
  { title: '字典管理', path: '/admin/dicts' },
  { title: '公告管理', path: '/admin/notices' },
  { title: '操作日志', path: '/admin/logs' }
]

async function load() {
  loading.value = true
  try {
    const data = await getAdminHome()
    if (data?.stats) stats.value = { ...stats.value, ...data.stats }
    audit.value = data?.pendingAudits || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.ws-page-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.ws-page-head p { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.ws-page-head .page-title { margin-bottom: 0; }
.stat-strip { display: flex; background: #fff; border: 1px solid var(--line); margin-bottom: 16px; flex-wrap: wrap; }
.stat-strip-item { flex: 1; min-width: 110px; display: flex; flex-direction: column; align-items: center; padding: 16px 8px; border-right: 1px solid var(--line); }
.stat-strip-item:last-child { border-right: 0; }
.stat-strip-item strong { font-size: 25px; color: var(--b, #3b6fc4); line-height: 1.2; }
.stat-strip-item span { font-size: 12px; color: var(--text-2); margin-top: 5px; }
.ws-grid { display: grid; grid-template-columns: 1.6fr 1fr; gap: 16px; align-items: start; }
.card-title { font-size: 15px; font-weight: 600; margin-bottom: 14px; padding-left: 10px; border-left: 3px solid var(--b, #3b6fc4); }
.entry-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 1px; background: var(--line); border: 1px solid var(--line); }
.entry-grid button { height: 46px; background: #fff; border: 0; font-size: 13px; color: var(--text); cursor: pointer; }
.entry-grid button:hover { background: #eff4fe; color: var(--b, #3b6fc4); }
.entry-grid button:last-child:nth-child(odd) { grid-column: span 2; }
.demo-tip { margin-top: 12px; font-size: 12px; color: var(--text-3); line-height: 1.7; }
@media (max-width: 900px) { .ws-grid { grid-template-columns: 1fr; } }
</style>
