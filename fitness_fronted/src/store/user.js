import { defineStore } from 'pinia'
import { ref } from 'vue'
import { mockLogin } from '../api/mockData'
import request, { USE_MOCK } from '../utils/request'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const userId = ref(Number(localStorage.getItem('userId') || 0))
  const username = ref(localStorage.getItem('username') || '')
  const realName = ref(localStorage.getItem('realName') || '')
  const role = ref(localStorage.getItem('role') || '')

  function saveLogin(data) {
    token.value = data.token
    userId.value = data.userId
    username.value = data.username
    realName.value = data.realName
    role.value = data.role
    localStorage.setItem('token', data.token)
    localStorage.setItem('userId', String(data.userId))
    localStorage.setItem('username', data.username)
    localStorage.setItem('realName', data.realName)
    localStorage.setItem('role', data.role)
  }

  async function login(usernameInput, password) {
    if (USE_MOCK) {
      const data = mockLogin(usernameInput, password)
      saveLogin(data)
      return data
    }
    const data = await request.post('/auth/login', { username: usernameInput, password })
    saveLogin(data)
    return data
  }

  function logout() {
    token.value = ''; userId.value = 0; username.value = ''; realName.value = ''; role.value = ''
    localStorage.clear()
  }

  return { token, userId, username, realName, role, login, logout, saveLogin }
})
