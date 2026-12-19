<template>
  <div>
    <div class="page-title">康复知识管理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索文档标题或描述" clearable style="width:240px" @keyup.enter="load" @clear="load" />
        <el-select v-model="category" placeholder="全部分类" clearable style="width:160px" @change="load">
          <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button type="success" @click="openCreate">+ 上传文档</el-button>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="暂无知识文档">
        <el-table-column prop="id" label="ID" width="64" />
        <el-table-column prop="title" label="文档标题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="category" label="分类" width="130" />
        <el-table-column prop="description" label="文档描述" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.description || '—' }}</template>
        </el-table-column>
        <el-table-column label="处理状态" width="96">
          <template #default="{ row }">
            <el-tag :type="row.processStatus === 'completed' ? 'success' : (row.processStatus === 'pending' ? 'warning' : 'info')" size="small">
              {{ processText(row.processStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="上架状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.enabled === 1 ? 'success' : 'info'" size="small">{{ row.enabled === 1 ? '已上架' : '已下架' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="openEdit(row)">编辑</el-button>
            <el-button :type="row.enabled === 1 ? 'warning' : 'success'" link size="small" :loading="busyId === row.id" @click="toggleEnabled(row)">
              {{ row.enabled === 1 ? '下架' : '上架' }}
            </el-button>
            <el-button type="danger" link size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">上架后的知识文档会展示在患者端「康复知识库」与患者首页推荐中；下架或删除后患者端不再可见。文档正文处理与 AI 问答接入将在后续阶段完成，当前处理状态为待处理。</div>
    </div>

    <el-dialog v-model="editVisible" :title="isEdit ? '编辑知识文档' : '上传知识文档'" width="540px">
      <el-form label-position="top">
        <el-form-item label="文档标题 *">
          <el-input v-model="form.title" maxlength="200" placeholder="请输入文档标题" />
        </el-form-item>
        <el-form-item label="知识分类 *">
          <el-select v-model="form.category" placeholder="请选择知识分类" style="width:100%">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="文档描述">
          <el-input v-model="form.description" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="文档摘要，将展示在知识列表与详情页中" />
        </el-form-item>
        <el-form-item label="文件地址（选填）">
          <el-input v-model="form.fileUrl" maxlength="255" placeholder="文档文件链接，选填" />
        </el-form-item>
        <el-form-item label="上架状态">
          <el-switch v-model="form.enabledBool" active-text="上架" inactive-text="下架" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">{{ isEdit ? '保存修改' : '确认上传' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminKnowledge, getAdminKnowledgeCategories, createAdminKnowledge,
  updateAdminKnowledge, deleteAdminKnowledge
} from '../../api/admin'
import { fmtDateTime } from '../../utils/format'

const loading = ref(true)
const keyword = ref('')
const category = ref('')
const list = ref([])
const categories = ref([])
const busyId = ref(null)

const editVisible = ref(false)
const isEdit = ref(false)
const editingId = ref(null)
const saving = ref(false)
const form = reactive({ title: '', category: '', description: '', fileUrl: '', enabledBool: true })

function processText(s) {
  if (s === 'completed') return '已处理'
  if (s === 'pending') return '待处理'
  return s || '待处理'
}

async function load() {
  loading.value = true
  try {
    const params = {}
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (category.value) params.category = category.value
    list.value = (await getAdminKnowledge(params)) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function openCreate() {
  isEdit.value = false
  editingId.value = null
  Object.assign(form, { title: '', category: categories.value[0] || '', description: '', fileUrl: '', enabledBool: true })
  editVisible.value = true
}

function openEdit(row) {
  isEdit.value = true
  editingId.value = row.id
  Object.assign(form, {
    title: row.title || '',
    category: row.category || '',
    description: row.description || '',
    fileUrl: row.fileUrl || '',
    enabledBool: row.enabled === 1
  })
  editVisible.value = true
}

async function submit() {
  const title = form.title.trim()
  if (!title) return ElMessage.warning('请输入文档标题')
  if (title.length > 200) return ElMessage.warning('标题不能超过200字')
  if (!form.category) return ElMessage.warning('请选择知识分类')
  saving.value = true
  try {
    const payload = {
      title,
      category: form.category,
      description: form.description.trim() || null,
      fileUrl: form.fileUrl.trim() || null,
      enabled: form.enabledBool ? 1 : 0
    }
    if (isEdit.value) {
      await updateAdminKnowledge(editingId.value, payload)
      ElMessage.success('知识文档已更新')
    } else {
      await createAdminKnowledge(payload)
      ElMessage.success('知识文档已上传')
    }
    editVisible.value = false
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function toggleEnabled(row) {
  const next = row.enabled === 1 ? 0 : 1
  busyId.value = row.id
  try {
    await updateAdminKnowledge(row.id, {
      title: row.title,
      category: row.category,
      description: row.description || null,
      fileUrl: row.fileUrl || null,
      enabled: next
    })
    ElMessage.success(next === 1 ? '文档已上架' : '文档已下架')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busyId.value = null
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除知识文档《${row.title}》吗？删除后不可恢复，患者端将不再展示。`, '删除文档', {
      type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消'
    })
  } catch (e) { return }
  try {
    await deleteAdminKnowledge(row.id)
    ElMessage.success('知识文档已删除')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

onMounted(async () => {
  try {
    categories.value = (await getAdminKnowledgeCategories()) || []
  } catch (e) { /* 忽略 */ }
  load()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
</style>
