import { http } from './client'

export const systemApi = {
  health: () => http.get('/health'),
  demoStatus: () => http.get('/demo/status'),
}

export const authApi = {
  login: (payload) => http.post('/auth/login', payload),
  register: (payload) => http.post('/auth/register', payload),
  logout: () => http.post('/auth/logout'),
  me: () => http.get('/auth/me'),
  changePassword: (payload) => http.post('/auth/change-password', payload),
}

export const patientApi = {
  getProfile: () => http.get('/patient/profile'),
  updateProfile: (payload) => http.put('/patient/profile', payload),

  createConsultation: (payload) => http.post('/patient/consultations', payload),
  listConsultations: (query) => http.get('/patient/consultations', query),
  getConsultation: (id) => http.get(`/patient/consultations/${id}`),
  sendMessage: (id, payload) => http.post(`/patient/consultations/${id}/messages`, payload),
  analyze: (id) => http.post(`/patient/consultations/${id}/analyze`),
  submitConsultation: (id, payload) => http.post(`/patient/consultations/${id}/submit`, payload || {}),
  withdrawConsultation: (id) => http.post(`/patient/consultations/${id}/withdraw`),

  createHealthConsult: (payload) => http.post('/patient/health-consultations', payload),
  listHealthConsults: (query) => http.get('/patient/health-consultations', query),
  getHealthConsult: (id) => http.get(`/patient/health-consultations/${id}`),

  listHealthRecords: (query) => http.get('/patient/health-records', query),
  addHealthRecord: (payload) => http.post('/patient/health-records', payload),
  deleteHealthRecord: (id) => http.delete(`/patient/health-records/${id}`),
  healthTrends: (query) => http.get('/patient/health-records/trends', query),

  listReports: () => http.get('/patient/reports'),
  getReport: (id) => http.get(`/patient/reports/${id}`),
  listMedicalRecords: () => http.get('/patient/medical-records'),
  getMedicalRecord: (id) => http.get(`/patient/medical-records/${id}`),

  listFavorites: (query) => http.get('/patient/center/favorites', query),
  addFavorite: (payload) => http.post('/patient/center/favorites', payload),
  removeFavorite: (id) => http.delete(`/patient/center/favorites/${id}`),
  listNotifications: (query) => http.get('/patient/center/notifications', query),
  markNotificationRead: (id) => http.post(`/patient/center/notifications/${id}/read`),
  markAllNotificationsRead: () => http.post('/patient/center/notifications/read-all'),
  summary: () => http.get('/patient/center/summary'),
  cancelAccount: (payload) => http.post('/patient/center/account/cancel', payload),
}

export const knowledgeApi = {
  search: (query) => http.get('/knowledge/search', query),
  categories: () => http.get('/knowledge/categories'),
  detail: (id) => http.get(`/knowledge/${id}`),
}

export const doctorApi = {
  stats: () => http.get('/doctor/workbench/stats'),
  pending: (query) => http.get('/doctor/workbench/pending', query),
  processing: () => http.get('/doctor/workbench/processing'),
  consultation: (id) => http.get(`/doctor/consultations/${id}`),
  accept: (id) => http.post(`/doctor/consultations/${id}/accept`),
  diagnosis: (id) => http.get(`/doctor/consultations/${id}/diagnosis`),

  getRecord: (consultationId) => http.get(`/doctor/consultations/${consultationId}/record`),
  draftRecord: (consultationId) => http.post(`/doctor/consultations/${consultationId}/record/draft`),
  saveRecord: (consultationId, payload) => http.put(`/doctor/consultations/${consultationId}/record`, payload),
  recordHistory: (consultationId) => http.get(`/doctor/consultations/${consultationId}/record/history`),

  getProfile: () => http.get('/doctor/settings/profile'),
  updateProfile: (payload) => http.put('/doctor/settings/profile', payload),
  updateWorkStatus: (payload) => http.put('/doctor/settings/work-status', payload),
  departments: () => http.get('/doctor/settings/departments'),
}

export const adminApi = {
  dashboard: (query) => http.get('/admin/dashboard/overview', query),

  users: (query) => http.get('/admin/users', query),
  user: (id) => http.get(`/admin/users/${id}`),
  createStaff: (payload) => http.post('/admin/users/staff', payload),
  updateUserStatus: (id, payload) => http.put(`/admin/users/${id}/status`, payload),
  resetUserPassword: (id) => http.post(`/admin/users/${id}/reset-password`),
  updateUserDepartment: (id, payload) => http.put(`/admin/users/${id}/department`, payload),

  knowledgeList: (query) => http.get('/admin/knowledge', query),
  knowledgeCategories: () => http.get('/admin/knowledge/categories'),
  createCategory: (payload) => http.post('/admin/knowledge/categories', payload),
  updateCategory: (id, payload) => http.put(`/admin/knowledge/categories/${id}`, payload),
  deleteCategory: (id) => http.delete(`/admin/knowledge/categories/${id}`),
  knowledgeDetail: (id) => http.get(`/admin/knowledge/${id}`),
  createKnowledge: (payload) => http.post('/admin/knowledge', payload),
  updateKnowledge: (id, payload) => http.put(`/admin/knowledge/${id}`, payload),
  reviewKnowledge: (id, payload) => http.post(`/admin/knowledge/${id}/review`, payload),
  deleteKnowledge: (id) => http.delete(`/admin/knowledge/${id}`),

  monitorOverview: (query) => http.get('/admin/monitor/overview', query),
  calls: (query) => http.get('/admin/monitor/calls', query),
  callDetail: (id) => http.get(`/admin/monitor/calls/${id}`),
  sample: () => http.get('/admin/monitor/sample'),
  reviewCall: (id, payload) => http.post(`/admin/monitor/calls/${id}/review`, payload),
  quality: (query) => http.get('/admin/monitor/quality', query),
  badCases: (query) => http.get('/admin/monitor/bad-cases', query),
  createBadCase: (payload) => http.post('/admin/monitor/bad-cases', payload),
  resolveBadCase: (id) => http.post(`/admin/monitor/bad-cases/${id}/resolve`),

  configs: () => http.get('/admin/settings/configs'),
  updateConfig: (key, payload) => http.put(`/admin/settings/configs/${encodeURIComponent(key)}`, payload),
  roles: () => http.get('/admin/settings/roles'),
  permissions: () => http.get('/admin/settings/permissions'),
  updateRolePermissions: (code, payload) => http.put(`/admin/settings/roles/${code}/permissions`, payload),
  models: () => http.get('/admin/settings/models'),
  updateModel: (id, payload) => http.put(`/admin/settings/models/${id}`, payload),
  updateDemoMode: (payload) => http.put('/admin/settings/demo-mode', payload),

  auditLogs: (query) => http.get('/admin/audit-logs', query),
}
