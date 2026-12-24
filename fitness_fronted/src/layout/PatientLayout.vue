<template>
  <div class="portal-shell">
    <!-- 顶部信息条 -->
    <div class="portal-topbar">
      <div class="portal-inner portal-topbar-inner">
        <span>康复服务热线：400-800-9527</span>
        <span>服务时间：周一至周日 8:00–18:00</span>
        <span class="portal-topbar-right">
          <a v-if="!store.token" href="/login">登录 / 注册</a>
        </span>
      </div>
    </div>

    <!-- 主导航 -->
    <header class="portal-nav">
      <div class="portal-inner portal-nav-inner" @keydown.esc="closeMenus">
        <router-link to="/patient/home" class="portal-brand" @click="closeMenus">
          <span class="portal-brand-mark">
            <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2.4"
              stroke-linecap="round" stroke-linejoin="round">
              <path d="M2 12h4l2.5-6 4 12 2.5-6H22" />
            </svg>
          </span>
          <span class="portal-brand-text">
            <strong>康动康复</strong>
            <small>运动康复辅助系统</small>
          </span>
        </router-link>

        <nav class="portal-menu" :class="{ 'is-open': mobileOpen }" aria-label="患者端主导航">
          <template v-for="m in menus" :key="m.path">
            <router-link v-if="!m.children" :to="m.path" class="portal-menu-link"
              :class="{ active: activeMenu === m.path }" @click="closeMenus">
              {{ m.title }}
            </router-link>

            <div v-else class="portal-menu-group" :class="{ open: serviceOpen, active: activeMenu === m.path }">
              <button type="button" class="portal-menu-trigger portal-menu-link"
                :class="{ active: activeMenu === m.path }" aria-haspopup="true"
                :aria-expanded="serviceOpen || mobileOpen" @click.stop="toggleService">
                <span>{{ m.title }}</span>
                <svg class="portal-menu-caret" viewBox="0 0 24 24" width="12" height="12" fill="none"
                  stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M6 9l6 6 6-6" />
                </svg>
              </button>
              <div class="portal-submenu" role="menu">
                <router-link v-for="c in m.children" :key="c.path" :to="c.path"
                  :class="{ active: isChildActive(c.path) }" role="menuitem" @click="closeMenus">
                  {{ c.title }}
                  <span v-if="c.path === '/patient/chat' && unreadCount > 0" class="nav-badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
                </router-link>
              </div>
            </div>
          </template>
        </nav>

        <div class="portal-nav-user">
          <div v-if="store.token" class="portal-user" :class="{ open: userOpen }">
            <button type="button" class="portal-user-btn" aria-haspopup="true" :aria-expanded="userOpen"
              aria-label="打开账号菜单" @click.stop="toggleUser">
              <span class="portal-avatar">{{ avatarText }}</span>
              <span class="portal-user-text">
                <strong>{{ store.realName || '患者' }}</strong>
                <small>{{ profileStatusText || '患者' }}</small>
              </span>
              <svg class="portal-caret" viewBox="0 0 24 24" width="12" height="12" fill="none"
                stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M6 9l6 6 6-6" />
              </svg>
            </button>
            <div class="portal-drop" role="menu">
              <router-link to="/patient/profile?tab=rehab" role="menuitem" @click="closeMenus">康复档案</router-link>
              <router-link to="/patient/profile?tab=basic" role="menuitem" @click="closeMenus">基本信息</router-link>
              <router-link to="/patient/profile?tab=security" role="menuitem" @click="closeMenus">账号安全</router-link>
              <button type="button" class="portal-drop-danger" role="menuitem" @click="logout">退出登录</button>
            </div>
          </div>
          <span v-else>访客</span>
        </div>

        <button type="button" class="portal-hamburger" :aria-expanded="mobileOpen"
          :aria-label="mobileOpen ? '关闭导航菜单' : '打开导航菜单'" @click.stop="toggleMobile">
          <svg v-if="!mobileOpen" viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor"
            stroke-width="2" stroke-linecap="round">
            <path d="M4 7h16M4 12h16M4 17h16" />
          </svg>
          <svg v-else viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor"
            stroke-width="2" stroke-linecap="round">
            <path d="M6 6l12 12M18 6L6 18" />
          </svg>
        </button>
      </div>
    </header>

    <!-- 内容 -->
    <main class="portal-main"
      :class="{
        'portal-main--muted': route.path.startsWith('/patient/knowledge') || route.path.startsWith('/patient/therapists/') || route.path.startsWith('/patient/profile'),
        'portal-main--dashboard': route.path === '/patient/home'
      }">
      <router-view />
    </main>

    <footer class="portal-footer">
      <div class="portal-inner">
        <div class="portal-footer-line">
          <span>康动康复 · 运动康复辅助系统</span>
          <span>本科毕业设计 · 软件工程专业 · 2027届</span>
        </div>
        <p>本系统为康复辅助工具，AI 生成内容仅供参考，不构成医疗诊断或治疗建议。</p>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../store/user'
