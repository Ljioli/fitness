<template>
  <div>
    <div class="page-title">公告管理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索公告标题或正文" clearable style="width:240px" @keyup.enter="load" @clear="load" />
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="resetFilter">重置</el-button>
        <el-button type="success" @click="openCreate">+ 新增公告</el-button>
        <span class="toolbar-tip">共 {{ list.length }} 条公告</span>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="暂无系统公告">
        <el-table-column prop="id" label="ID" width="64" />
        <el-table-column prop="title" label="公告标题" min-width="190" show-overflow-tooltip />
        <el-table-column prop="content" label="公告正文" min-width="280" show-overflow-tooltip />
        <el-table-column label="状态" width="96">
          <template #default="{ row }">
            <el-tag size="small" :type="row.enabled === 1 ? 'success' : 'info'">{{ row.enabled === 1 ? '已发布' : '草稿' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="196" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="openEdit(row)">编辑</el-button>
            <el-button
              :type="row.enabled === 1 ? 'warning' : 'success'"
              link size="small"
              :loading="busyId === row.id"
              @click="toggleEnabled(row)"
            >{{ row.enabled === 1 ? '下线' : '发布' }}</el-button>
            <el-button type="danger" link size="small" :loading="busyId === row.id" @click="removeNotice(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">
        公告用于发布系统使用说明、维护通知等。已发布公告展示在登录页右侧（最多展示最近 5 条），草稿仅管理员可见；下线或删除后登录页不再展示。新增、编辑、发布 / 下线与删除均写入操作日志。
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑公告' : '新增公告'" width="560px">
      <el-form label-position="top">
        <el-form-item label="公告标题 *">
          <el-input v-model="form.title" maxlength="200" show-word-limit placeholder="请输入公告标题" />
        </el-form-item>
        <el-form-item label="公告正文 *">
          <el-input v-model="form.content" type="textarea" :rows="6" maxlength="4000" show-word-limit placeholder="请输入公告正文" />
        </el-form-item>
        <el-form-item label="发布状态">
          <el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" active-text="发布（登录页可见）" inactive-text="保存为草稿" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminNotices, createAdminNotice, updateAdminNotice, setAdminNoticeEnabled, deleteAdminNotice
} from '../../api/admin'
import { fmtDateTime } from '../../utils/format'

const loading = ref(true)
const busyId = ref(null)
const keyword = ref('')
const list = ref([])
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const form = reactive({ title: '', content: '', enabled: 0 })

async function load() {
  loading.value = true
  try {
    const params = {}
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    list.value = (await getAdminNotices(params)) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function resetFilter() {
  keyword.value = ''
  load()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { title: '', content: '', enabled: 0 })
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, { title: row.title || '', content: row.content || '', enabled: row.enabled ?? 0 })
  dialogVisible.value = true
}

async function submit() {
  const title = form.title.trim()
  const content = form.content.trim()
  if (!title) return ElMessage.warning('请输入公告标题')
  if (!content) return ElMessage.warning('请输入公告正文')
  saving.value = true
  try {
    if (editingId.value) {
      await updateAdminNotice(editingId.value, { title, content, enabled: form.enabled })
      ElMessage.success('公告已保存')
    } else {
      await createAdminNotice({ title, content, enabled: form.enabled })
      ElMessage.success(form.enabled === 1 ? '公告已发布，登录页可见' : '公告已保存为草稿')
    }
    dialogVisible.value = false
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function toggleEnabled(row) {
  const next = row.enabled === 1 ? 0 : 1
  const action = next === 1 ? '发布' : '下线'
  try {
    await ElMessageBox.confirm(
      next === 1
        ? `确认发布公告《${row.title}》吗？发布后登录页可见。`
        : `确认下线公告《${row.title}》吗？下线后登录页不再展示，公告仍保留在管理列表中。`,
      action + '公告', { type: 'warning', confirmButtonText: '确认' + action, cancelButtonText: '取消' }
    )
  } catch (e) { return }
  busyId.value = row.id
  try {
    await setAdminNoticeEnabled(row.id, next)
    ElMessage.success(next === 1 ? '公告已发布，登录页可见' : '公告已下线')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busyId.value = null
  }
}

async function removeNotice(row) {
  try {
    await ElMessageBox.confirm(
      `确认删除公告《${row.title}》吗？删除后不可恢复，登录页将不再展示该公告。`,
      '删除公告', { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
    )
  } catch (e) { return }
  busyId.value = row.id
  try {
    await deleteAdminNotice(row.id)
    ElMessage.success('公告已删除')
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
.toolbar-tip { font-size: 12px; color: var(--text-3); }
</style>
