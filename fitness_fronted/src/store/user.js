import { defineStore } from 'pinia'
import { ref } from 'vue'
import request from '../utils/request'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const userId = ref(Number(localStorage.getItem('userId') || 0))
  const username = ref(localStorage.getItem('username') || '')
  const realName = ref(localStorage.getItem('realName') || '')
  const role = ref(localStorage.getItem('role') || '')
  const needChangePassword = ref(localStorage.getItem('needChangePassword') === '1')

  function saveLogin(data) {
    token.value = data.token
    userId.value = data.userId
    username.value = data.username
    realName.value = data.realName
    role.value = data.role
    needChangePassword.value = !!data.needChangePassword
    localStorage.setItem('token', data.token)
    localStorage.setItem('userId', String(data.userId))
    localStorage.setItem('username', data.username)
    localStorage.setItem('realName', data.realName)
    localStorage.setItem('role', data.role)
    localStorage.setItem('needChangePassword', data.needChangePassword ? '1' : '0')
  }

  async function login(usernameInput, password) {
    const data = await request.post('/auth/login', { username: usernameInput, password })
    saveLogin(data)
    return data
  }

  function setNeedChangePassword(value) {
    needChangePassword.value = !!value
    localStorage.setItem('needChangePassword', value ? '1' : '0')
  }

  function setRealName(name) {
    realName.value = name || ''
    localStorage.setItem('realName', name || '')
  }

  /** 修改密码（原密码 + 新密码），成功后清除首登改密标志 */
  async function changePassword(oldPassword, newPassword) {
    await request.post('/auth/change-password', { oldPassword, newPassword })
    setNeedChangePassword(false)
  }

  function logout() {
    token.value = ''
    userId.value = 0
    username.value = ''
    realName.value = ''
    role.value = ''
    needChangePassword.value = false
    localStorage.removeItem('token')
    localStorage.removeItem('userId')
    localStorage.removeItem('username')
    localStorage.removeItem('realName')
    localStorage.removeItem('role')
    localStorage.removeItem('needChangePassword')
  }

  return {
    token, userId, username, realName, role, needChangePassword,
    login, logout, saveLogin, setNeedChangePassword, setRealName, changePassword
  }
})
