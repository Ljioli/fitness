<template>
  <div>
    <div class="page-title">康复知识管理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索标题、描述、正文或标签" clearable style="width:240px" @keyup.enter="load" @clear="load" />
        <el-select v-model="category" placeholder="全部分类" clearable style="width:150px" @change="load">
          <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
        </el-select>
        <el-select v-model="bodyPart" placeholder="全部部位" clearable style="width:130px" @change="load">
          <el-option v-for="o in bodyPartOptions" :key="o.code" :label="o.name" :value="o.code" />
        </el-select>
        <el-select v-model="rehabStage" placeholder="全部阶段" clearable style="width:130px" @change="load">
          <el-option v-for="o in rehabStageOptions" :key="o.code" :label="o.name" :value="o.code" />
        </el-select>
        <el-select v-model="processStatus" placeholder="全部状态" clearable style="width:130px" @change="load">
          <el-option v-for="o in processStatusOptions" :key="o.code" :label="o.name" :value="o.code" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button type="success" @click="openCreate">+ 新增知识</el-button>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="暂无知识文档">
        <el-table-column prop="id" label="ID" width="64" />
        <el-table-column prop="title" label="文档标题" min-width="190" show-overflow-tooltip />
        <el-table-column prop="category" label="分类" width="120" show-overflow-tooltip />
        <el-table-column label="适用部位" width="92">
          <template #default="{ row }">{{ row.bodyPartText || '通用' }}</template>
        </el-table-column>
        <el-table-column label="康复阶段" width="98">
          <template #default="{ row }">{{ row.rehabStageText || '通用' }}</template>
        </el-table-column>
        <el-table-column label="处理状态" width="104">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.processStatus)" size="small">
              {{ row.processStatusText || processText(row.processStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="启用状态" width="92">
          <template #default="{ row }">
            <el-tag :type="row.enabled === 1 ? 'success' : 'info'" size="small">{{ row.enabled === 1 ? '已启用' : '已停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="失败原因" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.processStatus === 'failed' ? (row.failureReason || '—') : '—' }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="openEdit(row)">编辑</el-button>
            <el-button :type="row.enabled === 1 ? 'warning' : 'success'" link size="small"
              :loading="busyId === row.id"
              :disabled="row.enabled !== 1 && !canEnableRow(row)"
              :title="row.enabled !== 1 && !canEnableRow(row) ? '仅处理完成且正文非空的知识可启用' : ''"
              @click="toggleEnabled(row)">
              {{ row.enabled === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button type="danger" link size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">
        患者端仅展示「已启用 + 处理完成 + 正文非空」的知识；管理员停用或删除后患者端立即不可见。处理状态统一为待处理 / 处理中 / 处理完成 / 处理失败，处理状态与失败原因仅在管理端展示；本模块不接入向量库或大模型。
      </div>
    </div>

    <el-dialog v-model="editVisible" :title="isEdit ? '编辑知识文档' : '新增知识文档'" width="760px" top="5vh" :close-on-click-modal="false">
      <el-form label-position="top">
        <div class="form-grid">
          <el-form-item label="文档标题 *" class="span-2">
            <el-input v-model="form.title" maxlength="200" placeholder="请输入文档标题" />
          </el-form-item>
          <el-form-item label="知识分类 *">
            <el-select v-model="form.category" placeholder="请选择知识分类" style="width:100%">
              <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
            </el-select>
          </el-form-item>
          <el-form-item label="处理状态 *">
            <el-select v-model="form.processStatus" placeholder="请选择处理状态" style="width:100%">
              <el-option v-for="o in processStatusOptions" :key="o.code" :label="o.name" :value="o.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="适用部位">
            <el-select v-model="form.bodyPart" placeholder="通用（不限部位）" clearable style="width:100%">
              <el-option v-for="o in bodyPartOptions" :key="o.code" :label="o.name" :value="o.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="康复阶段">
            <el-select v-model="form.rehabStage" placeholder="通用（不限阶段）" clearable style="width:100%">
              <el-option v-for="o in rehabStageOptions" :key="o.code" :label="o.name" :value="o.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="损伤类型">
            <el-input v-model="form.injuryType" maxlength="100" placeholder="如：前交叉韧带重建、踝关节扭伤" />
          </el-form-item>
          <el-form-item label="标签">
            <el-input v-model="form.tags" maxlength="500" placeholder="多个标签用逗号分隔，如：膝关节,术后早期,消肿" />
          </el-form-item>
          <el-form-item label="文档描述（适用情况摘要）" class="span-2">
            <el-input v-model="form.description" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="展示在知识列表与详情页「适用情况」中" />
          </el-form-item>
          <el-form-item label="知识正文" class="span-2">
            <el-input v-model="form.content" type="textarea" :rows="8" maxlength="100000" show-word-limit placeholder="请输入知识正文；处理状态为「处理完成」时正文必填" />
          </el-form-item>
          <el-form-item label="来源" class="span-2">
            <el-input v-model="form.source" maxlength="200" placeholder="知识来源，如指南、教材或机构资料" />
          </el-form-item>
          <el-form-item label="禁忌与注意事项" class="span-2">
            <el-input v-model="form.contraindications" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="填写训练禁忌、需要暂停训练或及时就医的情况" />
          </el-form-item>
          <el-form-item v-if="form.processStatus === 'failed'" label="失败原因（仅管理员可见）" class="span-2">
            <el-input v-model="form.failureReason" maxlength="500" placeholder="请填写处理失败原因" />
          </el-form-item>
          <el-form-item label="文件地址（选填）" class="span-2">
            <el-input v-model="form.fileUrl" maxlength="255" placeholder="文档文件链接，选填" />
          </el-form-item>
          <el-form-item label="启用状态" class="span-2">
            <el-switch v-model="form.enabledBool" :disabled="!formCanEnable" active-text="启用" inactive-text="停用" />
            <div class="field-note">仅处理状态为「处理完成」且正文非空时可启用；停用后患者端立即不可见。</div>
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">{{ isEdit ? '保存修改' : '确认新增' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, computed, watch, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminKnowledge,
  getAdminKnowledgeOptions,
  getAdminKnowledgeCategories,
  createAdminKnowledge,
  updateAdminKnowledge,
  setAdminKnowledgeEnabled,
  deleteAdminKnowledge
} from '../../api/admin'
import { fmtDateTime } from '../../utils/format'

const DEFAULT_STATUS_OPTIONS = [
  { code: 'pending', name: '待处理' },
  { code: 'processing', name: '处理中' },
  { code: 'success', name: '处理完成' },
  { code: 'failed', name: '处理失败' }
]

const loading = ref(true)
const keyword = ref('')
const category = ref('')
const bodyPart = ref('')
const rehabStage = ref('')
const processStatus = ref('')
const list = ref([])
const categories = ref([])
const bodyPartOptions = ref([])
const rehabStageOptions = ref([])
const processStatusOptions = ref(DEFAULT_STATUS_OPTIONS)
const busyId = ref(null)

const editVisible = ref(false)
const isEdit = ref(false)
const editingId = ref(null)
const saving = ref(false)
const form = reactive({
  title: '',
  category: '',
  bodyPart: '',
  injuryType: '',
  rehabStage: '',
  tags: '',
  description: '',
  content: '',
  source: '',
  contraindications: '',
  fileUrl: '',
  processStatus: 'pending',
  failureReason: '',
  enabledBool: false
})

const formCanEnable = computed(() =>
  form.processStatus === 'success' && !!String(form.content || '').trim()
)

watch(() => [form.processStatus, form.content], () => {
  if (!formCanEnable.value) form.enabledBool = false
})

function processText(s) {
  const found = processStatusOptions.value.find(o => o.code === s)
  if (found) return found.name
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

function canEnableRow(row) {
  return row.processStatus === 'success' && !!String(row.content || '').trim()
}

async function load() {
  loading.value = true
  try {
    const params = {}
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (category.value) params.category = category.value
    if (bodyPart.value) params.bodyPart = bodyPart.value
    if (rehabStage.value) params.rehabStage = rehabStage.value
    if (processStatus.value) params.processStatus = processStatus.value
    list.value = (await getAdminKnowledge(params)) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    title: '',
    category: categories.value[0] || '',
    bodyPart: '',
    injuryType: '',
    rehabStage: '',
    tags: '',
    description: '',
    content: '',
    source: '',
    contraindications: '',
    fileUrl: '',
    processStatus: 'pending',
    failureReason: '',
    enabledBool: false
  })
}

function openCreate() {
  isEdit.value = false
  editingId.value = null
  resetForm()
  editVisible.value = true
}

function openEdit(row) {
  isEdit.value = true
  editingId.value = row.id
  Object.assign(form, {
    title: row.title || '',
    category: row.category || '',
    bodyPart: row.bodyPart || '',
    injuryType: row.injuryType || '',
    rehabStage: row.rehabStage || '',
    tags: Array.isArray(row.tags) ? row.tags.join(',') : (row.tags || ''),
    description: row.description || '',
    content: row.content || '',
    source: row.source || '',
    contraindications: row.contraindications || '',
    fileUrl: row.fileUrl || '',
    processStatus: row.processStatus || 'pending',
    failureReason: row.failureReason || '',
    enabledBool: row.enabled === 1
  })
  editVisible.value = true
}

async function submit() {
  const title = form.title.trim()
  if (!title) return ElMessage.warning('请输入文档标题')
  if (title.length > 200) return ElMessage.warning('标题不能超过200字')
  if (!form.category) return ElMessage.warning('请选择知识分类')
  if (!form.processStatus) return ElMessage.warning('请选择处理状态')
  if (form.processStatus === 'success' && !form.content.trim()) {
    return ElMessage.warning('处理状态为「处理完成」时必须填写知识正文')
  }
  if (form.enabledBool && !formCanEnable.value) {
    return ElMessage.warning('仅处理状态为「处理完成」且正文非空时可启用')
  }
  saving.value = true
  try {
    const payload = {
      title,
      category: form.category,
      bodyPart: form.bodyPart || null,
      injuryType: form.injuryType.trim() || null,
      rehabStage: form.rehabStage || null,
      tags: form.tags.trim() || null,
      description: form.description.trim() || null,
      content: form.content.trim() || null,
      source: form.source.trim() || null,
      contraindications: form.contraindications.trim() || null,
      fileUrl: form.fileUrl.trim() || null,
      processStatus: form.processStatus,
      failureReason: form.processStatus === 'failed' ? (form.failureReason.trim() || null) : null,
      enabled: form.enabledBool ? 1 : 0
    }
    if (isEdit.value) {
      await updateAdminKnowledge(editingId.value, payload)
      ElMessage.success('知识文档已更新')
    } else {
      await createAdminKnowledge(payload)
      ElMessage.success('知识文档已新增')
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
  if (next === 1 && !canEnableRow(row)) {
    return ElMessage.warning('仅处理状态为「处理完成」且正文非空的知识文档可以启用')
  }
  if (next === 0) {
    try {
      await ElMessageBox.confirm(`停用《${row.title}》后，患者端将立即不可见，确认停用吗？`, '停用知识文档', {
        type: 'warning', confirmButtonText: '确认停用', cancelButtonText: '取消'
      })
    } catch (e) {
      return
    }
  }
  busyId.value = row.id
  try {
    await setAdminKnowledgeEnabled(row.id, next)
    ElMessage.success(next === 1 ? '知识文档已启用' : '知识文档已停用，患者端将立即不可见')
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
    const options = await getAdminKnowledgeOptions()
    categories.value = options?.categories || []
    bodyPartOptions.value = options?.bodyPartOptions || []
    rehabStageOptions.value = options?.rehabStageOptions || []
    processStatusOptions.value = (options?.processStatusOptions && options.processStatusOptions.length)
      ? options.processStatusOptions
      : DEFAULT_STATUS_OPTIONS
  } catch (e) {
    try {
      categories.value = (await getAdminKnowledgeCategories()) || []
    } catch (e2) { /* 忽略 */ }
  }
  load()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 16px; }
.form-grid .span-2 { grid-column: span 2; }
.field-note { width: 100%; margin-top: 6px; font-size: 12px; line-height: 1.6; color: #909399; }
@media (max-width: 600px) {
  .form-grid { grid-template-columns: 1fr; }
  .form-grid .span-2 { grid-column: span 1; }
}
</style>
