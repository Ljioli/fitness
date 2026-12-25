import request from '../utils/request'

export const getRegisterOptions = () => request.get('/auth/register/options')
export const getPublishedNotices = () => request.get('/auth/notices')
export const registerPatient = data => request.post('/auth/register/patient', data)
export const registerTherapist = data => request.post('/auth/register/therapist', data)
