<template>
  <div class="ws-shell">
    <aside class="ws-side">
      <div class="ws-logo">
        <span class="ws-logo-mark">康</span>
        <span class="ws-logo-text"><strong>康动康复</strong><small>康复师工作台</small></span>
      </div>
      <nav class="ws-menu">
        <router-link v-for="m in menus" :key="m.path" :to="m.path"
          :class="{ active: route.path === m.path || (m.path === '/therapist/requests' && route.path.startsWith('/therapist/requests/')) }">
          <el-icon><component :is="m.icon" /></el-icon>
          <span>{{ m.title }}</span>
          <span v-if="m.path === '/therapist/chat' && unreadCount > 0" class="ws-menu-badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
        </router-link>
      </nav>
      <div class="ws-side-foot">本科毕业设计 · 2027届</div>
    </aside>
    <div class="ws-body">
      <header class="ws-header">
        <div class="ws-crumb">康复师工作台 <span>/</span> {{ route.meta.title || '' }}</div>
        <div class="ws-header-right">
          <span class="ws-status"><i></i>服务状态正常</span>
          <span class="ws-user">{{ store.realName }}</span>
          <button class="ws-logout" @click="$router.push('/change-password')">修改密码</button>
          <button class="ws-logout" @click="logout">退出</button>
        </div>
      </header>
      <main class="ws-content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../store/user'
import { getTherapistChatUnread } from '../api/therapist'
import { House, Document, UserFilled, ChatDotRound, Files, User } from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const unreadCount = ref(0)
let unreadTimer = null

async function loadUnread() {
  if (!store.token) {
    unreadCount.value = 0
    return
  }
  try {
    const data = await getTherapistChatUnread()
    unreadCount.value = Number(data?.unreadCount || 0)
  } catch (e) {
    // 角标读取失败保持既有数值
  }
}

function refreshUnread() {
  loadUnread()
}

const menus = [
  { path: '/therapist/home', title: '工作台', icon: House },
  { path: '/therapist/requests', title: '申请管理', icon: Document },
  { path: '/therapist/patients', title: '患者服务管理', icon: UserFilled },
  { path: '/therapist/chat', title: '在线沟通', icon: ChatDotRound },
  { path: '/therapist/history', title: '服务记录', icon: Files },
  { path: '/therapist/profile', title: '个人资料', icon: User }
]

function logout() {
  store.logout()
  router.push('/login')
}

onMounted(() => {
  document.body.className = 'theme-therapist'
  window.addEventListener('chat-unread-refresh', refreshUnread)
  loadUnread()
  unreadTimer = setInterval(loadUnread, 10000)
})
onUnmounted(() => {
  document.body.className = ''
  window.removeEventListener('chat-unread-refresh', refreshUnread)
  if (unreadTimer) clearInterval(unreadTimer)
})
</script>

<style>
.ws-shell { height: 100%; display: flex; }
.ws-side { width: 210px; flex-shrink: 0; background: #fff; border-right: 1px solid var(--line); display: flex; flex-direction: column; }
.ws-logo { height: 62px; display: flex; align-items: center; gap: 10px; padding: 0 16px; background: var(--g-light); border-bottom: 1px solid #d9ecdf; }
.ws-logo-mark { width: 32px; height: 32px; background: var(--g); color: #fff; display: flex; align-items: center; justify-content: center; font-size: 16px; font-weight: 700; }
.ws-logo-text { display: flex; flex-direction: column; line-height: 1.25; }
.ws-logo-text strong { font-size: 15px; color: var(--g-dark); }
.ws-logo-text small { font-size: 11px; color: var(--text-3); margin-top: 2px; }
.ws-menu { padding: 12px 0; flex: 1; }
.ws-menu a { position: relative; height: 44px; display: flex; align-items: center; gap: 11px; padding: 0 20px; color: var(--text-2); font-size: 14px; border-left: 3px solid transparent; }
.ws-menu a:hover { background: #f5faf7; color: var(--g-dark); }
.ws-menu a.active { background: var(--g-light); color: var(--g-dark); font-weight: 600; border-left-color: var(--g); }
.ws-menu .el-icon { font-size: 17px; }
.ws-menu-badge {
  margin-left: auto;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background: #d9534f;
  color: #fff;
  font-size: 11px;
  line-height: 18px;
  text-align: center;
  font-weight: 600;
}
.ws-side-foot { padding: 14px; text-align: center; font-size: 11px; color: var(--text-3); border-top: 1px solid var(--line); }
.ws-body { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.ws-header { height: 56px; flex-shrink: 0; background: #fff; border-bottom: 1px solid var(--line); display: flex; align-items: center; justify-content: space-between; padding: 0 22px; }
.ws-crumb { font-size: 14px; color: var(--text-2); }
.ws-crumb span { margin: 0 8px; color: var(--text-3); }
.ws-header-right { display: flex; align-items: center; gap: 18px; font-size: 13px; color: var(--text-2); }
.ws-status { display: flex; align-items: center; gap: 6px; }
.ws-status i { width: 7px; height: 7px; background: var(--g); border-radius: 50%; }
.ws-user { color: var(--text); font-weight: 500; }
.ws-logout { border: 0; background: none; color: var(--g); cursor: pointer; font-size: 13px; padding: 0; }
.ws-content { flex: 1; overflow: auto; padding: 18px 22px 30px; background: var(--bg); }
</style>
