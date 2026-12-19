<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">我的求助申请</div>
        <p class="page-sub">查看申请进度与服务状态，受理后即可与康复师在线沟通</p>
      </div>
      <el-button type="primary" @click="$router.push('/patient/therapists')">发起新申请</el-button>
    </div>

    <!-- 状态筛选 -->
    <div class="status-tabs">
      <button v-for="tab in tabs" :key="tab.value" :class="{active: active===tab.value}" @click="active=tab.value">
        {{ tab.label }}<span class="tab-count">{{ countOf(tab.value) }}</span>
      </button>
    </div>

    <!-- 申请卡片 -->
    <div class="request-list">
      <div class="request-card" v-for="r in filtered" :key="r.id">
        <div class="req-top">
          <div class="req-doctor">
            <span class="avatar">{{ r.therapistName.slice(0,1) }}</span>
            <div>
              <strong>{{ r.therapistName }}</strong>
              <span class="req-id">申请编号 #{{ String(r.id).padStart(4,'0') }}</span>
            </div>
          </div>
          <span class="status" :class="r.status">{{ r.statusText }}</span>
        </div>
        <div class="req-body">
          <div class="req-desc">{{ r.description }}</div>
          <div class="req-meta">
            <span>授权范围：{{ r.authScope }}</span>
            <span>提交时间：{{ r.createdAt }}</span>
          </div>
        </div>
        <div class="req-bottom">
          <span class="req-hint">{{ hintOf(r.status) }}</span>
          <el-button v-if="r.status==='serving'" type="primary" size="small" @click="$router.push('/patient/chat')">进入沟通</el-button>
          <el-button v-else-if="r.status==='pending'" size="small" @click="$message.info('申请已提交，请等待康复师受理（演示）')">撤回申请</el-button>
          <el-button v-else size="small" @click="$router.push('/patient/therapists')">再次申请</el-button>
        </div>
      </div>
    </div>
    <div v-if="filtered.length===0" class="empty">该状态下暂无申请</div>
    <div class="demo-tip">提交后不可补充或撤销授权；被拒后可重新选择其他康复师。当前为演示数据。</div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { helpRequests } from '../../api/mockData'

const active = ref('all')
const tabs = [
  { label: '全部申请', value: 'all' },
  { label: '待处理', value: 'pending' },
  { label: '服务中', value: 'serving' },
  { label: '已完成', value: 'completed' }
]
const filtered = computed(() => active.value==='all' ? helpRequests : helpRequests.filter(r => r.status===active.value))
function countOf(v) { return v==='all' ? helpRequests.length : helpRequests.filter(r => r.status===v).length }
function hintOf(s) {
  return ({ pending: '申请已提交，等待康复师受理', serving: '康复师已受理，可在线沟通', completed: '服务已结束，聊天记录仅可查看' })[s] || ''
}
</script>

<style>
.page-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; }
.page-sub { font-size: 13px; color: var(--text-2); margin-top: 4px; }
.status-tabs { display: flex; gap: 0; border-bottom: 1px solid var(--line); margin-bottom: 18px; }
.status-tabs button { border: 0; background: none; padding: 12px 20px; font-size: 14px; color: var(--text-2); cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; }
.status-tabs button.active { color: var(--g); font-weight: 600; border-bottom-color: var(--g); }
.tab-count { font-size: 11px; color: var(--text-3); margin-left: 6px; background: #f5f7f6; padding: 1px 6px; }
.request-list { display: flex; flex-direction: column; gap: 12px; }
.request-card { border: 1px solid var(--line); background: #fff; padding: 16px 18px; }
.req-top { display: flex; align-items: center; justify-content: space-between; }
.req-doctor { display: flex; align-items: center; gap: 10px; }
.avatar { width: 40px; height: 40px; background: var(--g-light); color: var(--g-dark); display: flex; align-items: center; justify-content: center; font-size: 17px; font-weight: 600; }
.req-doctor strong { font-size: 15px; }
.req-id { display: block; font-size: 11px; color: var(--text-3); margin-top: 3px; }
.status { font-size: 12px; padding: 3px 10px; border: 1px solid; }
.status.pending { color: #b8860b; border-color: #e5c76b; background: #fdf9ec; }
.status.serving { color: var(--g); border-color: var(--g); background: var(--g-light); }
.status.completed { color: var(--text-2); border-color: var(--line); background: #f5f7f6; }
.req-body { margin: 14px 0; }
.req-desc { font-size: 14px; line-height: 1.7; }
.req-meta { display: flex; gap: 24px; flex-wrap: wrap; margin-top: 10px; font-size: 12px; color: var(--text-2); }
.req-bottom { display: flex; align-items: center; justify-content: space-between; border-top: 1px solid var(--line); padding-top: 12px; }
.req-hint { font-size: 12px; color: var(--text-3); }
.empty { text-align: center; padding: 50px; color: var(--text-3); }
</style>
