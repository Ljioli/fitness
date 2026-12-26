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

      <el-table v-loading="loading" :data="list" border stripe style="width:100%" :empty-text="emptyText" row-class-name="clickable-row" @row-click="openDetail">
        <el-table-column label="照片与姓名" min-width="140">
          <template #default="{ row }">
            <div class="person-cell">
              <img v-if="row.avatarUrl" :src="row.avatarUrl" class="person-avatar" alt="康复师照片" />
              <span v-else class="person-avatar fallback">{{ (row.realName || '康').slice(0, 1) }}</span>
              <div class="person-meta">
                <strong>{{ row.realName || '—' }}</strong>
                <small>{{ row.username }}</small>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="职称与机构" min-width="150">
          <template #default="{ row }">
            <div class="cell-main">{{ row.title || '—' }}</div>
            <small class="muted">{{ row.institution || '—' }}</small>
          </template>
        </el-table-column>
        <el-table-column prop="specialty" label="擅长方向" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.specialty || '—' }}</template>
        </el-table-column>
        <el-table-column label="手机号" width="120">
          <template #default="{ row }">{{ row.phone || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="statusTagType(row.statusKey)">{{ row.statusKeyText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.submitAt) || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click.stop="openDetail(row)">查看详情</el-button>
            <el-button v-if="row.statusKey === 'pending'" type="warning" link size="small" @click.stop="openDetail(row)">审核</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">
        点击列表行或“查看详情”打开右侧详情抽屉，可查看执业信息、证件材料与审核信息，并编辑资料或执行与状态匹配的操作。待审核可“通过 / 驳回”（驳回原因必填）；已通过可停用；已停用可启用；重置密码仍走原操作。审核、编辑、停用/启用、重置密码均写入操作日志，不记录明文密码。
      </div>
    </div>

    <el-dialog v-model="rejectVisible" title="驳回注册申请" width="460px">
      <p class="dlg-tip">驳回康复师「{{ currentRow?.realName }}（{{ currentRow?.username }}）」的注册申请。驳回原因必填，将记录在档案中并展示给康复师（最多 500 字）。</p>
      <el-input v-model="remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="请输入驳回原因（必填）" />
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

    <el-drawer v-model="drawerVisible" :size="drawerSize" title="康复师详情" destroy-on-close @closed="onDrawerClosed">
      <div v-if="drawerLoading" class="drawer-state">
        <p class="state-title">正在加载康复师详情…</p>
      </div>
      <div v-else-if="drawerError" class="drawer-state error">
        <p class="state-title">详情加载失败</p>
        <p class="state-desc">{{ drawerError }}</p>
        <el-button type="primary" @click="retryDetail">重试</el-button>
      </div>
      <div v-else-if="detail" class="drawer-body">
        <aside class="profile-side">
          <img v-if="detail.avatarUrl" :src="detail.avatarUrl" class="profile-photo" alt="康复师照片" />
          <div v-else class="profile-photo fallback">{{ (displayName || '康').slice(0, 1) }}</div>
          <h3>{{ displayName || '—' }}</h3>
          <p class="profile-line">{{ displayTitle || '—' }}</p>
          <p class="profile-line muted">{{ displayInstitution || '—' }}</p>
          <el-tag :type="statusTagType(detail.statusKey)">{{ detail.statusKeyText }}</el-tag>
          <p class="profile-account">登录账号：{{ detail.username }}</p>
        </aside>

        <div class="detail-main">
          <section class="d-section">
            <h4>基本信息</h4>
            <div v-if="!editing" class="info-grid">
              <div><span>姓名</span><strong>{{ detail.realName || '—' }}</strong></div>
              <div><span>手机号</span><strong>{{ detail.phone || '—' }}</strong></div>
              <div><span>所在机构</span><strong>{{ detail.institution || '—' }}</strong></div>
              <div><span>登录账号</span><strong>{{ detail.username || '—' }}</strong></div>
              <div><span>账号来源</span><strong>{{ detail.sourceText || '—' }}</strong></div>
              <div><span>账号状态</span><strong>{{ detail.enabled === 1 ? '启用' : '停用' }}</strong></div>
            </div>
            <div v-else class="edit-grid">
              <div class="edit-row"><label>姓名 *</label><el-input v-model="editForm.realName" maxlength="50" placeholder="请输入姓名" /></div>
              <div class="edit-row"><label>手机号 *</label><el-input v-model="editForm.phone" maxlength="20" placeholder="请输入手机号" /></div>
              <div class="edit-row"><label>所在机构 *</label><el-input v-model="editForm.institution" maxlength="100" placeholder="请输入所在机构" /></div>
              <div class="edit-row"><label>职称 *</label><el-input v-model="editForm.title" maxlength="50" placeholder="请输入职称" /></div>
              <div class="edit-row"><label>登录账号</label><el-input :model-value="detail.username" disabled /></div>
            </div>
          </section>

          <section class="d-section">
            <h4>专业信息</h4>
            <div v-if="!editing" class="info-grid">
              <div><span>擅长方向</span><strong>{{ detail.specialty || '—' }}</strong></div>
              <div><span>从业年限</span><strong>{{ detail.yearsOfExperience == null ? '—' : detail.yearsOfExperience + ' 年' }}</strong></div>
              <div class="full"><span>个人简介</span><strong class="pre-line">{{ detail.introduction || '—' }}</strong></div>
            </div>
            <div v-else class="edit-grid">
              <div class="edit-row">
                <label>擅长方向 *</label>
                <el-select v-model="editForm.specialty" placeholder="请选择专业方向" style="width:100%">
                  <el-option v-for="s in specialties" :key="s" :label="s" :value="s" />
                </el-select>
              </div>
              <div class="edit-row">
                <label>从业年限 *</label>
                <el-input-number v-model="editForm.yearsOfExperience" :min="0" :max="80" :step="1" step-strictly controls-position="right" style="width:100%" />
              </div>
              <div class="edit-row full"><label>个人简介 *</label><el-input v-model="editForm.introduction" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="请输入个人简介" /></div>
            </div>
          </section>

          <section class="d-section">
            <h4>证件材料 <span class="muted">（{{ detail.credentials?.length || 0 }} 份）</span></h4>
            <div v-if="!detail.credentials || detail.credentials.length === 0" class="empty-cred">暂无证件材料</div>
            <div v-else class="cred-list">
              <div v-for="c in detail.credentials" :key="c.id" class="cred-card">
                <div class="cred-preview">
                  <template v-if="credFiles[String(c.id)]">
                    <div v-if="credFiles[String(c.id)].loading" class="cred-state">证件加载中…</div>
                    <div v-else-if="credFiles[String(c.id)].error" class="cred-state error">
                      <span>证件加载失败</span>
                      <small>{{ credFiles[String(c.id)].error }}</small>
                      <el-button type="primary" link size="small" @click="retryCredential(c)">重试</el-button>
                    </div>
                    <template v-else>
                      <el-image
                        v-if="!credFiles[String(c.id)].isPdf"
                        :src="credFiles[String(c.id)].url"
                        :preview-src-list="[credFiles[String(c.id)].url]"
                        fit="cover"
                        preview-teleported
                        class="cred-image"
                      />
                      <div v-else class="cred-pdf">
                        <span class="pdf-chip">PDF</span>
                        <el-button type="primary" link size="small" @click="openPdf(credFiles[String(c.id)].url)">打开 PDF</el-button>
                      </div>
                    </template>
                  </template>
                  <div v-else class="cred-state">等待加载…</div>
                </div>
                <div class="cred-info">
                  <template v-if="!editing">
                    <div class="cred-row"><span>类型</span><strong>{{ c.credentialType || '—' }}</strong></div>
                    <div class="cred-row"><span>编号</span><strong>{{ c.credentialNo || '—' }}</strong></div>
                    <div class="cred-row"><span>发证机构</span><strong>{{ c.issuer || '—' }}</strong></div>
                    <div class="cred-row"><span>有效期</span><strong>{{ c.validUntil || '未填写（长期有效）' }}</strong></div>
                  </template>
                  <template v-else-if="editCred(c.id)">
                    <div class="edit-row"><label>证件类型 *</label>
                      <el-select v-model="editCred(c.id).credentialType" filterable allow-create default-first-option size="small" placeholder="请选择或输入证件类型" style="width:100%">
                        <el-option v-for="t in CREDENTIAL_TYPES" :key="t" :label="t" :value="t" />
                      </el-select>
                    </div>
                    <div class="edit-row"><label>证件编号 *</label><el-input v-model="editCred(c.id).credentialNo" size="small" maxlength="100" /></div>
                    <div class="edit-row"><label>发证机构 *</label><el-input v-model="editCred(c.id).issuer" size="small" maxlength="100" /></div>
                    <div class="edit-row"><label>有效期（选填）</label><el-date-picker v-model="editCred(c.id).validUntil" type="date" value-format="YYYY-MM-DD" size="small" placeholder="长期有效可不填" style="width:100%" /></div>
                  </template>
                </div>
              </div>
            </div>
          </section>

          <section class="d-section">
            <h4>审核信息</h4>
            <div class="info-grid">
              <div><span>申请时间</span><strong>{{ fmtDateTime(detail.submitAt) || '—' }}</strong></div>
              <div><span>审核人</span><strong>{{ detail.auditorName || '—' }}</strong></div>
              <div><span>审核时间</span><strong>{{ fmtDateTime(detail.auditedAt) || '—' }}</strong></div>
              <div class="full"><span>驳回原因 / 审核意见</span><strong class="pre-line">{{ detail.auditRemark || '—' }}</strong></div>
            </div>
          </section>
        </div>
      </div>

      <template #footer>
        <div v-if="detail && !drawerLoading && !drawerError" class="drawer-footer">
          <template v-if="editing">
            <el-button :disabled="saving" @click="cancelEdit">取消编辑</el-button>
            <el-button type="primary" :loading="saving" @click="saveEdit">保存修改</el-button>
          </template>
          <template v-else>
            <el-button @click="startEdit">编辑资料</el-button>
            <div class="footer-actions">
              <template v-if="detail.statusKey === 'pending'">
                <el-button type="danger" plain @click="openReject(detail)">驳回</el-button>
                <el-button type="primary" :loading="busyId === detail.therapistId" @click="approve(detail)">通过</el-button>
              </template>
              <template v-else-if="detail.statusKey === 'approved'">
                <el-button type="danger" plain :loading="busyId === detail.userId" @click="toggleStatus(detail)">停用</el-button>
                <el-button type="primary" plain :loading="busyId === detail.userId" @click="resetPwd(detail)">重置密码</el-button>
              </template>
              <template v-else-if="detail.statusKey === 'disabled'">
                <el-button type="success" plain :loading="busyId === detail.userId" @click="toggleStatus(detail)">启用</el-button>
                <el-button type="primary" plain :loading="busyId === detail.userId" @click="resetPwd(detail)">重置密码</el-button>
              </template>
              <span v-else class="muted">该申请已驳回，无可用状态操作</span>
            </div>
          </template>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted, onUnmounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminTherapists, getAdminTherapistSummary, createAdminTherapist,
  getAdminTherapistDetail, updateAdminTherapist, getCredentialFile,
  approveAdminAudit, rejectAdminAudit, updateAdminUserStatus, resetAdminUserPassword
} from '../../api/admin'
import { getRegisterOptions } from '../../api/auth'
import { fmtDateTime } from '../../utils/format'

