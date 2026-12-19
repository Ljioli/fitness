import { createRouter, createWebHistory } from "vue-router";
import { useUserStore } from "../store/user";

const routes = [
  { path: "/", redirect: "/login" },
  {
    path: "/login",
    name: "Login",
    component: () => import("../views/auth/Login.vue"),
  },

  // ================= 患者端 =================
  {
    path: "/patient",
    component: () => import("../layout/PatientLayout.vue"),
    meta: { role: "patient" },
    redirect: "/patient/home",
    children: [
      {
        path: "home",
        name: "PatientHome",
        component: () => import("../views/patient/Home.vue"),
        meta: { title: "首页" },
      },
      {
        path: "records",
        name: "PatientRecords",
        component: () => import("../views/patient/Records.vue"),
        meta: { title: "康复记录" },
      },
      {
        path: "knowledge",
        name: "PatientKnowledge",
        component: () => import("../views/patient/Knowledge.vue"),
        meta: { title: "康复知识库" },
      },
      {
        path: "knowledge/:id",
        name: "PatientKnowledgeDetail",
        component: () => import("../views/patient/KnowledgeDetail.vue"),
        meta: { title: "知识详情" },
      },
      {
        path: "therapists",
        name: "PatientTherapists",
        component: () => import("../views/patient/Therapists.vue"),
        meta: { title: "康复师信息" },
      },
      {
        path: "therapists/:id",
        name: "PatientTherapistDetail",
        component: () => import("../views/patient/TherapistDetail.vue"),
        meta: { title: "康复师详情" },
      },
      {
        path: "requests",
        name: "PatientRequests",
        component: () => import("../views/patient/Requests.vue"),
        meta: { title: "求助申请" },
      },
      {
        path: "chat",
        name: "PatientChat",
        component: () => import("../views/patient/Chat.vue"),
        meta: { title: "在线沟通" },
      },
      {
        path: "ai",
        name: "PatientAI",
        component: () => import("../views/patient/AIQA.vue"),
        meta: { title: "AI智能咨询" },
      },
      {
        path: "summary",
        name: "PatientSummary",
        component: () => import("../views/patient/Summary.vue"),
        meta: { title: "阶段康复总结" },
      },
      {
        path: "profile",
        name: "PatientProfile",
        component: () => import("../views/patient/Profile.vue"),
        meta: { title: "个人中心" },
      },
    ],
  },

  // ================= 康复师端 =================
  {
    path: "/therapist",
    component: () => import("../layout/TherapistLayout.vue"),
    meta: { role: "therapist" },
    redirect: "/therapist/home",
    children: [
      {
        path: "home",
        name: "TherapistHome",
        component: () => import("../views/therapist/Home.vue"),
        meta: { title: "工作台" },
      },
      {
        path: "requests",
        name: "TherapistRequests",
        component: () => import("../views/therapist/Requests.vue"),
        meta: { title: "申请管理" },
      },
      {
        path: "patients",
        name: "TherapistPatients",
        component: () => import("../views/therapist/Patients.vue"),
        meta: { title: "患者服务管理" },
      },
      {
        path: "chat",
        name: "TherapistChat",
        component: () => import("../views/therapist/Chat.vue"),
        meta: { title: "在线沟通" },
      },
      {
        path: "history",
        name: "TherapistHistory",
        component: () => import("../views/therapist/History.vue"),
        meta: { title: "服务记录" },
      },
    ],
  },

  // ================= 管理员端 =================
  {
    path: "/admin",
    component: () => import("../layout/AdminLayout.vue"),
    meta: { role: "admin" },
    redirect: "/admin/home",
    children: [
      {
        path: "home",
        name: "AdminHome",
        component: () => import("../views/admin/Home.vue"),
        meta: { title: "工作台" },
      },
      {
        path: "users",
        name: "AdminUsers",
        component: () => import("../views/admin/Users.vue"),
        meta: { title: "用户管理" },
      },
      {
        path: "therapists",
        name: "AdminTherapists",
        component: () => import("../views/admin/Therapists.vue"),
        meta: { title: "康复师管理" },
      },
      {
        path: "audit",
        name: "AdminAudit",
        component: () => import("../views/admin/Audit.vue"),
        meta: { title: "注册审核" },
      },
      {
        path: "knowledge",
        name: "AdminKnowledge",
        component: () => import("../views/admin/Knowledge.vue"),
        meta: { title: "康复知识管理" },
      },
      {
        path: "requests",
        name: "AdminRequests",
        component: () => import("../views/admin/Requests.vue"),
        meta: { title: "求助业务管理" },
      },
      {
        path: "aiops",
        name: "AdminAIOps",
        component: () => import("../views/admin/AIOps.vue"),
        meta: { title: "AI服务管理" },
      },
    ],
  },

  { path: "/:pathMatch(.*)*", redirect: "/login" },
];

const router = createRouter({
  history: createWebHistory(),
  routes,
});

// 角色路由守卫
router.beforeEach((to, from, next) => {
  const store = useUserStore();
  if (to.path === "/login") return next();
  if (!store.token) return next("/login");
  if (to.meta.role && to.meta.role !== store.role) {
    return next("/" + store.role + "/home");
  }
  next();
});

export default router;