import { getPatientProfile, getPatientChatUnread } from '../api/patient'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const avatarText = computed(() => (store.realName || '患').slice(0, 1))
// 顶部康复状态：根据受伤/手术日期动态显示康复周数与阶段，无日期时不编造
const profileStatusText = ref('')

const mobileOpen = ref(false)
const userOpen = ref(false)
const serviceOpen = ref(false)
const unreadCount = ref(0)
let unreadTimer = null

async function loadUnread() {
  if (!store.token) {
    unreadCount.value = 0
    return
  }
  try {
    const data = await getPatientChatUnread()
    unreadCount.value = Number(data?.unreadCount || 0)
  } catch (e) {
    // 角标读取失败保持既有数值，不打断页面
  }
}

function refreshUnread() {
  loadUnread()
}

const menus = [
  { path: '/patient/home', title: '首页' },
  { path: '/patient/records', title: '康复记录' },
  { path: '/patient/summary', title: '阶段总结' },
  { path: '/patient/knowledge', title: '康复知识' },
  { path: '/patient/ai', title: 'AI咨询' },
  {
    path: '/patient/therapists',
    title: '康复师服务',
    children: [
      { path: '/patient/therapists', title: '找康复师' },
      { path: '/patient/requests', title: '我的求助' },
      { path: '/patient/chat', title: '在线沟通' }
    ]
  }
]

const activeMenu = computed(() => route.meta.activeMenu || route.path)

function isChildActive(path) {
  return route.path === path || route.path.startsWith(path + '/')
}

function closeMenus() {
  mobileOpen.value = false
  userOpen.value = false
  serviceOpen.value = false
}

function toggleMobile() {
  mobileOpen.value = !mobileOpen.value
  userOpen.value = false
  serviceOpen.value = false
}

function toggleUser() {
  userOpen.value = !userOpen.value
  mobileOpen.value = false
  serviceOpen.value = false
}

function toggleService() {
  serviceOpen.value = !serviceOpen.value
  userOpen.value = false
}

function handleDocumentClick(e) {
  if (e.target && typeof e.target.closest === 'function' && e.target.closest('.portal-nav-inner')) return
  closeMenus()
}

function logout() {
  closeMenus()
  store.logout()
  router.push('/login')
}

async function loadProfileStatus() {
  if (!store.token) return
  try {
    const data = await getPatientProfile()
    profileStatusText.value = data?.rehabStatusText || '请完善康复档案'
  } catch (e) {
    // 顶部状态读取失败时保持中性文案，不编造康复周数或阶段
    profileStatusText.value = ''
  }
}

watch(() => route.fullPath, closeMenus)

onMounted(() => {
  document.body.className = 'theme-patient'
  document.addEventListener('click', handleDocumentClick)
  window.addEventListener('patient-profile-updated', loadProfileStatus)
  window.addEventListener('chat-unread-refresh', refreshUnread)
  loadProfileStatus()
  loadUnread()
  unreadTimer = setInterval(loadUnread, 10000)
})

onUnmounted(() => {
  document.body.className = ''
  document.removeEventListener('click', handleDocumentClick)
  window.removeEventListener('patient-profile-updated', loadProfileStatus)
  window.removeEventListener('chat-unread-refresh', refreshUnread)
  if (unreadTimer) clearInterval(unreadTimer)
})
</script>

<style>
.portal-shell {
  min-height: 100%;
  display: flex;
  flex-direction: column;
}

.portal-inner {
  width: 1200px;
  max-width: calc(100% - 40px);
  margin: 0 auto;
}

.portal-topbar {
  height: 32px;
  background: var(--g-dark);
  color: #eaf5ee;
  font-size: 12px;
}

.portal-topbar-inner {
  height: 32px;
  display: flex;
  align-items: center;
  gap: 26px;
  white-space: nowrap;
}

.portal-topbar-right {
  margin-left: auto;
}

.portal-topbar a {
  color: #fff;
  margin-left: 14px;
}

.portal-nav {
  position: relative;
  height: 66px;
  background: #fff;
  border-bottom: 1px solid var(--line);
  z-index: 20;
}

.portal-nav-inner {
  height: 66px;
  display: flex;
  align-items: center;
}

.portal-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.portal-brand-mark {
  width: 36px;
  height: 36px;
  background: var(--g);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 4px;
}

.portal-brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.portal-brand-text strong {
  font-size: 17px;
  color: var(--g-dark);
  letter-spacing: 1px;
}

