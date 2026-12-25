<template>
  <div>
    <div class="page-title">字典管理</div>
    <div class="page-card">
      <div class="toolbar">
        <el-select v-model="dictType" placeholder="全部字典类型" clearable style="width:190px" @change="load">
          <el-option v-for="t in types" :key="t.type" :label="`${t.label}（${t.type}）`" :value="t.type" />
        </el-select>
        <el-input v-model="keyword" placeholder="搜索类型、编码或名称" clearable style="width:220px" @keyup.enter="load" @clear="load" />
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="resetFilter">重置</el-button>
        <el-button type="success" @click="openCreate">+ 新增字典项</el-button>
        <span class="toolbar-tip">当前 {{ list.length }} 项 · 共 {{ types.length }} 类</span>
      </div>
      <el-table v-loading="loading" :data="list" border stripe style="width:100%" empty-text="暂无字典项">
        <el-table-column prop="id" label="ID" width="64" />
        <el-table-column label="字典类型" width="170">
          <template #default="{ row }">
            <div>{{ row.dictTypeText }}</div>
            <div class="cell-sub">{{ row.dictType }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="dictCode" label="字典编码" width="140" />
        <el-table-column prop="dictName" label="字典名称" min-width="170" />
        <el-table-column prop="sort" label="排序" width="76" />
        <el-table-column label="状态" width="86">
          <template #default="{ row }">
            <el-tag size="small" :type="row.enabled === 1 ? 'success' : 'info'">{{ row.enabled === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="openEdit(row)">编辑</el-button>
            <el-button
              :type="row.enabled === 1 ? 'danger' : 'success'"
              link size="small"
              :loading="busyId === row.id"
              @click="toggleEnabled(row)"
            >{{ row.enabled === 1 ? '停用' : '启用' }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">
        字典用于系统下拉选项与分类展示：同一字典类型下编码唯一，创建后类型与编码不可修改，避免历史记录失去对应关系；停用后历史数据保留，仅不再作为新选项展示。本页不提供物理删除，新增、编辑、启停操作均写入操作日志。
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑字典项' : '新增字典项'" width="480px">
      <el-form label-position="top">
        <el-form-item label="字典类型 *">
          <el-select
            v-model="form.dictType"
            filterable
            allow-create
            default-first-option
            :disabled="!!editingId"
            placeholder="选择已有类型，或输入新的类型编码"
            style="width:100%"
          >
            <el-option v-for="t in types" :key="t.type" :label="`${t.label}（${t.type}）`" :value="t.type" />
          </el-select>
        </el-form-item>
        <el-form-item label="字典编码 *">
          <el-input v-model="form.dictCode" :disabled="!!editingId" maxlength="50" placeholder="仅支持字母、数字和下划线，如 knee" />
        </el-form-item>
        <el-form-item label="字典名称 *">
          <el-input v-model="form.dictName" maxlength="100" placeholder="展示名称，如 膝关节" />
        </el-form-item>
        <el-form-item label="排序（数字越小越靠前）">
          <el-input-number v-model="form.sort" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="启用状态">
          <el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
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
  getAdminDictTypes, getAdminDicts, createAdminDict, updateAdminDict, setAdminDictEnabled
} from '../../api/admin'

const loading = ref(true)
const busyId = ref(null)
const dictType = ref('')
const keyword = ref('')
const types = ref([])
const list = ref([])
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const form = reactive({ dictType: '', dictCode: '', dictName: '', sort: 0, enabled: 1 })

async function loadTypes() {
  try {
    types.value = (await getAdminDictTypes()) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function load() {
  loading.value = true
  try {
    const params = {}
    if (dictType.value) params.dictType = dictType.value
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    list.value = (await getAdminDicts(params)) || []
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function resetFilter() {
  dictType.value = ''
  keyword.value = ''
  load()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { dictType: dictType.value || '', dictCode: '', dictName: '', sort: 0, enabled: 1 })
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    dictType: row.dictType,
    dictCode: row.dictCode,
    dictName: row.dictName,
    sort: row.sort ?? 0,
    enabled: row.enabled ?? 1
  })
  dialogVisible.value = true
}

async function submit() {
  const dictTypeVal = (form.dictType || '').trim()
  const dictCodeVal = (form.dictCode || '').trim()
  const dictNameVal = (form.dictName || '').trim()
  if (!editingId.value && !dictTypeVal) return ElMessage.warning('请选择或输入字典类型')
  if (!editingId.value && !/^[A-Za-z0-9_]+$/.test(dictCodeVal)) return ElMessage.warning('字典编码仅支持字母、数字和下划线')
  if (!dictNameVal) return ElMessage.warning('请输入字典名称')
  saving.value = true
  try {
    if (editingId.value) {
      await updateAdminDict(editingId.value, {
        dictName: dictNameVal,
        sort: form.sort,
        enabled: form.enabled
      })
      ElMessage.success('字典项已保存')
    } else {
      await createAdminDict({
        dictType: dictTypeVal,
        dictCode: dictCodeVal,
        dictName: dictNameVal,
        sort: form.sort,
        enabled: form.enabled
      })
      ElMessage.success('字典项已新增')
    }
    dialogVisible.value = false
    await Promise.all([loadTypes(), load()])
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function toggleEnabled(row) {
  const next = row.enabled === 1 ? 0 : 1
  const action = next === 1 ? '启用' : '停用'
  try {
    await ElMessageBox.confirm(
      `确认${action}字典项「${row.dictName}（${row.dictCode}）」吗？停用后历史数据保留，但新增选择时不再展示该项。`,
      action + '字典项', { type: 'warning', confirmButtonText: '确认' + action, cancelButtonText: '取消' }
    )
  } catch (e) { return }
  busyId.value = row.id
  try {
    await setAdminDictEnabled(row.id, next)
    ElMessage.success(next === 1 ? '字典项已启用' : '字典项已停用')
    await Promise.all([loadTypes(), load()])
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busyId.value = null
  }
}

onMounted(async () => {
  await loadTypes()
  await load()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.toolbar-tip { font-size: 12px; color: var(--text-3); }
.cell-sub { margin-top: 2px; font-size: 11px; color: var(--text-3); }
</style>
