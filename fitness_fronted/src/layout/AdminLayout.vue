<template>
  <div class="ws-shell admin-shell">
    <aside class="ws-side">
      <div class="ws-logo admin-logo">
        <span class="ws-logo-mark admin-mark">管</span>
        <span class="ws-logo-text"><strong>康动康复</strong><small>系统管理后台</small></span>
      </div>
      <nav class="ws-menu admin-menu">
        <router-link v-for="m in menus" :key="m.path" :to="m.path"
          :class="{ active: route.path === m.path }">
          <el-icon><component :is="m.icon" /></el-icon>
          <span>{{ m.title }}</span>
        </router-link>
      </nav>
      <div class="ws-side-foot">本科毕业设计 · 2027届</div>
    </aside>
    <div class="ws-body">
      <header class="ws-header">
        <div class="ws-crumb">系统管理 <span>/</span> {{ route.meta.title || '' }}</div>
        <div class="ws-header-right">
          <span class="ws-status"><i></i>系统运行正常</span>
          <span class="ws-user">{{ store.realName }}</span>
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
import { onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../store/user'
import {
  House, User, UserFilled, Reading, Files, Lock, Collection, Bell, List
} from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const menus = [
  { path: '/admin/home', title: '工作台', icon: House },
  { path: '/admin/users', title: '用户管理', icon: User },
  { path: '/admin/therapists', title: '康复师管理', icon: UserFilled },
  { path: '/admin/knowledge', title: '康复知识管理', icon: Reading },
  { path: '/admin/requests', title: '求助业务管理', icon: Files },
  { path: '/admin/dicts', title: '字典管理', icon: Collection },
  { path: '/admin/notices', title: '公告管理', icon: Bell },
  { path: '/admin/logs', title: '操作日志', icon: List },
  { path: '/change-password', title: '修改登录密码', icon: Lock }
]

function logout() {
  store.logout()
  router.push('/login')
}

onMounted(() => { document.body.className = 'theme-admin' })
onUnmounted(() => { document.body.className = '' })
</script>

<style>
.admin-shell .ws-side { background: #1b4bb5; border-right: none; }
.admin-shell .ws-logo { background: #163d96; border-bottom: 1px solid rgba(255,255,255,.14); }
.admin-shell .ws-logo-mark { background: #fff; color: #1b4bb5; }
.admin-shell .ws-logo-text strong { color: #fff; }
.admin-shell .ws-logo-text small { color: #a9c2f2; }
.admin-shell .ws-menu a { color: #c5d6f8; border-left-color: transparent; }
.admin-shell .ws-menu a:hover { background: rgba(255,255,255,.08); color: #fff; }
.admin-shell .ws-menu a.active { background: rgba(255,255,255,.15); color: #fff; border-left-color: #7ea8ff; }
.admin-shell .ws-side-foot { color: #8fadef; border-top-color: rgba(255,255,255,.14); }
.admin-shell .ws-status i { background: var(--b); }
.admin-shell .ws-logout { color: var(--b); }
</style>
