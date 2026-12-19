<template>
  <div>
    <div class="page-title">用户管理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索账号、姓名或手机号" clearable style="width:240px" @keyup.enter="load" @clear="load" />
        <el-select v-model="role" placeholder="全部角色" clearable style="width:140px" @change="load">
          <el-option label="患者" value="patient" />
          <el-option label="康复师" value="therapist" />
          <el-option label="管理员" value="admin" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="没有匹配的用户">
        <el-table-column prop="id" label="ID" width="64" />
        <el-table-column prop="username" label="登录账号" width="130" />
        <el-table-column prop="realName" label="姓名" width="100" />
        <el-table-column prop="roleText" label="角色" width="86" />
        <el-table-column prop="phone" label="手机号" width="130">
          <template #default="{ row }">{{ row.phone || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="86">
          <template #default="{ row }">
            <el-tag size="small" :type="row.enabled === 1 ? 'success' : 'danger'">{{ row.enabled === 1 ? '启用' : '禁用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="首次登录待改密" width="120">
          <template #default="{ row }">
            <el-tag v-if="row.firstLogin === 1" size="small" type="warning">需改密</el-tag>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <template v-if="row.role !== 'admin'">
              <el-button
                :type="row.enabled === 1 ? 'danger' : 'success'" link size="small"
                :loading="busyId === row.id" @click="toggleStatus(row)">
                {{ row.enabled === 1 ? '禁用' : '启用' }}
              </el-button>
              <el-button type="primary" link size="small" :loading="busyId === row.id" @click="resetPwd(row)">重置密码</el-button>
            </template>
            <span v-else class="muted">管理员账号不可操作</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">管理员可启用/禁用普通账号、重置密码；禁用后该用户无法登录且已有登录凭证立即失效。重置后用户首次登录需修改密码。管理员账号的状态与密码请在个人中心维护。</div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminUsers, updateAdminUserStatus, resetAdminUserPassword } from '../../api/admin'
import { fmtDateTime } from '../../utils/format'

const loading = ref(true)
const keyword = ref('')
const role = ref('')
const list = ref([])
const busyId = ref(null)

async function load() {
  loading.value = true
  try {
    const params = {}
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (role.value) params.role = role.value
    list.value = (await getAdminUsers(params)) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function reset() {
  keyword.value = ''
  role.value = ''
  load()
}

async function toggleStatus(row) {
  const next = row.enabled === 1 ? 0 : 1
  const action = next === 0 ? '禁用' : '启用'
  try {
    await ElMessageBox.confirm(
      next === 0
        ? `确认禁用账号「${row.username}（${row.realName}）」吗？禁用后该用户将无法登录，已登录的会话也会立即失效。`
        : `确认启用账号「${row.username}（${row.realName}）」吗？`,
      action + '账号', { type: 'warning', confirmButtonText: '确认' + action, cancelButtonText: '取消' }
    )
  } catch (e) { return }
  busyId.value = row.id
  try {
    await updateAdminUserStatus(row.id, next)
    ElMessage.success(next === 1 ? '账号已启用' : '账号已禁用')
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
      `将重置账号「${row.username}（${row.realName}）」的登录密码。可输入新密码（6-50位），留空则重置为默认密码 123456。重置后该用户下次登录需修改密码。`,
      '重置密码', {
        confirmButtonText: '确认重置', cancelButtonText: '取消',
        inputPlaceholder: '留空则重置为 123456',
        inputValidator: v => !v || (v.length >= 6 && v.length <= 50) || '密码长度需为6-50位'
      }
    )
    value = res.value
  } catch (e) { return }
  busyId.value = row.id
  try {
    const data = await resetAdminUserPassword(row.id, value ? value : null)
    ElMessage.success(`密码已重置为 ${data?.defaultPassword || '123456'}，该用户下次登录需修改密码`)
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busyId.value = null
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.muted { font-size: 12px; color: var(--text-3); }
</style>
