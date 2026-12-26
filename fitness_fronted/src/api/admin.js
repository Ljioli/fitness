import request from '../utils/request'

// ---------- 工作台 ----------
export const getAdminHome = () => request.get('/admin/home')

// ---------- 用户管理（患者 / 管理员） ----------
export const getAdminUsers = params => request.get('/admin/users', { params })
export const updateAdminUserStatus = (id, enabled) => request.put(`/admin/users/${id}/status`, { enabled })
export const resetAdminUserPassword = (id, newPassword) =>
  request.post(`/admin/users/${id}/reset-password`, newPassword ? { newPassword } : {})

// ---------- 康复师管理（账号 + 注册审核合并） ----------
export const getAdminTherapists = params => request.get('/admin/therapists', { params })
export const getAdminTherapistSummary = () => request.get('/admin/therapists/summary')
export const createAdminTherapist = data => request.post('/admin/therapists', data)
export const getAdminTherapistDetail = id => request.get(`/admin/therapists/${id}`)
export const updateAdminTherapist = (id, data) => request.put(`/admin/therapists/${id}`, data)
export const approveAdminAudit = (id, remark) => request.post(`/admin/audits/${id}/approve`, { remark })
export const rejectAdminAudit = (id, remark) => request.post(`/admin/audits/${id}/reject`, { remark })
// 证件文件（需登录，仅管理员与本人可读；返回 Blob）
export const getCredentialFile = id => request.get(`/credentials/${id}/file`, { responseType: 'blob' })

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

// ---------- 字典管理 ----------
export const getAdminDictTypes = () => request.get('/admin/dicts/types')
export const getAdminDicts = params => request.get('/admin/dicts', { params })
export const createAdminDict = data => request.post('/admin/dicts', data)
export const updateAdminDict = (id, data) => request.put(`/admin/dicts/${id}`, data)
export const setAdminDictEnabled = (id, enabled) => request.put(`/admin/dicts/${id}/enabled`, { enabled })

// ---------- 公告管理 ----------
export const getAdminNotices = params => request.get('/admin/notices', { params })
export const createAdminNotice = data => request.post('/admin/notices', data)
export const updateAdminNotice = (id, data) => request.put(`/admin/notices/${id}`, data)
export const setAdminNoticeEnabled = (id, enabled) => request.put(`/admin/notices/${id}/enabled`, { enabled })
export const deleteAdminNotice = id => request.delete(`/admin/notices/${id}`)

// ---------- 操作日志（只读） ----------
export const getAdminLogs = params => request.get('/admin/logs', { params })
export const getAdminLogOperations = () => request.get('/admin/logs/operations')
