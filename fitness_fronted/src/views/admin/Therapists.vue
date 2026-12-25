<template>
  <div>
    <div class="page-title">康复师管理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索账号、姓名或专业方向" clearable style="width:240px" @keyup.enter="load" @clear="load" />
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="resetKeyword">重置</el-button>
        <el-button type="success" @click="openCreate">+ 创建康复师账号</el-button>
      </div>

      <el-tabs v-model="status" class="status-tabs" @tab-change="load">
        <el-tab-pane v-for="t in tabs" :key="t.value" :name="t.value">
          <template #label>
            <span>{{ t.label }} <em class="tab-count">{{ summary[t.value] ?? 0 }}</em></span>
          </template>
        </el-tab-pane>
      </el-tabs>

      <el-table v-loading="loading" :data="list" border stripe style="width:100%" :empty-text="emptyText">
        <el-table-column prop="therapistId" label="康复师ID" width="84" />
        <el-table-column prop="username" label="登录账号" width="120" />
        <el-table-column prop="realName" label="姓名" width="90" />
        <el-table-column prop="specialty" label="专业方向" width="130" />
        <el-table-column prop="title" label="职称" width="110">
          <template #default="{ row }">{{ row.title || '—' }}</template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="120">
          <template #default="{ row }">{{ row.phone || '—' }}</template>
        </el-table-column>
        <el-table-column prop="sourceText" label="账号来源" width="96" />
        <el-table-column prop="introduction" label="个人简介" min-width="150" show-overflow-tooltip>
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
        <el-table-column label="账号状态" width="86">
          <template #default="{ row }">
            <el-tag size="small" :type="row.enabled === 1 ? 'success' : 'danger'">{{ row.enabled === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="auditRemark" label="审核意见" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.auditRemark || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <template v-if="row.statusKey === 'pending'">
              <el-button type="primary" link size="small" :loading="busyId === row.therapistId" @click="approve(row)">通过</el-button>
              <el-button type="danger" link size="small" @click="openReject(row)">驳回</el-button>
            </template>
            <template v-else-if="row.statusKey === 'approved'">
              <el-button type="danger" link size="small" :loading="busyId === row.userId" @click="toggleStatus(row)">停用</el-button>
              <el-button type="primary" link size="small" :loading="busyId === row.userId" @click="resetPwd(row)">重置密码</el-button>
            </template>
            <template v-else-if="row.statusKey === 'disabled'">
              <el-button type="success" link size="small" :loading="busyId === row.userId" @click="toggleStatus(row)">启用</el-button>
              <el-button type="primary" link size="small" :loading="busyId === row.userId" @click="resetPwd(row)">重置密码</el-button>
            </template>
            <span v-else class="muted">已驳回</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">
        本页合并康复师账号管理与注册审核，以状态页签区分：待审核可执行通过 / 驳回；已通过可停用或重置密码；已停用可重新启用或重置密码（账号停用优先归类为“已停用”）。管理员直接创建的康复师账号默认审核通过并启用，首次登录需修改初始密码。审核、停用、启用、重置密码等敏感操作均写入操作日志。
      </div>
    </div>

    <el-dialog v-model="rejectVisible" title="驳回注册申请" width="460px">
      <p class="dlg-tip">驳回康复师「{{ currentRow?.realName }}（{{ currentRow?.username }}）」的注册申请，审核意见将记录在档案中（选填，最多 500 字）。</p>
      <el-input v-model="remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="请输入驳回原因" />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="confirmReject">确认驳回</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="createVisible" title="创建康复师账号" width="500px">
      <el-form label-position="top">
        <el-form-item label="登录用户名 *">
          <el-input v-model="form.username" maxlength="30" placeholder="3-30位字母、数字或下划线" />
        </el-form-item>
        <el-form-item label="真实姓名 *">
          <el-input v-model="form.realName" maxlength="50" placeholder="请输入真实姓名" />
        </el-form-item>
        <el-form-item label="初始密码（选填）">
          <el-input v-model="form.password" maxlength="50" placeholder="不填则默认 123456（6-50位）" />
        </el-form-item>
        <el-form-item label="专业方向 *">
          <el-select v-model="form.specialty" placeholder="请选择专业方向" style="width:100%">
            <el-option v-for="s in specialties" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
        <el-form-item label="职称（选填）">
          <el-input v-model="form.title" maxlength="50" placeholder="如：主管康复治疗师" />
        </el-form-item>
        <el-form-item label="手机号（选填）">
          <el-input v-model="form.phone" maxlength="20" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="个人简介（选填）">
          <el-input v-model="form.introduction" type="textarea" :rows="3" maxlength="1000" placeholder="擅长方向、康复经验等" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">确认创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminTherapists, getAdminTherapistSummary, createAdminTherapist,
  approveAdminAudit, rejectAdminAudit, updateAdminUserStatus, resetAdminUserPassword
} from '../../api/admin'
import { getRegisterOptions } from '../../api/auth'
import { fmtDateTime } from '../../utils/format'

const route = useRoute()
const loading = ref(true)
const keyword = ref('')
const status = ref('pending')
const list = ref([])
const summary = ref({ pending: 0, approved: 0, rejected: 0, disabled: 0, total: 0 })
const busyId = ref(null)
const specialties = ref([])
const createVisible = ref(false)
const creating = ref(false)
const form = reactive({ username: '', realName: '', password: '', specialty: '', title: '', phone: '', introduction: '' })

const currentRow = ref(null)
const rejectVisible = ref(false)
const remark = ref('')
const rejecting = ref(false)

const STATUS_VALUES = ['pending', 'approved', 'rejected', 'disabled']
const tabs = [
  { value: 'pending', label: '待审核' },
  { value: 'approved', label: '已通过' },
  { value: 'rejected', label: '已驳回' },
  { value: 'disabled', label: '已停用' }
]
const emptyText = computed(() => {
  const map = { pending: '暂无待审核注册申请', approved: '暂无已通过康复师', rejected: '暂无已驳回申请', disabled: '暂无已停用康复师' }
  return map[status.value] || '暂无康复师账号'
})

function statusType(s) {
  return s === 'approved' ? 'success' : (s === 'pending' ? 'warning' : 'danger')
}

function routeStatus() {
  const raw = Array.isArray(route.query.status) ? route.query.status[0] : route.query.status
  return STATUS_VALUES.includes(raw) ? raw : null
}

async function load() {
  loading.value = true
  try {
    const params = { status: status.value }
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    const [summaryData, listData] = await Promise.all([
      getAdminTherapistSummary(),
      getAdminTherapists(params)
    ])
    if (summaryData) summary.value = { ...summary.value, ...summaryData }
    list.value = listData || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function resetKeyword() {
  keyword.value = ''
  load()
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
  busyId.value = row.therapistId
  try {
    await approveAdminAudit(row.therapistId, value || null)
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
    await rejectAdminAudit(currentRow.value.therapistId, remark.value.trim() || null)
    ElMessage.success('已驳回该注册申请')
    rejectVisible.value = false
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    rejecting.value = false
  }
}

async function toggleStatus(row) {
  const next = row.enabled === 1 ? 0 : 1
  const action = next === 0 ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(
      next === 0
        ? `确认停用康复师「${row.username}（${row.realName}）」吗？停用后该账号无法登录，已登录的会话立即失效，可在“已停用”页签重新启用。`
        : `确认启用康复师「${row.username}（${row.realName}）」吗？启用后按原审核状态恢复登录权限。`,
      action + '康复师账号', { type: 'warning', confirmButtonText: '确认' + action, cancelButtonText: '取消' }
    )
  } catch (e) { return }
  busyId.value = row.userId
  try {
    await updateAdminUserStatus(row.userId, next)
    ElMessage.success(next === 1 ? '康复师账号已启用' : '康复师账号已停用')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busyId.value = null
  }
}

async function resetPwd(row) {
  let value
  try {
    const res = await ElMessageBox.prompt(
      `将重置康复师账号「${row.username}（${row.realName}）」的登录密码。可输入新密码（6-50位），留空则重置为默认密码 123456。重置后首次登录需修改密码。`,
      '重置密码', {
        confirmButtonText: '确认重置', cancelButtonText: '取消',
        inputPlaceholder: '留空则重置为 123456',
        inputValidator: v => !v || (v.length >= 6 && v.length <= 50) || '密码长度需为6-50位'
      }
    )
    value = res.value
  } catch (e) { return }
  busyId.value = row.userId
  try {
    const data = await resetAdminUserPassword(row.userId, value ? value : null)
    ElMessage.success(`密码已重置为 ${data?.defaultPassword || '123456'}，首次登录需修改密码`)
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busyId.value = null
  }
}

async function openCreate() {
  Object.assign(form, { username: '', realName: '', password: '', specialty: '', title: '', phone: '', introduction: '' })
  createVisible.value = true
  if (specialties.value.length === 0) {
    try {
      const opt = await getRegisterOptions()
      specialties.value = opt?.specialties || []
    } catch (e) { /* 忽略 */ }
  }
}

async function submitCreate() {
  const username = form.username.trim()
  if (!/^[A-Za-z0-9_]{3,30}$/.test(username)) return ElMessage.warning('用户名需为3-30位字母、数字或下划线')
  if (!form.realName.trim()) return ElMessage.warning('请输入真实姓名')
  if (form.password && (form.password.length < 6 || form.password.length > 50)) return ElMessage.warning('密码长度需为6-50位')
  if (!form.specialty) return ElMessage.warning('请选择专业方向')
  creating.value = true
  try {
    const data = await createAdminTherapist({
      username,
      realName: form.realName.trim(),
      password: form.password || null,
      specialty: form.specialty,
      title: form.title.trim() || null,
      phone: form.phone.trim() || null,
      introduction: form.introduction.trim() || null
    })
    ElMessage.success(`康复师账号已创建，登录账号：${data.username}，初始密码：${data.initialPassword}（首次登录需修改密码）`)
    createVisible.value = false
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    creating.value = false
  }
}

watch(() => route.query.status, () => {
  const target = routeStatus()
  if (target && target !== status.value) {
    status.value = target
    load()
  }
})

onMounted(() => {
  const target = routeStatus()
  if (target) status.value = target
  load()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; flex-wrap: wrap; }
.muted { font-size: 12px; color: var(--text-3); }
.dlg-tip { font-size: 12.5px; color: var(--text-2); line-height: 1.7; margin-bottom: 12px; }
.status-tabs { margin-bottom: 10px; }
.status-tabs :deep(.el-tabs__content) { display: none; }
.tab-count { font-style: normal; margin-left: 2px; padding: 0 6px; border-radius: 8px; background: #eef2f8; color: var(--text-2); font-size: 11px; line-height: 16px; }
</style>
