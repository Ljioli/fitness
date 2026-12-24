import request from '../utils/request'

// ---------- 首页 ----------
export const getPatientHome = () => request.get('/patient/home')

// ---------- 个人资料 ----------
export const getPatientProfile = () => request.get('/patient/profile')
export const updatePatientProfile = data => request.put('/patient/profile', data)
export const updatePatientRehabProfile = data => request.put('/patient/profile/rehab', data)

// ---------- 康复师 ----------
export const getTherapists = params => request.get('/patient/therapists', { params })
export const getTherapistSpecialties = () => request.get('/patient/therapists/specialties')
export const getTherapistDetail = id => request.get(`/patient/therapists/${id}`)

// ---------- 风险提示（模块4） ----------
// [冗余清理 2026-12-22] 前端无调用（首页风险走 /patient/home 的 riskAlerts），已注释保留：
// export const getPatientRiskAlerts = () => request.get('/patient/risk-alerts')
export const getRiskHelpDraft = id => request.get(`/patient/risk-alerts/${id}/help-draft`)

// ---------- 求助申请（模块6：求助详情为唯一主入口） ----------
export const getPatientRequests = params => request.get('/patient/requests', { params })
export const getPatientRequestDetail = id => request.get(`/patient/requests/${id}`)
export const createHelpRequest = data => request.post('/patient/requests', data)
export const updatePatientRequestAuthorizations = (id, authTypes) =>
  request.put(`/patient/requests/${id}/authorizations`, { authTypes })
export const withdrawHelpRequest = id => request.delete(`/patient/requests/${id}`)

// ---------- 康复记录 ----------
export const getPatientRecords = params => request.get('/patient/records', { params })
export const getPatientRecordOptions = () => request.get('/patient/records/options')
export const submitCheckin = data => request.post('/patient/records/checkin', data)
// [冗余清理 2026-12-22] 前端无调用（记录页只用今日打卡/单独不适），已注释保留：
// export const addExerciseRecord = data => request.post('/patient/records/exercise', data)
export const addDiscomfortRecord = data => request.post('/patient/records/discomfort', data)
export const updateExerciseRecord = (id, data) => request.put(`/patient/records/exercise/${id}`, data)
export const updateDiscomfortRecord = (id, data) => request.put(`/patient/records/discomfort/${id}`, data)
export const deleteExerciseRecord = id => request.delete(`/patient/records/exercise/${id}`)
export const deleteDiscomfortRecord = id => request.delete(`/patient/records/discomfort/${id}`)

// ---------- 阶段总结（模块5） ----------
export const getPatientSummaries = params => request.get('/patient/summaries', { params })
export const getPatientSummaryDetail = id => request.get(`/patient/summaries/${id}`)
export const generatePatientSummary = periodDays =>
  request.post('/patient/summaries/generate', { periodDays })

// ---------- 康复师指导建议 ----------
// [冗余清理 2026-12-22] 前端无调用（模块5总结已内嵌指导建议），已注释保留：
// export const getPatientGuidances = () => request.get('/patient/guidances')

// ---------- 康复知识库（模块7：内容与元数据） ----------
export const getKnowledgeList = params => request.get('/patient/knowledge', { params })
export const getKnowledgeFilters = () => request.get('/patient/knowledge/filters')
export const getKnowledgeCategories = () => request.get('/patient/knowledge/categories')
export const getKnowledgeDetail = id => request.get(`/patient/knowledge/${id}`)

// ---------- 在线沟通 ----------
export const getPatientChatUnread = () => request.get('/patient/chat/unread')
export const getPatientChatSessions = () => request.get('/patient/chat/sessions')
export const getPatientChatMessages = requestId => request.get(`/patient/chat/sessions/${requestId}/messages`)
export const sendPatientChatMessage = (requestId, content) =>
  request.post(`/patient/chat/sessions/${requestId}/messages`, { content })
