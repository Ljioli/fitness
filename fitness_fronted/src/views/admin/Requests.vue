<template>
  <div>
    <div class="page-title">求助业务管理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-select v-model="status" placeholder="全部状态" clearable style="width:150px" @change="load">
          <el-option label="待处理" value="pending" />
          <el-option label="服务中" value="serving" />
          <el-option label="已完成" value="completed" />
          <el-option label="已拒绝" value="rejected" />
          <el-option label="已撤回" value="withdrawn" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <span class="toolbar-tip">共 {{ list.length }} 条求助申请</span>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="暂无求助申请">
        <el-table-column prop="id" label="申请ID" width="76" />
        <el-table-column prop="patientName" label="患者" width="96" />
        <el-table-column prop="therapistName" label="康复师" width="96" />
        <el-table-column label="类型 / 紧急程度" width="128">
          <template #default="{ row }">
            <div>{{ row.requestTypeText || '其他' }}</div>
            <span class="urgency-tag" :class="row.urgency">{{ row.urgencyText || '普通' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="求助描述" min-width="200" show-overflow-tooltip />
        <el-table-column prop="authScope" label="授权范围" width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="86">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="受理时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.acceptedAt) || '—' }}</template>
        </el-table-column>
        <el-table-column label="完成时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.completedAt) || '—' }}</template>
        </el-table-column>
        <el-table-column label="撤回时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.withdrawnAt) || '—' }}</template>
        </el-table-column>
        <el-table-column prop="rejectReason" label="拒绝原因" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.rejectReason || '—' }}</template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">本页展示求助业务元数据，用于服务流程监管与异常排查，不包含患者健康隐私、聊天正文与授权数据明细。</div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getAdminRequests } from '../../api/admin'
import { fmtDateTime } from '../../utils/format'

const loading = ref(true)
const status = ref('')
const list = ref([])

function statusType(s) {
  if (s === 'pending') return 'warning'
  if (s === 'serving') return 'success'
  if (s === 'rejected') return 'danger'
  if (s === 'completed') return ''
  return 'info'
}

async function load() {
  loading.value = true
  try {
    list.value = (await getAdminRequests(status.value || undefined)) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.toolbar-tip { font-size: 12px; color: var(--text-3); }
.urgency-tag { display: inline-block; margin-top: 2px; padding: 0 6px; font-size: 11px; line-height: 1.6; border: 1px solid var(--line); border-radius: 3px; color: var(--text-2); background: #f7f9f8; }
.urgency-tag.urgent { color: #a66a00; background: #fff7e6; border-color: #f0d39a; }
.urgency-tag.emergency { color: #a93226; background: #fbe4e0; border-color: #e9b3ac; }
</style>
