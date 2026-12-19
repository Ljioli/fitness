<template>
  <div>
    <div class="page-title">历史服务记录</div>
    <div class="page-card">
      <div class="toolbar">
        <el-button @click="load">刷新</el-button>
        <span class="toolbar-tip">共 {{ list.length }} 条已完成服务记录</span>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="暂无历史服务记录">
        <el-table-column prop="id" label="申请ID" width="76" />
        <el-table-column prop="patientName" label="患者" width="110" />
        <el-table-column prop="description" label="求助描述" min-width="200" show-overflow-tooltip />
        <el-table-column prop="statusText" label="状态" width="86" />
        <el-table-column label="受理时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.acceptedAt) }}</template>
        </el-table-column>
        <el-table-column label="完成时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.completedAt) }}</template>
        </el-table-column>
        <el-table-column label="指导建议" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.guidance || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="openData(row)">查看数据</el-button>
            <el-button link size="small" @click="$router.push({ path: '/therapist/chat', query: { requestId: row.id } })">查看沟通记录</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">服务完成后历史记录保留，聊天转为只读，仍可回看历史消息与患者授权数据。</div>
    </div>
    <PatientDataDrawer v-model="dataVisible" :request-id="dataRequestId" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getTherapistPatients } from '../../api/therapist'
import { fmtDateTime } from '../../utils/format'
import PatientDataDrawer from '../../components/PatientDataDrawer.vue'

const loading = ref(true)
const list = ref([])
const dataVisible = ref(false)
const dataRequestId = ref(null)

async function load() {
  loading.value = true
  try {
    list.value = (await getTherapistPatients('completed')) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function openData(row) {
  dataRequestId.value = row.id
  dataVisible.value = true
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 14px; }
.toolbar-tip { font-size: 12px; color: var(--text-3); }
</style>
