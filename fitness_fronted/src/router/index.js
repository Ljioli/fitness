import { createRouter, createWebHistory } from "vue-router";
import { useUserStore } from "../store/user";

const routes = [
  { path: "/", redirect: "/login" },
  {
    path: "/login",
    name: "Login",
    component: () => import("../views/auth/Login.vue"),
  },
  {
    path: "/register",
    name: "Register",
    component: () => import("../views/auth/Register.vue"),
  },
  {
    path: "/change-password",
    name: "ChangePassword",
    component: () => import("../views/auth/ChangePassword.vue"),
  },

  // ================= 患者端 =================
  {
    path: "/patient",
    component: () => import("../layout/PatientLayout.vue"),
    meta: { role: "patient" },
    redirect: "/patient/home",
    children: [
      { path: "home", name: "PatientHome", component: () => import("../views/patient/Home.vue"), meta: { title: "首页", activeMenu: "/patient/home" } },
      { path: "records", name: "PatientRecords", component: () => import("../views/patient/Records.vue"), meta: { title: "康复记录", activeMenu: "/patient/records" } },
      { path: "knowledge", name: "PatientKnowledge", component: () => import("../views/patient/Knowledge.vue"), meta: { title: "康复知识库", activeMenu: "/patient/knowledge" } },
      { path: "knowledge/:id", name: "PatientKnowledgeDetail", component: () => import("../views/patient/KnowledgeDetail.vue"), meta: { title: "知识详情", activeMenu: "/patient/knowledge" } },
      { path: "therapists", name: "PatientTherapists", component: () => import("../views/patient/Therapists.vue"), meta: { title: "康复师列表", activeMenu: "/patient/therapists" } },
      { path: "therapists/:id", name: "PatientTherapistDetail", component: () => import("../views/patient/TherapistDetail.vue"), meta: { title: "康复师详情", activeMenu: "/patient/therapists" } },
      { path: "requests", name: "PatientRequests", component: () => import("../views/patient/Requests.vue"), meta: { title: "我的求助", activeMenu: "/patient/therapists" } },
      { path: "requests/:id", name: "PatientRequestDetail", component: () => import("../views/patient/RequestDetail.vue"), meta: { title: "求助详情", activeMenu: "/patient/therapists" } },
      { path: "chat", name: "PatientChat", component: () => import("../views/patient/Chat.vue"), meta: { title: "在线沟通", activeMenu: "/patient/therapists" } },
      { path: "ai", name: "PatientAI", component: () => import("../views/patient/AIQA.vue"), meta: { title: "AI咨询", activeMenu: "/patient/ai" } },
      { path: "summary", name: "PatientSummary", component: () => import("../views/patient/Summary.vue"), meta: { title: "阶段总结", activeMenu: "/patient/summary" } },
      { path: "profile", name: "PatientProfile", component: () => import("../views/patient/Profile.vue"), meta: { title: "个人中心" } },
    ],
  },

  // ================= 康复师端 =================
  {
    path: "/therapist",
    component: () => import("../layout/TherapistLayout.vue"),
    meta: { role: "therapist" },
    redirect: "/therapist/home",
    children: [
      { path: "home", name: "TherapistHome", component: () => import("../views/therapist/Home.vue"), meta: { title: "工作台" } },
      { path: "requests", name: "TherapistRequests", component: () => import("../views/therapist/Requests.vue"), meta: { title: "求助处理" } },
      { path: "patients", name: "TherapistPatients", component: () => import("../views/therapist/Patients.vue"), meta: { title: "我的患者" } },
      { path: "chat", name: "TherapistChat", component: () => import("../views/therapist/Chat.vue"), meta: { title: "在线沟通" } },
      { path: "history", redirect: "/therapist/patients" },
      { path: "profile", name: "TherapistProfile", component: () => import("../views/therapist/Profile.vue"), meta: { title: "个人资料" } },
    ],
  },

  // ================= 管理员端 =================
  {
    path: "/admin",
    component: () => import("../layout/AdminLayout.vue"),
    meta: { role: "admin" },
    redirect: "/admin/home",
    children: [
      { path: "home", name: "AdminHome", component: () => import("../views/admin/Home.vue"), meta: { title: "工作台" } },
      { path: "users", name: "AdminUsers", component: () => import("../views/admin/Users.vue"), meta: { title: "用户管理" } },
      { path: "therapists", name: "AdminTherapists", component: () => import("../views/admin/Therapists.vue"), meta: { title: "康复师管理" } },
      { path: "audit", redirect: { path: "/admin/therapists", query: { status: "pending" } } },
      { path: "knowledge", name: "AdminKnowledge", component: () => import("../views/admin/Knowledge.vue"), meta: { title: "康复知识管理" } },
      { path: "requests", name: "AdminRequests", component: () => import("../views/admin/Requests.vue"), meta: { title: "求助业务管理" } },
      { path: "aiops", redirect: "/admin/knowledge" },
      { path: "dicts", name: "AdminDicts", component: () => import("../views/admin/Dicts.vue"), meta: { title: "字典管理" } },
      { path: "notices", name: "AdminNotices", component: () => import("../views/admin/Notices.vue"), meta: { title: "公告管理" } },
      { path: "logs", name: "AdminLogs", component: () => import("../views/admin/Logs.vue"), meta: { title: "操作日志" } },
    ],
  },

  { path: "/:pathMatch(.*)*", redirect: "/login" },
];

const router = createRouter({
  history: createWebHistory(),
  routes,
});

function homeOf(role) {
  const r = role || localStorage.getItem("role");
  if (r === "patient" || r === "therapist" || r === "admin") return "/" + r + "/home";
  return "/login";
}

// 角色路由守卫 + 首次登录强制改密守卫
router.beforeEach((to, from, next) => {
  const store = useUserStore();
  if (to.path === "/login" || to.path === "/register") {
    // 已登录用户访问登录/注册页时回到各自首页
    if (store.token && store.role && to.path === "/login") return next(homeOf(store.role));
    return next();
  }
  if (!store.token) return next("/login");
  if (store.needChangePassword && to.path !== "/change-password") {
    return next("/change-password");
  }
  if (!store.needChangePassword && to.path === "/change-password") {
    return next(homeOf(store.role));
  }
  if (to.meta.role && to.meta.role !== store.role) {
    return next(homeOf(store.role));
  }
  next();
});

export default router;
