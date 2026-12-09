import { createRouter, createWebHistory } from 'vue-router'
import { auth, restoreSession, homeForRole, clearSession, hasRole, can } from '@/stores/auth'
import { configureClient } from '@/api/client'
import { toast } from '@/stores/toast'

const routes = [
  {
    path: '/',
    redirect: () => (auth.user ? homeForRole(auth.user.roleType) : '/login'),
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { guestOnly: true, title: '登录' },
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { guestOnly: true, title: '患者注册' },
  },
  {
    path: '/patient',
    component: () => import('@/components/AppShell.vue'),
    meta: { requiresAuth: true, roles: ['patient'] },
    children: [
      { path: '', name: 'patient-home', component: () => import('@/views/patient/PatientHome.vue'), meta: { title: '患者概览', eyebrow: 'PATIENT' } },
      { path: 'consultations', name: 'patient-consultations', component: () => import('@/views/patient/PatientConsultations.vue'), meta: { title: '智能问诊', eyebrow: 'CONSULTATION' } },
      { path: 'consultations/:id', name: 'patient-consultation', component: () => import('@/views/patient/PatientConsultationDetail.vue'), meta: { title: '问诊会话', eyebrow: 'CONSULTATION' } },
      { path: 'health-consult', name: 'patient-health-consult', component: () => import('@/views/patient/PatientHealthConsult.vue'), meta: { title: '健康咨询', eyebrow: 'INQUIRY' } },
      { path: 'archive', name: 'patient-archive', component: () => import('@/views/patient/PatientArchive.vue'), meta: { title: '健康档案', eyebrow: 'ARCHIVE' } },
      { path: 'knowledge', name: 'patient-knowledge', component: () => import('@/views/KnowledgeView.vue'), meta: { title: '知识库', eyebrow: 'KNOWLEDGE' } },
      { path: 'knowledge/:id', name: 'patient-knowledge-detail', component: () => import('@/views/KnowledgeDetailView.vue'), meta: { title: '知识详情', eyebrow: 'KNOWLEDGE' } },
      { path: 'center', name: 'patient-center', component: () => import('@/views/patient/PatientCenter.vue'), meta: { title: '个人中心', eyebrow: 'PROFILE' } },
    ],
  },
  {
    path: '/doctor',
    component: () => import('@/components/AppShell.vue'),
    meta: { requiresAuth: true, roles: ['doctor'] },
    children: [
      { path: '', name: 'doctor-workbench', component: () => import('@/views/doctor/DoctorWorkbench.vue'), meta: { title: '医生工作台', eyebrow: 'WORKBENCH' } },
      { path: 'consultations/:id', name: 'doctor-consultation', component: () => import('@/views/doctor/DoctorConsultationDetail.vue'), meta: { title: '问诊处理', eyebrow: 'CASE' } },
      { path: 'knowledge', name: 'doctor-knowledge', component: () => import('@/views/KnowledgeView.vue'), meta: { title: '知识检索', eyebrow: 'KNOWLEDGE' } },
      { path: 'knowledge/:id', name: 'doctor-knowledge-detail', component: () => import('@/views/KnowledgeDetailView.vue'), meta: { title: '知识详情', eyebrow: 'KNOWLEDGE' } },
      { path: 'settings', name: 'doctor-settings', component: () => import('@/views/doctor/DoctorSettings.vue'), meta: { title: '个人设置', eyebrow: 'SETTINGS' } },
    ],
  },
  {
    path: '/admin',
    component: () => import('@/components/AppShell.vue'),
    meta: { requiresAuth: true, roles: ['admin'] },
    children: [
      { path: '', name: 'admin-dashboard', component: () => import('@/views/admin/AdminDashboard.vue'), meta: { title: '数据看板', eyebrow: 'DASHBOARD', permission: 'admin.dashboard.view' } },
      { path: 'users', name: 'admin-users', component: () => import('@/views/admin/AdminUsers.vue'), meta: { title: '用户管理', eyebrow: 'USERS', permission: 'admin.user.manage' } },
      { path: 'knowledge', name: 'admin-knowledge', component: () => import('@/views/admin/AdminKnowledge.vue'), meta: { title: '知识库管理', eyebrow: 'KNOWLEDGE', permission: 'admin.knowledge.manage' } },
      { path: 'monitor', name: 'admin-monitor', component: () => import('@/views/admin/AdminMonitor.vue'), meta: { title: '模型监控', eyebrow: 'MONITOR', permission: 'admin.monitor.view' } },
      { path: 'settings', name: 'admin-settings', component: () => import('@/views/admin/AdminSettings.vue'), meta: { title: '系统设置', eyebrow: 'SETTINGS', permission: 'admin.settings.manage' } },
      { path: 'audit', name: 'admin-audit', component: () => import('@/views/admin/AdminAudit.vue'), meta: { title: '审计日志', eyebrow: 'AUDIT', permission: 'admin.audit.view' } },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
    meta: { title: '页面不存在' },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 }
  },
})

router.beforeEach(async (to) => {
  await restoreSession()

  if (to.meta.guestOnly && auth.user) {
    return homeForRole(auth.user.roleType)
  }

  if (to.meta.requiresAuth) {
    if (!auth.user) {
      return { name: 'login', query: { redirect: to.fullPath } }
    }
    const roles = to.matched.flatMap((record) => record.meta.roles || [])
    if (roles.length && !hasRole(...roles)) {
      return homeForRole(auth.user.roleType)
    }
    if (to.meta.permission && !can(to.meta.permission)) {
      return homeForRole(auth.user.roleType)
    }
  }

  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 澄明医疗` : '澄明医疗'
})

configureClient({
  getToken: () => auth.token,
  onUnauthorized: () => {
    const current = router.currentRoute.value
    clearSession()
    if (current.meta.requiresAuth) {
      toast.warn('登录状态已失效，请重新登录')
      router.push({ name: 'login', query: { redirect: current.fullPath } })
    }
  },
})

export default router