.portal-brand-text small {
  font-size: 10px;
  color: var(--text-3);
  margin-top: 3px;
}

.portal-menu {
  display: flex;
  align-items: center;
  gap: 2px;
  margin-left: 36px;
  height: 100%;
}

.portal-menu-link {
  position: relative;
  height: 100%;
  display: flex;
  align-items: center;
  padding: 0 15px;
  border: 0;
  background: none;
  font-family: inherit;
  font-size: 14px;
  color: var(--text-2);
  white-space: nowrap;
  cursor: pointer;
}

.nav-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  margin-left: 6px;
  border-radius: 9px;
  background: #d9534f;
  color: #fff;
  font-size: 11px;
  line-height: 18px;
  font-weight: 600;
  vertical-align: middle;
}

.portal-menu-link:hover {
  color: var(--g);
}

.portal-menu-link.active {
  color: var(--g);
  font-weight: 600;
}

.portal-menu-link.active::after {
  content: '';
  position: absolute;
  bottom: 0;
  left: 15px;
  right: 15px;
  height: 3px;
  background: var(--g);
}

.portal-menu-group {
  position: relative;
  height: 100%;
  display: flex;
  align-items: center;
}

.portal-menu-trigger {
  gap: 4px;
}

.portal-menu-caret {
  flex-shrink: 0;
  transition: transform .15s;
}

.portal-menu-group:hover .portal-menu-caret,
.portal-menu-group.open .portal-menu-caret,
.portal-menu-group:focus-within .portal-menu-caret {
  transform: rotate(180deg);
}

.portal-submenu {
  position: absolute;
  top: 100%;
  left: 0;
  min-width: 152px;
  padding: 6px 0;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 4px;
  box-shadow: 0 8px 24px rgba(24, 60, 40, .1);
  opacity: 0;
  visibility: hidden;
  transform: translateY(6px);
  transition: opacity .15s, transform .15s, visibility .15s;
  z-index: 30;
}

.portal-menu-group:hover .portal-submenu,
.portal-menu-group.open .portal-submenu,
.portal-menu-group:focus-within .portal-submenu {
  opacity: 1;
  visibility: visible;
  transform: translateY(0);
}

.portal-submenu a {
  display: flex;
  align-items: center;
  min-height: 40px;
  padding: 8px 16px;
  font-size: 13px;
  color: var(--text-2);
  border-left: 2px solid transparent;
  white-space: nowrap;
}

.portal-submenu a:hover {
  background: var(--g-light);
  color: var(--g-dark);
  border-left-color: var(--g);
}

.portal-submenu a.active {
  color: var(--g-dark);
  background: var(--g-light);
  border-left-color: var(--g);
  font-weight: 600;
}

.portal-nav-user {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--text-2);
}

.portal-user {
  position: relative;
}

.portal-user-btn {
  display: flex;
  align-items: center;
  gap: 9px;
  min-height: 44px;
  padding: 5px 4px 5px 6px;
  border: 0;
  border-radius: 4px;
  background: none;
  color: inherit;
  font-family: inherit;
  cursor: pointer;
}

.portal-avatar {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--g-light);
  color: var(--g-dark);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  font-weight: 600;
}

.portal-user-text {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  line-height: 1.25;
}

.portal-user-text strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
}

.portal-user-text small {
  font-size: 11px;
  color: var(--text-3);
  margin-top: 2px;
}

.portal-caret {
  color: var(--text-3);
  transition: transform .15s;
}

.portal-user:hover .portal-caret,
.portal-user.open .portal-caret {
  transform: rotate(180deg);
  color: var(--g);
}

.portal-drop {
  position: absolute;
  top: 100%;
  right: 0;
  min-width: 152px;
  padding: 6px 0;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 4px;
  box-shadow: 0 8px 24px rgba(24, 60, 40, .1);
  opacity: 0;
  visibility: hidden;
  transform: translateY(6px);
  transition: opacity .15s, transform .15s, visibility .15s;
  z-index: 40;
}

.portal-user:hover .portal-drop,
.portal-user.open .portal-drop {
  opacity: 1;
  visibility: visible;
  transform: translateY(0);
}

.portal-drop a,
.portal-drop button {
  display: flex;
  align-items: center;
  width: 100%;
  min-height: 40px;
  padding: 8px 16px;
  border: 0;
  border-left: 2px solid transparent;
  background: none;
  color: var(--text-2);
  font-family: inherit;
  font-size: 13px;
  text-align: left;
  white-space: nowrap;
  cursor: pointer;
}

.portal-drop a:hover,
.portal-drop button:hover {
  background: var(--g-light);
  color: var(--g-dark);
  border-left-color: var(--g);
}

