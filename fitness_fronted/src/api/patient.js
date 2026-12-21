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
export const getPatientRiskAlerts = () => request.get('/patient/risk-alerts')
export const getRiskHelpDraft = id => request.get(`/patient/risk-alerts/${id}/help-draft`)

// ---------- 求助申请 ----------
export const getPatientRequests = () => request.get('/patient/requests')
export const createHelpRequest = data => request.post('/patient/requests', data)
export const withdrawHelpRequest = id => request.delete(`/patient/requests/${id}`)

// ---------- 康复记录 ----------
export const getPatientRecords = params => request.get('/patient/records', { params })
export const getPatientRecordOptions = () => request.get('/patient/records/options')
export const submitCheckin = data => request.post('/patient/records/checkin', data)
export const addExerciseRecord = data => request.post('/patient/records/exercise', data)
export const addDiscomfortRecord = data => request.post('/patient/records/discomfort', data)
export const updateExerciseRecord = (id, data) => request.put(`/patient/records/exercise/${id}`, data)
export const updateDiscomfortRecord = (id, data) => request.put(`/patient/records/discomfort/${id}`, data)
export const deleteExerciseRecord = id => request.delete(`/patient/records/exercise/${id}`)
export const deleteDiscomfortRecord = id => request.delete(`/patient/records/discomfort/${id}`)

// ---------- 阶段总结 ----------
export const getPatientSummaries = () => request.get('/patient/summaries')
export const generatePatientSummary = () => request.post('/patient/summaries/generate')

// ---------- 康复师指导建议 ----------
export const getPatientGuidances = () => request.get('/patient/guidances')

// ---------- 康复知识库 ----------
export const getKnowledgeList = params => request.get('/patient/knowledge', { params })
export const getKnowledgeCategories = () => request.get('/patient/knowledge/categories')
export const getKnowledgeDetail = id => request.get(`/patient/knowledge/${id}`)

// ---------- 在线沟通 ----------
export const getPatientChatSessions = () => request.get('/patient/chat/sessions')
export const getPatientChatMessages = requestId => request.get(`/patient/chat/sessions/${requestId}/messages`)
export const sendPatientChatMessage = (requestId, content) =>
  request.post(`/patient/chat/sessions/${requestId}/messages`, { content })
