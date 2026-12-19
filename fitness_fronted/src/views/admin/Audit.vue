<template>
  <div>
    <div class="page-title">康复师注册审核</div>
    <div class="page-card">
      <div class="toolbar">
        <el-select v-model="status" style="width:150px" @change="load">
          <el-option label="待审核" value="pending" />
          <el-option label="已通过" value="approved" />
          <el-option label="已驳回" value="rejected" />
          <el-option label="全部" value="all" />
        </el-select>
        <el-input v-model="keyword" placeholder="搜索账号、姓名或专业方向" clearable style="width:240px" @keyup.enter="load" @clear="load" />
        <el-button type="primary" @click="load">查询</el-button>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="暂无注册申请">
        <el-table-column prop="id" label="康复师ID" width="84" />
        <el-table-column prop="username" label="登录账号" width="120" />
        <el-table-column prop="realName" label="姓名" width="96" />
        <el-table-column prop="specialty" label="专业方向" width="136" />
        <el-table-column prop="title" label="职称" width="110">
          <template #default="{ row }">{{ row.title || '—' }}</template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="120">
          <template #default="{ row }">{{ row.phone || '—' }}</template>
        </el-table-column>
        <el-table-column prop="sourceText" label="账号来源" width="96" />
        <el-table-column prop="introduction" label="个人简介" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.introduction || '—' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.submitAt) }}</template>
        </el-table-column>
        <el-table-column label="审核状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.auditStatus)">{{ row.auditStatusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="auditRemark" label="审核意见" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.auditRemark || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <template v-if="row.auditStatus === 'pending'">
              <el-button type="primary" link size="small" :loading="busyId === row.id" @click="approve(row)">通过</el-button>
              <el-button type="danger" link size="small" @click="openReject(row)">驳回</el-button>
            </template>
            <span v-else class="muted">已处理</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">审核通过后康复师方可登录工作台；驳回后该账号无法登录，审核意见将记录在档案中。管理员直接创建的康复师账号默认审核通过，不在待审核列表中。</div>
    </div>

    <el-dialog v-model="rejectVisible" title="驳回注册申请" width="460px">
      <p class="dlg-tip">驳回康复师「{{ currentRow?.realName }}（{{ currentRow?.username }}）」的注册申请，审核意见将记录在档案中（选填，最多 500 字）。</p>
      <el-input v-model="remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="请输入驳回原因" />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="confirmReject">确认驳回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminAudits, approveAdminAudit, rejectAdminAudit } from '../../api/admin'
import { fmtDateTime } from '../../utils/format'

const loading = ref(true)
const status = ref('pending')
const keyword = ref('')
const list = ref([])
const busyId = ref(null)
const currentRow = ref(null)
const rejectVisible = ref(false)
const remark = ref('')
const rejecting = ref(false)

function statusType(s) {
  return s === 'approved' ? 'success' : (s === 'pending' ? 'warning' : 'danger')
}

async function load() {
  loading.value = true
  try {
    const params = { status: status.value }
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    list.value = (await getAdminAudits(params)) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

async function approve(row) {
  let value = ''
  try {
    const res = await ElMessageBox.prompt(
      `确认通过康复师「${row.realName}（${row.username}）」的注册申请吗？通过后该账号可登录工作台。可填写审核意见（选填）。`,
      '通过审核', {
        confirmButtonText: '确认通过', cancelButtonText: '取消',
        inputPlaceholder: '审核意见（选填，默认“审核通过”）',
        inputValidator: v => !v || v.length <= 500 || '审核意见不能超过500字'
      }
    )
    value = (res.value || '').trim()
  } catch (e) { return }
  busyId.value = row.id
  try {
    await approveAdminAudit(row.id, value || null)
    ElMessage.success('已审核通过')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busyId.value = null
  }
}

function openReject(row) {
  currentRow.value = row
  remark.value = ''
  rejectVisible.value = true
}

async function confirmReject() {
  if (!currentRow.value) return
  rejecting.value = true
  try {
    await rejectAdminAudit(currentRow.value.id, remark.value.trim() || null)
    ElMessage.success('已驳回该注册申请')
    rejectVisible.value = false
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    rejecting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.muted { font-size: 12px; color: var(--text-3); }
.dlg-tip { font-size: 12.5px; color: var(--text-2); line-height: 1.7; margin-bottom: 12px; }
</style>