const CREDENTIAL_TYPES = ['医师资格证书', '医师执业证书', '康复治疗师资格证书', '职称证书', '毕业证书', '其他']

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

// ---------- 详情抽屉 ----------
const drawerVisible = ref(false)
const drawerSize = ref('720px')
const drawerLoading = ref(false)
const drawerError = ref('')
const detail = ref(null)
const detailId = ref(null)
const editing = ref(false)
const saving = ref(false)
const editForm = reactive({
  realName: '', phone: '', institution: '', title: '', specialty: '',
  yearsOfExperience: null, introduction: '', credentials: []
})
const credFiles = reactive({})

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
const displayName = computed(() => editing.value ? editForm.realName : (detail.value?.realName || ''))
const displayTitle = computed(() => editing.value ? editForm.title : (detail.value?.title || ''))
const displayInstitution = computed(() => editing.value ? editForm.institution : (detail.value?.institution || ''))

function statusTagType(key) {
  if (key === 'approved') return 'success'
  if (key === 'pending') return 'warning'
  if (key === 'disabled') return 'info'
  return 'danger'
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

async function ensureSpecialties() {
  if (specialties.value.length) return
  try {
    const opt = await getRegisterOptions()
    specialties.value = opt?.specialties || []
  } catch (e) { /* 忽略选项加载失败 */ }
}

function updateDrawerSize() {
  drawerSize.value = window.innerWidth <= 760 ? '100%' : '720px'
}

function revokeCredFiles() {
  Object.values(credFiles).forEach(f => { if (f.url) URL.revokeObjectURL(f.url) })
  Object.keys(credFiles).forEach(k => delete credFiles[k])
}

function isPdfCredential(cred) {
  if (cred?.contentType) return String(cred.contentType).includes('pdf')
  return /\.pdf$/i.test(cred?.originalName || '')
}

async function loadCredentialFile(cred, force = false) {
  if (!cred || cred.id == null) return
  const key = String(cred.id)
  const existing = credFiles[key]
  if (!force && existing && (existing.loading || existing.url)) return
  if (existing?.url) URL.revokeObjectURL(existing.url)
  credFiles[key] = { url: '', loading: true, error: '', isPdf: isPdfCredential(cred) }
  try {
    const blob = await getCredentialFile(cred.id)
    const url = URL.createObjectURL(blob)
    credFiles[key] = { url, loading: false, error: '', isPdf: isPdfCredential(cred) }
  } catch (e) {
    credFiles[key] = { url: '', loading: false, error: e?.message || '证件加载失败，请重试', isPdf: isPdfCredential(cred) }
  }
}

function retryCredential(cred) {
  loadCredentialFile(cred, true)
}

function openPdf(url) {
  if (!url) return
  const w = window.open(url, '_blank')
  if (w) w.opener = null
}

async function loadDetail(id, silent = false) {
  if (!id) return
  if (!silent) {
    drawerLoading.value = true
    drawerError.value = ''
  }
  try {
    const data = await getAdminTherapistDetail(id)
    detail.value = data
    drawerError.value = ''
    const ids = new Set((data.credentials || []).map(c => String(c.id)))
    Object.keys(credFiles).forEach(k => {
      if (!ids.has(k)) {
        if (credFiles[k].url) URL.revokeObjectURL(credFiles[k].url)
        delete credFiles[k]
      }
    })
    ;(data.credentials || []).forEach(c => loadCredentialFile(c))
  } catch (e) {
    detail.value = null
    drawerError.value = e?.message || '康复师详情加载失败，请重试'
  } finally {
    if (!silent) drawerLoading.value = false
  }
}

function retryDetail() {
  if (detailId.value) loadDetail(detailId.value)
}

function openDetail(row) {
  if (!row) return
  const id = row.therapistId ?? row.id
  if (!id) return
  if (detailId.value && detailId.value !== id) revokeCredFiles()
  detailId.value = id
  editing.value = false
  drawerVisible.value = true
  ensureSpecialties()
  loadDetail(id)
}

function onDrawerClosed() {
  revokeCredFiles()
  detail.value = null
  detailId.value = null
  drawerError.value = ''
  drawerLoading.value = false
  editing.value = false
  saving.value = false
}

function startEdit() {
  if (!detail.value) return
  editForm.realName = detail.value.realName || ''
  editForm.phone = detail.value.phone || ''
  editForm.institution = detail.value.institution || ''
  editForm.title = detail.value.title || ''
  editForm.specialty = detail.value.specialty || ''
  editForm.yearsOfExperience = detail.value.yearsOfExperience
  editForm.introduction = detail.value.introduction || ''
  editForm.credentials = (detail.value.credentials || []).map(c => ({
    id: c.id,
    credentialType: c.credentialType || '',
    credentialNo: c.credentialNo || '',
    issuer: c.issuer || '',
    validUntil: c.validUntil || ''
  }))
  editing.value = true
}

function cancelEdit() {
  editing.value = false
}

function editCred(id) {
  return editForm.credentials.find(c => c.id === id)
}

function validateEdit() {
  if (!editForm.realName.trim()) return '请输入姓名'
  if (!editForm.phone.trim()) return '请输入手机号'
  if (!editForm.institution.trim()) return '请输入所在机构'
  if (!editForm.title.trim()) return '请输入职称'
  if (!editForm.specialty) return '请选择擅长方向（专业方向）'
  const years = editForm.yearsOfExperience
  if (years === null || years === undefined || years === '' || !Number.isInteger(Number(years)) || Number(years) < 0 || Number(years) > 80) {
    return '从业年限需为0-80的整数'
  }
  if (!editForm.introduction.trim()) return '请输入个人简介'
  for (let i = 0; i < editForm.credentials.length; i++) {
    const c = editForm.credentials[i]
    const label = `第${i + 1}份证件材料`
    if (!c.credentialType) return `${label}请选择或填写证件类型`
    if (!c.credentialNo.trim()) return `${label}请填写证件编号`
    if (!c.issuer.trim()) return `${label}请填写发证机构`
  }
  return ''
}

async function saveEdit() {
  if (!detail.value) return
  const err = validateEdit()
  if (err) return ElMessage.warning(err)
  const id = detail.value.therapistId
  saving.value = true
  try {
    await updateAdminTherapist(id, {
      realName: editForm.realName.trim(),
      phone: editForm.phone.trim(),
      institution: editForm.institution.trim(),
      title: editForm.title.trim(),
      specialty: editForm.specialty,
      yearsOfExperience: Number(editForm.yearsOfExperience),
      introduction: editForm.introduction.trim(),
      credentials: editForm.credentials.map(c => ({
        id: c.id,
        credentialType: c.credentialType,
        credentialNo: c.credentialNo.trim(),
        issuer: c.issuer.trim(),
        validUntil: c.validUntil || null
      }))
    })
    ElMessage.success('康复师资料已保存')
    editing.value = false
    await Promise.all([load(), loadDetail(id, true)])
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function refreshAfterAction(therapistId) {
  await load()
  if (drawerVisible.value && detailId.value && (!therapistId || detailId.value === therapistId)) {
    await loadDetail(detailId.value, true)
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
  busyId.value = row.therapistId
  try {
    await approveAdminAudit(row.therapistId, value || null)
    ElMessage.success('已审核通过')
    await refreshAfterAction(row.therapistId)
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
  const text = remark.value.trim()
  if (!text) return ElMessage.warning('请填写驳回原因')
  rejecting.value = true
  try {
    await rejectAdminAudit(currentRow.value.therapistId, text)
    ElMessage.success('已驳回该注册申请')
    rejectVisible.value = false
    await refreshAfterAction(currentRow.value.therapistId)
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
    await refreshAfterAction(row.therapistId)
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
    await refreshAfterAction(row.therapistId)
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busyId.value = null
  }
}

async function openCreate() {
  Object.assign(form, { username: '', realName: '', password: '', specialty: '', title: '', phone: '', introduction: '' })
  createVisible.value = true
  await ensureSpecialties()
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
  updateDrawerSize()
  window.addEventListener('resize', updateDrawerSize)
  const target = routeStatus()
  if (target) status.value = target
  load()
})

onUnmounted(() => {
  window.removeEventListener('resize', updateDrawerSize)
  revokeCredFiles()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; flex-wrap: wrap; }
.muted { font-size: 12px; color: var(--text-3); }
.dlg-tip { font-size: 12.5px; color: var(--text-2); line-height: 1.7; margin-bottom: 12px; }
.status-tabs { margin-bottom: 10px; }
.status-tabs :deep(.el-tabs__content) { display: none; }
.tab-count { font-style: normal; margin-left: 2px; padding: 0 6px; border-radius: 8px; background: #eef2f8; color: var(--text-2); font-size: 11px; line-height: 16px; }
:deep(.clickable-row) { cursor: pointer; }
.person-cell { display: flex; align-items: center; gap: 10px; min-width: 0; }
.person-avatar { width: 38px; height: 38px; border-radius: 50%; object-fit: cover; flex-shrink: 0; border: 1px solid var(--line); }
.person-avatar.fallback { display: inline-flex; align-items: center; justify-content: center; background: var(--g-light); color: var(--g-dark); font-weight: 600; }
.person-meta { display: flex; flex-direction: column; min-width: 0; }
.person-meta strong { font-size: 13px; color: var(--text-1); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.person-meta small { font-size: 11.5px; color: var(--text-3); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.cell-main { font-size: 13px; color: var(--text-1); }

.drawer-state { min-height: 260px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 10px; text-align: center; padding: 30px 16px; }
.drawer-state.error .state-title { color: #c0392b; }
.state-title { font-size: 15px; font-weight: 600; color: var(--text-1); }
.state-desc { font-size: 12.5px; color: var(--text-2); max-width: 420px; line-height: 1.7; }
.drawer-body { display: flex; gap: 18px; align-items: flex-start; }
.profile-side { width: 170px; flex-shrink: 0; padding: 16px 12px; border: 1px solid var(--line); border-radius: 10px; background: #fafcfb; display: flex; flex-direction: column; align-items: center; text-align: center; gap: 6px; position: sticky; top: 0; }
.profile-photo { width: 96px; height: 96px; border-radius: 10px; object-fit: cover; border: 1px solid var(--line); background: #fff; }
.profile-photo.fallback { display: flex; align-items: center; justify-content: center; background: var(--g-light); color: var(--g-dark); font-size: 34px; font-weight: 600; }
.profile-side h3 { margin: 6px 0 0; font-size: 16px; color: var(--text-1); }
.profile-line { margin: 0; font-size: 12.5px; color: var(--text-2); line-height: 1.5; word-break: break-word; }
.profile-account { margin: 6px 0 0; font-size: 12px; color: var(--text-3); word-break: break-all; }
.detail-main { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 14px; }
.d-section { border: 1px solid var(--line); border-radius: 10px; padding: 12px 14px; background: #fff; }
.d-section h4 { margin: 0 0 10px; font-size: 13.5px; color: var(--text-1); }
.info-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px 14px; }
.info-grid > div { display: flex; flex-direction: column; gap: 3px; min-width: 0; }
.info-grid > div.full { grid-column: 1 / -1; }
.info-grid span { font-size: 11.5px; color: var(--text-3); }
.info-grid strong { font-size: 13px; color: var(--text-1); font-weight: 500; word-break: break-word; }
.pre-line { white-space: pre-line; line-height: 1.7; }
.edit-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px 14px; }
.edit-grid .full { grid-column: 1 / -1; }
.edit-row { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.edit-row label { font-size: 11.5px; color: var(--text-3); }
.empty-cred { font-size: 13px; color: var(--text-2); padding: 14px; text-align: center; background: #f7f9f8; border: 1px dashed var(--line); border-radius: 8px; }
.cred-list { display: flex; flex-direction: column; gap: 10px; }
.cred-card { display: flex; gap: 12px; padding: 10px; border: 1px solid var(--line); border-radius: 8px; background: #fafcfb; }
.cred-preview { width: 112px; flex-shrink: 0; min-height: 96px; display: flex; align-items: center; justify-content: center; }
.cred-image { width: 112px; height: 112px; border-radius: 6px; border: 1px solid var(--line); cursor: zoom-in; }
.cred-pdf { display: flex; flex-direction: column; align-items: center; gap: 6px; }
.pdf-chip { width: 56px; height: 56px; border-radius: 6px; background: #fdecec; color: #c0392b; display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: 13px; }
.cred-state { font-size: 12px; color: var(--text-3); text-align: center; display: flex; flex-direction: column; align-items: center; gap: 4px; line-height: 1.5; }
.cred-state.error { color: #c0392b; }
.cred-state small { color: var(--text-3); font-size: 11px; word-break: break-word; }
.cred-info { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 5px; }
.cred-row { display: flex; gap: 8px; font-size: 12.5px; line-height: 1.5; }
.cred-row span { width: 56px; flex-shrink: 0; color: var(--text-3); }
.cred-row strong { color: var(--text-1); font-weight: 500; word-break: break-word; }
.drawer-footer { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; }
.footer-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
@media (max-width: 760px) {
  .drawer-body { flex-direction: column; }
  .profile-side { width: 100%; position: static; flex-direction: row; flex-wrap: wrap; text-align: left; justify-content: flex-start; }
  .info-grid, .edit-grid { grid-template-columns: 1fr; }
}
</style>
