<template>
  <div>
    <div class="page-title">我的患者</div>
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
        <el-table-column prop="patientName" label="患者" width="96" />
        <el-table-column label="类型 / 紧急程度" width="126">
          <template #default="{ row }">
            <div>{{ row.requestTypeText || '其他' }}</div>
            <span class="urgency-tag" :class="row.urgency">{{ row.urgencyText || '普通' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="求助描述" min-width="160" show-overflow-tooltip />
        <el-table-column prop="authScope" label="当前授权范围" width="180" show-overflow-tooltip />
        <el-table-column label="康复档案摘要" width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ row.rehabSummary || '患者未完善档案' }}</template>
        </el-table-column>
        <el-table-column label="最新指导" width="116">
          <template #default="{ row }">
            <span v-if="row.guidance">第 {{ row.guidanceVersion || 1 }} 版 · 已更新</span>
            <span v-else class="muted-text">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="statusText" label="服务状态" width="86" />
        <el-table-column label="受理时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.acceptedAt) }}</template>
        </el-table-column>
        <el-table-column label="完成时间" width="150">
          <template #default="{ row }">{{ fmtDateTime(row.completedAt) || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="openData(row)">查看详情</el-button>
            <el-button type="primary" link size="small" @click="openGuidance(row)">
              {{ row.status === 'serving' ? (row.guidance ? '更新建议' : '指导建议') : '查看建议' }}
            </el-button>
            <template v-if="row.status === 'serving'">
              <el-button link size="small" @click="$router.push({ path: '/therapist/chat', query: { requestId: row.id } })">沟通</el-button>
              <el-button type="warning" link size="small" :loading="busy === row.id" @click="complete(row)">完成</el-button>
            </template>
            <el-button v-else link size="small" @click="$router.push({ path: '/therapist/chat', query: { requestId: row.id } })">查看记录</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="demo-tip">
        “我的患者”整合服务中与已完成患者（原“服务记录”已合并至此），已完成患者仍可回看历史指导、沟通记录与授权数据。访问权限绑定具体申请，不因曾建立服务关系而继承其他申请的授权；授权范围包含提交前 30 天及服务期间持续更新数据，患者撤销后立即失效；服务完成后数据窗口与聊天冻结为只读，默认不能查看完成后新增的数据。
      </div>
    </div>

    <el-dialog v-model="guidanceVisible" :title="guidanceReadonly ? '康复师指导建议（历史版本）' : '填写康复指导建议（保存为新版本）'" width="560px">
      <p class="dlg-tip">
        患者：{{ currentRow?.patientName }} · 申请 #{{ currentRow?.id }}
        <template v-if="!guidanceReadonly"> · 保存后生成第 {{ nextGuidanceVersion }} 版，患者端“阶段总结”与“求助详情”可查看</template>
      </p>
      <el-input v-model="guidanceText" type="textarea" :rows="6" maxlength="2000" show-word-limit
        :disabled="guidanceReadonly" placeholder="请填写康复指导建议，如训练频次、动作要点、注意事项等" />
      <div v-if="guidanceVersions.length" class="version-list">
        <div class="version-list-title">历史版本（共 {{ guidanceVersions.length }} 个）</div>
        <div v-for="g in guidanceVersions" :key="g.id" class="version-item">
          <div class="version-head">
            <strong>第 {{ g.versionNo }} 版</strong>
            <span>{{ fmtDateTime(g.updatedAt || g.createdAt) }}</span>
          </div>
          <p>{{ g.content }}</p>
        </div>
      </div>
      <template #footer>
        <el-button @click="guidanceVisible = false">{{ guidanceReadonly ? '关闭' : '取消' }}</el-button>
        <el-button v-if="!guidanceReadonly" type="primary" :loading="savingGuidance" @click="saveGuidance">保存为新版本</el-button>
      </template>
    </el-dialog>

    <PatientDataDrawer v-model="dataVisible" :request-id="dataRequestId" />
  </div>
</template>

