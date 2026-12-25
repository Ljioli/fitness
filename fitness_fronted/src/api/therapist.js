import request from '../utils/request'

// ---------- 工作台 ----------
export const getTherapistHome = () => request.get('/therapist/home')

// ---------- 求助处理 ----------
export const getTherapistRequests = params => {
  const query = typeof params === 'string' ? (params ? { status: params } : {}) : (params || {})
  return request.get('/therapist/requests', { params: query })
}
export const getTherapistRequestDetail = id => request.get(`/therapist/requests/${id}`)
export const acceptTherapistRequest = id => request.post(`/therapist/requests/${id}/accept`)
export const rejectTherapistRequest = (id, reason) => request.post(`/therapist/requests/${id}/reject`, { reason })
export const completeTherapistRequest = id => request.post(`/therapist/requests/${id}/complete`)
export const getTherapistPatientData = id => request.get(`/therapist/requests/${id}/data`)
export const saveTherapistGuidance = (id, content) => request.put(`/therapist/requests/${id}/guidance`, { content })

// ---------- 风险提醒（模块4） ----------
// [冗余清理 2026-12-22] 前端无调用（工作台风险走 /therapist/home 的 riskList），已注释保留：
// export const getTherapistRiskAlerts = status =>
//   request.get('/therapist/risk-alerts', { params: status ? { status } : {} })
// export const getTherapistRiskPatients = () => request.get('/therapist/risk-patients')
export const getPatientRiskHistory = patientId =>
  request.get(`/therapist/patients/${patientId}/risk-history`)

// ---------- 患者服务 ----------
export const getTherapistPatients = status =>
  request.get('/therapist/patients', { params: status ? { status } : {} })

// ---------- 个人资料 ----------
export const getTherapistProfile = () => request.get('/therapist/profile')
export const updateTherapistProfile = data => request.put('/therapist/profile', data)
export const getTherapistSpecialties = () => request.get('/therapist/specialties')

// ---------- 在线沟通 ----------
export const getTherapistChatUnread = () => request.get('/therapist/chat/unread')
export const getTherapistChatSessions = () => request.get('/therapist/chat/sessions')
export const getTherapistChatMessages = requestId => request.get(`/therapist/chat/sessions/${requestId}/messages`)
export const sendTherapistChatMessage = (requestId, content) =>
  request.post(`/therapist/chat/sessions/${requestId}/messages`, { content })
