<template>
  <div class="therapist-home">
    <div class="ws-page-head">
      <div>
        <div class="page-title">工作台</div>
        <p>您好，{{ store.realName }}。今天有 {{ stats.therapist.pending }} 项求助申请待处理。</p>
      </div>
      <el-button type="primary" @click="$router.push('/therapist/requests')">处理待办申请</el-button>
    </div>

    <div class="stat-strip">
      <div class="stat-strip-item" v-for="s in statsList" :key="s.label">
        <strong>{{ s.value }}</strong><span>{{ s.label }}</span>
      </div>
    </div>

    <div class="ws-grid">
      <div class="page-card">
        <div class="card-title">待处理申请</div>
        <el-table :data="pending" border stripe size="small">
          <el-table-column prop="name" label="患者" width="110" />
          <el-table-column prop="desc" label="求助描述" />
          <el-table-column prop="time" label="提交时间" width="160" />
          <el-table-column label="操作" width="110">
            <template #default>
              <el-button type="primary" link size="small" @click="$router.push('/therapist/requests')">处理</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="page-card">
        <div class="card-title">快捷入口</div>
        <div class="entry-list">
          <button v-for="e in entries" :key="e.title" @click="$router.push(e.path)">
            <span>{{ e.title }}</span><i>→</i>
          </button>
        </div>
        <div class="demo-tip">康复师只能查看本次申请授权范围内的患者资料。</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { useUserStore } from '../../store/user'
import { stats } from '../../api/mockData'

const store = useUserStore()
const statsList = [
  { label: '待处理申请', value: stats.therapist.pending },
  { label: '服务中', value: stats.therapist.serving },
  { label: '已完成服务', value: stats.therapist.completed },
  { label: '授权患者', value: stats.therapist.patients }
]
const pending = [
  { name: '张小明', desc: '右膝跑步后不适，希望指导康复训练', time: '2027-06-03 09:20' },
  { name: '陈静', desc: '腰部体态评估与训练建议', time: '2027-06-05 11:40' }
]
const entries = [
  { title: '查看服务中患者', path: '/therapist/patients' },
  { title: '进入在线沟通', path: '/therapist/chat' },
  { title: '查看历史服务记录', path: '/therapist/history' }
]
</script>

<style>
.ws-page-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.ws-page-head p { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.ws-page-head .page-title { margin-bottom: 0; }
.stat-strip { display: flex; background: #fff; border: 1px solid var(--line); margin-bottom: 16px; }
.stat-strip-item { flex: 1; display: flex; flex-direction: column; align-items: center; padding: 16px 8px; border-right: 1px solid var(--line); }
.stat-strip-item:last-child { border-right: 0; }
.therapist-home .stat-strip-item strong { font-size: 25px; color: var(--g); line-height: 1.2; }
.stat-strip-item span { font-size: 12px; color: var(--text-2); margin-top: 5px; }
.ws-grid { display: grid; grid-template-columns: 1.7fr 1fr; gap: 16px; }
.therapist-home .card-title { font-size: 15px; font-weight: 600; margin-bottom: 14px; padding-left: 10px; border-left: 3px solid var(--g); }
.entry-list { border: 1px solid var(--line); }
.entry-list button { width: 100%; display: flex; align-items: center; justify-content: space-between; height: 42px; padding: 0 14px; background: #fff; border: 0; border-bottom: 1px solid var(--line); font-size: 13px; color: var(--text); cursor: pointer; }
.entry-list button:last-child { border-bottom: 0; }
.entry-list button:hover { background: var(--g-light); color: var(--g-dark); }
.entry-list i { font-style: normal; color: var(--g); }
@media (max-width: 900px) { .ws-grid { grid-template-columns: 1fr; } }
</style>
