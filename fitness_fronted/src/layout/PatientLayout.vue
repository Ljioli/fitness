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
      <div class="portal-inner portal-nav-inner">
        <router-link to="/patient/home" class="portal-brand">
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
        <nav class="portal-menu">
          <router-link v-for="m in menus" :key="m.path" :to="m.path" :class="{ active: route.path === m.path }">{{
            m.title
          }}</router-link>
        </nav>
        <div class="portal-nav-user">
          <div v-if="store.token" class="portal-user">
            <span class="portal-avatar">{{ avatarText }}</span>
            <span class="portal-user-text">
              <strong>{{ store.realName }}</strong>
              <small>患者 · 康复第8周</small>
            </span>
            <svg class="portal-caret" viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor"
              stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M6 9l6 6 6-6" />
            </svg>
            <div class="portal-drop">
              <a @click="go('/patient/profile')">个人中心</a>
              <a @click="go('/patient/records')">我的康复记录</a>
              <a @click="go('/patient/summary')">阶段康复总结</a>
              <a @click="go('/change-password')">修改密码</a>
              <a class="is-danger" @click="logout">退出登录</a>
            </div>
          </div>
          <span v-else>访客</span>
        </div>
      </div>
    </header>

    <!-- 内容 -->
    <main class="portal-main"
      :class="{ 'portal-main--muted': route.path.startsWith('/patient/knowledge') || route.path.startsWith('/patient/therapists/') || route.path.startsWith('/patient/profile') }">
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
import { computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../store/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const avatarText = computed(() => (store.realName || '患').slice(0, 1))

const menus = [
  { path: '/patient/home', title: '首页' },
  { path: '/patient/knowledge', title: '康复知识' },
  { path: '/patient/therapists', title: '找康复师' },
  { path: '/patient/requests', title: '求助申请' },
  { path: '/patient/ai', title: 'AI 咨询' },
  { path: '/patient/records', title: '康复记录' },
  { path: '/patient/summary', title: '阶段总结' }
]

function go(path) {
  router.push(path)
}

function logout() {
  store.logout()
  router.push('/login')
}

onMounted(() => { document.body.className = 'theme-patient' })
onUnmounted(() => { document.body.className = '' })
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
}

.portal-topbar-right {
  margin-left: auto;
}

.portal-topbar a {
  color: #fff;
  margin-left: 14px;
}

.portal-nav {
  height: 66px;
  background: #fff;
  border-bottom: 1px solid var(--line);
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
  gap: 4px;
  margin-left: 48px;
  height: 100%;
}

.portal-menu a {
  position: relative;
  height: 100%;
  display: flex;
  align-items: center;
  padding: 0 15px;
  font-size: 14px;
  color: var(--text-2);
}

.portal-menu a:hover {
  color: var(--g);
}

.portal-menu a.active {
  color: var(--g);
  font-weight: 600;
}

.portal-menu a.active::after {
  content: '';
  position: absolute;
  bottom: 0;
  left: 15px;
  right: 15px;
  height: 3px;
  background: var(--g);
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
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 6px 4px 6px 6px;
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

.portal-user:hover .portal-caret {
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
  border-radius: 6px;
  box-shadow: 0 8px 24px rgba(24, 60, 40, .1);
  opacity: 0;
  visibility: hidden;
  transform: translateY(6px);
  transition: opacity .15s, transform .15s, visibility .15s;
  z-index: 30;
}

.portal-user:hover .portal-drop {
  opacity: 1;
  visibility: visible;
  transform: translateY(0);
}

.portal-drop a {
  display: block;
  padding: 9px 16px;
  font-size: 13px;
  color: var(--text-2);
  cursor: pointer;
  border-left: 2px solid transparent;
}

.portal-drop a:hover {
  background: var(--g-light);
  color: var(--g-dark);
  border-left-color: var(--g);
}

.portal-drop a.is-danger {
  color: #c0563f;
  border-top: 1px solid var(--line);
  margin-top: 4px;
}

.portal-drop a.is-danger:hover {
  background: #fdf4f1;
  color: #c0563f;
  border-left-color: #c0563f;
}

.portal-main {
  flex: 1;
  background: #fff;
  padding: 26px 0 42px;
}

.portal-main--muted {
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
  .portal-menu {
    margin-left: 16px;
    gap: 0;
  }

  .portal-menu a {
    padding: 0 9px;
    font-size: 13px;
  }

  .portal-brand-text small {
    display: none;
  }
}
</style>
