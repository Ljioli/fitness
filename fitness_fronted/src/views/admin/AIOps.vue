<template>
  <div>
    <div class="page-title">AI 服务管理（占位）</div>
    <div class="page-card">
      <div class="toolbar">
        <el-tag type="info">{{ aiEnabled ? 'AI 服务已接入' : 'AI 模型暂未接入' }}</el-tag>
        <el-button @click="load">刷新</el-button>
      </div>
      <el-alert v-if="message" type="info" :closable="false" :title="message" style="margin-bottom:14px" />
      <el-table v-loading="loading" :data="docs" border stripe style="width:100%" empty-text="暂无知识文档">
        <el-table-column prop="id" label="ID" width="64" />
        <el-table-column prop="title" label="文档" min-width="220" show-overflow-tooltip />
        <el-table-column prop="category" label="分类" width="130" />
        <el-table-column label="处理状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.processStatus)" size="small">
              {{ row.processStatusText || processText(row.processStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="失败原因" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.processStatus === 'failed' ? (row.failureReason || '—') : '—' }}</template>
        </el-table-column>
        <el-table-column label="启用状态" width="92">
          <template #default="{ row }">
            <el-tag :type="row.enabled === 1 ? 'success' : 'info'" size="small">{{ row.enabled === 1 ? '已启用' : '已停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="160">
          <template #default="{ row }">{{ fmtDateTime(row.updatedAt) }}</template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">
        本页展示本地知识文档处理队列与处理状态（pending 待处理 / processing 处理中 / success 处理完成 / failed 处理失败），处理状态与失败原因仅在管理端展示；AI 模型与向量库将在后续阶段实现，当前不在验收范围内。
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getAdminAiOps } from '../../api/admin'
import { fmtDateTime } from '../../utils/format'

const loading = ref(true)
const aiEnabled = ref(false)
const message = ref('')
const docs = ref([])

function processText(s) {
  if (s === 'pending') return '待处理'
  if (s === 'processing') return '处理中'
  if (s === 'success') return '处理完成'
  if (s === 'failed') return '处理失败'
  return s || '待处理'
}

function statusTagType(s) {
  if (s === 'success') return 'success'
  if (s === 'pending') return 'warning'
  if (s === 'failed') return 'danger'
  return 'info'
}

async function load() {
  loading.value = true
  try {
    const data = await getAdminAiOps()
    aiEnabled.value = !!data?.aiEnabled
    message.value = data?.message || ''
    docs.value = data?.docs || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; }
</style>