.portal-drop .portal-drop-danger {
  color: #c0563f;
  border-top: 1px solid var(--line);
  margin-top: 4px;
}

.portal-drop .portal-drop-danger:hover {
  background: #fdf4f1;
  color: #c0563f;
  border-left-color: #c0563f;
}

.portal-hamburger {
  display: none;
}

.portal-main {
  flex: 1;
  background: #fff;
  padding: 26px 0 42px;
}

.portal-main--muted,
.portal-main--dashboard {
  background: var(--bg);
}

.portal-main>* {
  width: 1200px;
  max-width: calc(100% - 40px);
  margin: 0 auto;
}

.portal-main>.portal-full {
  width: 100%;
  max-width: none;
}

.portal-footer {
  background: var(--g-dark);
  color: #d7ebe0;
  padding: 22px 0;
  font-size: 12px;
}

.portal-footer-line {
  display: flex;
  justify-content: space-between;
  padding-bottom: 10px;
  border-bottom: 1px solid rgba(255, 255, 255, .16);
}

.portal-footer p {
  margin-top: 10px;
  color: #a9d2bb;
  line-height: 1.6;
}

@media (max-width: 1000px) {
  .portal-topbar-inner {
    gap: 12px;
    font-size: 11px;
  }

  .portal-topbar-inner > span:nth-child(2) {
    display: none;
  }

  .portal-nav {
    height: 58px;
  }

  .portal-nav-inner {
    height: 58px;
    gap: 6px;
  }

  .portal-brand {
    gap: 8px;
  }

  .portal-brand-mark {
    width: 32px;
    height: 32px;
  }

  .portal-brand-text strong {
    font-size: 15px;
  }

  .portal-brand-text small {
    display: none;
  }

  .portal-menu {
    display: none;
    position: absolute;
    top: 100%;
    left: 0;
    right: 0;
    height: auto;
    max-height: calc(100vh - 90px);
    overflow-y: auto;
    margin-left: 0;
    padding: 8px 16px 14px;
    flex-direction: column;
    align-items: stretch;
    gap: 2px;
    background: #fff;
    border-bottom: 1px solid var(--line);
    box-shadow: 0 10px 24px rgba(24, 60, 40, .08);
    z-index: 50;
  }

  .portal-menu.is-open {
    display: flex;
  }

  .portal-menu-link {
    display: flex;
    align-items: center;
    justify-content: flex-start;
    width: 100%;
    height: auto;
    min-height: 46px;
    padding: 0 14px;
    border-radius: 4px;
    font-size: 15px;
    text-align: left;
  }

  .portal-menu-link:hover {
    background: var(--g-light);
  }

  .portal-menu-link.active {
    background: var(--g-light);
  }

  .portal-menu-link.active::after {
    display: none;
  }

  .portal-menu-group {
    display: block;
    height: auto;
  }

  .portal-menu-trigger {
    justify-content: space-between;
    gap: 8px;
    color: var(--g-dark);
    font-weight: 600;
  }

  .portal-submenu {
    position: static;
    display: flex;
    flex-direction: column;
    min-width: 0;
    margin: 0 0 4px 14px;
    padding: 0 0 4px 10px;
    background: transparent;
    border: 0;
    border-left: 1px solid var(--line);
    border-radius: 0;
    box-shadow: none;
    opacity: 1;
    visibility: visible;
    transform: none;
  }

  .portal-submenu a {
    min-height: 44px;
    padding: 0 14px;
    border-left: 2px solid transparent;
    border-radius: 0 4px 4px 0;
    font-size: 14px;
  }

  .portal-nav-user {
    gap: 0;
  }

  .portal-user-btn {
    gap: 6px;
    padding: 4px;
  }

  .portal-user-text small {
    display: none;
  }

  .portal-drop a,
  .portal-drop button {
    min-height: 46px;
    font-size: 14px;
  }

  .portal-hamburger {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 42px;
    height: 42px;
    flex-shrink: 0;
    margin-left: 2px;
    border: 1px solid var(--line);
    border-radius: 4px;
    background: #fff;
    color: var(--text);
    cursor: pointer;
  }

  .portal-main {
    padding: 18px 0 30px;
  }

  .portal-footer {
    padding: 18px 0;
  }

  .portal-footer-line {
    flex-wrap: wrap;
    gap: 6px 12px;
  }
}

@media (max-width: 600px) {
  .portal-inner {
    max-width: calc(100% - 32px);
  }

  .portal-topbar-inner {
    max-width: calc(100% - 24px);
  }

  .portal-user-text {
    display: none;
  }

  .portal-user-btn {
    min-width: 42px;
    justify-content: center;
  }

  .portal-brand-text strong {
    letter-spacing: 0;
  }
}
</style>