<script setup>
import { computed, ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getTherapistPatients, getTherapistRequestDetail, completeTherapistRequest, saveTherapistGuidance
} from '../../api/therapist'
import { fmtDateTime } from '../../utils/format'
import PatientDataDrawer from '../../components/PatientDataDrawer.vue'

const route = useRoute()
const loading = ref(true)
function statusFromQuery() {
  const raw = Array.isArray(route.query.status) ? route.query.status[0] : route.query.status
  return ['serving', 'completed', 'all'].includes(raw) ? raw : 'serving'
}
const status = ref(statusFromQuery())
const list = ref([])
const busy = ref(null)
const currentRow = ref(null)
const dataVisible = ref(false)
const dataRequestId = ref(null)
const guidanceVisible = ref(false)
const guidanceReadonly = ref(false)
const guidanceVersions = ref([])
const guidanceText = ref('')
const savingGuidance = ref(false)
const nextGuidanceVersion = computed(() => {
  const max = guidanceVersions.value.reduce((m, g) => Math.max(m, Number(g.versionNo) || 0), 0)
  return max + 1
})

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

async function openGuidance(row) {
  currentRow.value = row
  guidanceReadonly.value = row.status !== 'serving'
  guidanceText.value = row.guidance || ''
  guidanceVersions.value = []
  guidanceVisible.value = true
  try {
    const d = await getTherapistRequestDetail(row.id)
    guidanceVersions.value = d?.guidanceVersions || []
    if (d?.latestGuidance?.content && !guidanceText.value) {
      guidanceText.value = d.latestGuidance.content
    }
  } catch (e) {
    // 详情读取失败时至少保留列表中的最新建议
  }
}

async function saveGuidance() {
  if (!guidanceText.value.trim()) return ElMessage.warning('请填写指导建议内容')
  if (guidanceText.value.trim().length > 2000) return ElMessage.warning('指导建议不能超过2000字')
  savingGuidance.value = true
  try {
    await saveTherapistGuidance(currentRow.value.id, guidanceText.value.trim())
    ElMessage.success('指导建议已保存为新版本，患者端可查看最新建议与历史版本')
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
      `确认将患者「${row.patientName}」的服务标记为已完成吗？完成后聊天会话将转为只读，无法继续发送消息或修改指导建议，康复师默认不能查看完成后新增的数据。`,
      '完成服务', { type: 'warning', confirmButtonText: '确认完成', cancelButtonText: '取消' }
    )
  } catch (e) { return }
  busy.value = row.id
  try {
    await completeTherapistRequest(row.id)
    ElMessage.success('服务已完成，会话与指导建议已转为只读')
    await load()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    busy.value = null
  }
}

watch(() => route.query.status, () => {
  const next = statusFromQuery()
  if (next !== status.value) {
    status.value = next
    load()
  }
})

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.dlg-tip { font-size: 12.5px; color: var(--text-2); line-height: 1.7; margin-bottom: 12px; }
.urgency-tag { display: inline-block; margin-top: 2px; padding: 0 6px; font-size: 11px; line-height: 1.6; border: 1px solid var(--line); border-radius: 3px; color: var(--text-2); background: #f7f9f8; }
.urgency-tag.urgent { color: #a66a00; background: #fff7e6; border-color: #f0d39a; }
.urgency-tag.emergency { color: #a93226; background: #fbe4e0; border-color: #e9b3ac; }
.muted-text { font-size: 12px; color: var(--text-3); }
.version-list { margin-top: 12px; max-height: 220px; overflow-y: auto; border-top: 1px solid var(--line); padding-top: 10px; }
.version-list-title { font-size: 12px; font-weight: 600; color: var(--text-2); margin-bottom: 6px; }
.version-item { padding: 8px 10px; margin-bottom: 8px; background: #f8faf9; border: 1px solid var(--line); border-radius: 4px; }
.version-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; font-size: 12px; color: var(--text-2); }
.version-head strong { color: var(--g-dark); }
.version-item p { margin-top: 4px; font-size: 12px; line-height: 1.7; color: var(--text-2); white-space: pre-wrap; word-break: break-word; }
</style>
