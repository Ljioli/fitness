<template>
  <div class="admin-home">
    <div class="ws-page-head">
      <div>
        <div class="page-title">工作台</div>
        <p>系统管理与业务概况，当前 {{ stats.admin.audits }} 项康复师注册申请待审核。</p>
      </div>
      <el-button type="primary" @click="$router.push('/admin/audit')">前往审核</el-button>
    </div>

    <div class="stat-strip">
      <div class="stat-strip-item" v-for="s in statsList" :key="s.label">
        <strong>{{ s.value }}</strong><span>{{ s.label }}</span>
      </div>
    </div>

    <div class="ws-grid">
      <div class="page-card">
        <div class="card-title">待审核康复师注册</div>
        <el-table :data="audit" border stripe size="small">
          <el-table-column prop="name" label="姓名" width="100" />
          <el-table-column prop="specialty" label="专业方向" width="150" />
          <el-table-column prop="submitAt" label="提交时间" width="170" />
          <el-table-column label="操作">
            <template #default>
              <el-button type="primary" link size="small" @click="$router.push('/admin/audit')">去审核</el-button>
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
        <el-descriptions-item label="数据表">20 张</el-descriptions-item>
        <el-descriptions-item label="角色">患者 / 康复师 / 管理员</el-descriptions-item>
        <el-descriptions-item label="数据模式">演示数据</el-descriptions-item>
      </el-descriptions>
      <div class="demo-tip">管理员仅维护系统环境与账号，不查看患者健康隐私与聊天正文。</div>
    </div>
  </div>
</template>

<script setup>
import { stats, auditApplications } from '../../api/mockData'

const statsList = [
  { label: '用户数', value: stats.admin.users },
  { label: '康复师', value: stats.admin.therapists },
  { label: '求助申请', value: stats.admin.requests },
  { label: '知识文档', value: stats.admin.docs },
  { label: '待审核', value: stats.admin.audits }
]
const audit = auditApplications
const entries = [
  { title: '用户管理', path: '/admin/users' },
  { title: '康复师账号', path: '/admin/therapists' },
  { title: '康复知识管理', path: '/admin/knowledge' },
  { title: '求助业务管理', path: '/admin/requests' },
  { title: 'AI 服务管理', path: '/admin/aiops' }
]
</script>

<style>
.ws-page-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.ws-page-head p { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.ws-page-head .page-title { margin-bottom: 0; }
.stat-strip { display: flex; background: #fff; border: 1px solid var(--line); margin-bottom: 16px; }
.stat-strip-item { flex: 1; display: flex; flex-direction: column; align-items: center; padding: 16px 8px; border-right: 1px solid var(--line); }
.stat-strip-item:last-child { border-right: 0; }
.admin-home .stat-strip-item strong { font-size: 25px; color: var(--b); line-height: 1.2; }
.stat-strip-item span { font-size: 12px; color: var(--text-2); margin-top: 5px; }
.ws-grid { display: grid; grid-template-columns: 1.6fr 1fr; gap: 16px; }
.admin-home .card-title { font-size: 15px; font-weight: 600; margin-bottom: 14px; padding-left: 10px; border-left: 3px solid var(--b); }
.entry-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 1px; background: var(--line); border: 1px solid var(--line); }
.entry-grid button { height: 46px; background: #fff; border: 0; font-size: 13px; color: var(--text); cursor: pointer; }
.entry-grid button:hover { background: #eff4fe; color: var(--b); }
.entry-grid button:last-child:nth-child(odd) { grid-column: span 2; }
@media (max-width: 900px) { .ws-grid { grid-template-columns: 1fr; } }
</style>
