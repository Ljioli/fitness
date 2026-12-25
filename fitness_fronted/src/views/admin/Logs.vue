<template>
  <div>
    <div class="page-title">操作日志</div>
    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索操作人、操作类型或详情" clearable style="width:260px" @keyup.enter="load" @clear="load" />
        <el-select v-model="operation" placeholder="全部操作类型" clearable filterable style="width:200px" @change="load">
          <el-option v-for="op in operations" :key="op" :label="op" :value="op" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="resetFilter">重置</el-button>
        <el-button @click="load">刷新</el-button>
        <span class="toolbar-tip">当前展示 {{ list.length }} 条（最多最近 200 条）</span>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="暂无操作日志">
        <el-table-column prop="id" label="ID" width="68" />
        <el-table-column label="操作时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="110">
          <template #default="{ row }">{{ row.operatorName || '系统' }}</template>
        </el-table-column>
        <el-table-column prop="operatorUsername" label="登录账号" width="120">
          <template #default="{ row }">{{ row.operatorUsername || '—' }}</template>
        </el-table-column>
        <el-table-column prop="operatorRoleText" label="角色" width="96" />
        <el-table-column label="操作类型" width="150">
          <template #default="{ row }">
            <el-tag size="small" :type="operationTagType(row.operation)">{{ row.operation }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="detail" label="操作详情" min-width="300" show-overflow-tooltip />
      </el-table>
      <div class="demo-tip">
        操作日志为只读审计记录，记录管理员对账号启停、密码重置、康复师审核、知识文档、字典与公告等关键操作（含操作人、角色、时间与详情）。本页不提供修改或删除入口，以便敏感操作可追溯。
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getAdminLogs, getAdminLogOperations } from '../../api/admin'
import { fmtDateTime } from '../../utils/format'

const loading = ref(true)
const keyword = ref('')
const operation = ref('')
const operations = ref([])
const list = ref([])

function operationTagType(op) {
  if (!op) return 'info'
  if (op.includes('禁用') || op.includes('停用') || op.includes('驳回') || op.includes('删除') || op.includes('下线')) return 'danger'
  if (op.includes('审核通过') || op.includes('启用') || op.includes('发布')) return 'success'
  if (op.includes('重置')) return 'warning'
  return 'info'
}

async function loadOperations() {
  try {
    operations.value = (await getAdminLogOperations()) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function load() {
  loading.value = true
  try {
    const params = {}
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (operation.value) params.operation = operation.value
    list.value = (await getAdminLogs(params)) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function resetFilter() {
  keyword.value = ''
  operation.value = ''
  load()
}

onMounted(async () => {
  await loadOperations()
  await load()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.toolbar-tip { font-size: 12px; color: var(--text-3); }
</style>
