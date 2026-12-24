import request from '../utils/request'

// ---------- 工作台 ----------
export const getAdminHome = () => request.get('/admin/home')

// ---------- 用户管理 ----------
export const getAdminUsers = params => request.get('/admin/users', { params })
export const updateAdminUserStatus = (id, enabled) => request.put(`/admin/users/${id}/status`, { enabled })
export const resetAdminUserPassword = (id, newPassword) =>
  request.post(`/admin/users/${id}/reset-password`, newPassword ? { newPassword } : {})

// ---------- 康复师账号 ----------
export const getAdminTherapists = params => request.get('/admin/therapists', { params })
export const createAdminTherapist = data => request.post('/admin/therapists', data)

// ---------- 注册审核 ----------
export const getAdminAudits = params => request.get('/admin/audits', { params })
export const approveAdminAudit = (id, remark) => request.post(`/admin/audits/${id}/approve`, { remark })
export const rejectAdminAudit = (id, remark) => request.post(`/admin/audits/${id}/reject`, { remark })

// ---------- 求助业务 ----------
export const getAdminRequests = status =>
  request.get('/admin/requests', { params: status ? { status } : {} })

// ---------- 知识管理（模块7：正文与元数据） ----------
export const getAdminKnowledge = params => request.get('/admin/knowledge', { params })
export const getAdminKnowledgeOptions = () => request.get('/admin/knowledge/options')
export const getAdminKnowledgeCategories = () => request.get('/admin/knowledge/categories')
export const createAdminKnowledge = data => request.post('/admin/knowledge', data)
export const updateAdminKnowledge = (id, data) => request.put(`/admin/knowledge/${id}`, data)
export const setAdminKnowledgeEnabled = (id, enabled) =>
  request.put(`/admin/knowledge/${id}/enabled`, { enabled })
export const deleteAdminKnowledge = id => request.delete(`/admin/knowledge/${id}`)

// ---------- AI 服务（占位） ----------
export const getAdminAiOps = () => request.get('/admin/aiops')

// ---------- 操作日志 ----------
// [冗余清理 2026-12-22] 前端无调用（管理员端暂无日志页），已注释保留：
// export const getAdminLogs = () => request.get('/admin/logs')
