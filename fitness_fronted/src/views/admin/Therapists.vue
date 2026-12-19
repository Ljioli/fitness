<template>
  <div>
    <div class="page-title">康复师账号管理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索账号、姓名或专业方向" clearable style="width:240px" @keyup.enter="load" @clear="load" />
        <el-select v-model="auditStatus" placeholder="全部审核状态" clearable style="width:150px" @change="load">
          <el-option label="已通过" value="approved" />
          <el-option label="待审核" value="pending" />
          <el-option label="已驳回" value="rejected" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button type="success" @click="openCreate">+ 创建康复师账号</el-button>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="暂无康复师账号">
        <el-table-column prop="id" label="康复师ID" width="84" />
        <el-table-column prop="username" label="登录账号" width="120" />
        <el-table-column prop="realName" label="姓名" width="96" />
        <el-table-column prop="specialty" label="专业方向" width="136" />
        <el-table-column prop="title" label="职称" width="110">
          <template #default="{ row }">{{ row.title || '—' }}</template>
        </el-table-column>
        <el-table-column prop="sourceText" label="账号来源" width="96" />
        <el-table-column label="审核状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.auditStatus)">{{ row.auditStatusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="账号状态" width="86">
          <template #default="{ row }">
            <el-tag size="small" :type="row.enabled === 1 ? 'success' : 'danger'">{{ row.enabled === 1 ? '启用' : '禁用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.auditStatus === 'pending'" type="primary" link size="small" @click="$router.push('/admin/audit')">去审核</el-button>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">管理员可直接创建康复师账号（默认审核通过并启用，首次登录需修改初始密码）；账号启停与密码重置请前往「用户管理」操作；自主注册的康复师需在「注册审核」中通过后方可登录。</div>
    </div>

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
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminTherapists, createAdminTherapist } from '../../api/admin'
import { getRegisterOptions } from '../../api/auth'
import { fmtDateTime } from '../../utils/format'

const loading = ref(true)
const keyword = ref('')
const auditStatus = ref('')
const list = ref([])
const specialties = ref([])
const createVisible = ref(false)
const creating = ref(false)
const form = reactive({ username: '', realName: '', password: '', specialty: '', title: '', phone: '', introduction: '' })

function statusType(s) {
  return s === 'approved' ? 'success' : (s === 'pending' ? 'warning' : 'danger')
}

async function load() {
  loading.value = true
  try {
    const params = {}
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (auditStatus.value) params.auditStatus = auditStatus.value
    list.value = (await getAdminTherapists(params)) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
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

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.muted { font-size: 12px; color: var(--text-3); }
</style>
