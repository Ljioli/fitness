<template>
  <div>
    <div class="page-title">患者服务管理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-radio-group v-model="status" @change="load">
          <el-radio-button value="serving">服务中</el-radio-button>
          <el-radio-button value="completed">已完成</el-radio-button>
          <el-radio-button value="all">全部服务患者</el-radio-button>
        </el-radio-group>
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="$router.push('/therapist/chat')">进入沟通</el-button>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="暂无患者服务记录">
        <el-table-column prop="id" label="申请ID" width="76" />
        <el-table-column prop="patientName" label="患者" width="110" />
        <el-table-column prop="description" label="求助描述" min-width="180" show-overflow-tooltip />
        <el-table-column prop="authScope" label="本次授权范围" width="190" show-overflow-tooltip />
        <el-table-column label="康复档案摘要" width="190" show-overflow-tooltip>
          <template #default="{ row }">{{ row.rehabSummary || '患者未完善档案' }}</template>
        </el-table-column>
        <el-table-column prop="statusText" label="服务状态" width="90" />
        <el-table-column label="受理时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.acceptedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="openData(row)">查看数据</el-button>
            <el-button type="primary" link size="small" @click="openGuidance(row)">{{ row.guidance ? '编辑建议' : '指导建议' }}</el-button>
            <template v-if="row.status === 'serving' || row.status === 'accepted'">
              <el-button link size="small" @click="$router.push({ path: '/therapist/chat', query: { requestId: row.id } })">沟通</el-button>
              <el-button type="warning" link size="small" :loading="busy === row.id" @click="complete(row)">完成</el-button>
            </template>
            <el-button v-else link size="small" @click="$router.push({ path: '/therapist/chat', query: { requestId: row.id } })">查看记录</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">访问权限绑定具体申请，不因曾建立服务关系而继承其他申请的授权；基本资料默认包含当前康复档案摘要；服务完成后会话只读。</div>
    </div>

    <el-dialog v-model="guidanceVisible" title="填写康复指导建议" width="520px">
      <p class="dlg-tip">患者：{{ currentRow?.patientName }} · 申请 #{{ currentRow?.id }}（保存后患者端“阶段康复总结”与“我的申请”可查看）</p>
      <el-input v-model="guidanceText" type="textarea" :rows="6" maxlength="2000" show-word-limit placeholder="请填写康复指导建议，如训练频次、动作要点、注意事项等" />
      <template #footer>
        <el-button @click="guidanceVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingGuidance" @click="saveGuidance">保存指导建议</el-button>
      </template>
    </el-dialog>

    <PatientDataDrawer v-model="dataVisible" :request-id="dataRequestId" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getTherapistPatients, completeTherapistRequest, saveTherapistGuidance } from '../../api/therapist'
import { fmtDateTime } from '../../utils/format'
import PatientDataDrawer from '../../components/PatientDataDrawer.vue'

const loading = ref(true)
const status = ref('serving')
const list = ref([])
const busy = ref(null)
const currentRow = ref(null)
const dataVisible = ref(false)
const dataRequestId = ref(null)
const guidanceVisible = ref(false)
const guidanceText = ref('')
const savingGuidance = ref(false)

async function load() {
  loading.value = true
  try {
    list.value = (await getTherapistPatients(status.value)) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function openData(row) {
  currentRow.value = row
  dataRequestId.value = row.id
  dataVisible.value = true
}

function openGuidance(row) {
  currentRow.value = row
  guidanceText.value = row.guidance || ''
  guidanceVisible.value = true
}

async function saveGuidance() {
  if (!guidanceText.value.trim()) return ElMessage.warning('请填写指导建议内容')
  if (guidanceText.value.trim().length > 2000) return ElMessage.warning('指导建议不能超过2000字')
  savingGuidance.value = true
  try {
    await saveTherapistGuidance(currentRow.value.id, guidanceText.value.trim())
    ElMessage.success('指导建议已保存，患者端可查看')
    guidanceVisible.value = false
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    savingGuidance.value = false
  }
}

async function complete(row) {
  try {
    await ElMessageBox.confirm(
      `确认将患者「${row.patientName}」的服务标记为已完成吗？完成后聊天会话将转为只读，无法继续发送消息。`,
      '完成服务', { type: 'warning', confirmButtonText: '确认完成', cancelButtonText: '取消' }
    )
  } catch (e) { return }
  busy.value = row.id
  try {
    await completeTherapistRequest(row.id)
    ElMessage.success('服务已完成，会话已转为只读')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busy.value = null
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.dlg-tip { font-size: 12.5px; color: var(--text-2); line-height: 1.7; margin-bottom: 12px; }
</style>
