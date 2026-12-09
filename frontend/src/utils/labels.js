const dictionaries = {
  role: {
    patient: { label: '患者', tone: 'info' },
    doctor: { label: '医生', tone: 'accent' },
    admin: { label: '管理员', tone: 'warn' },
  },
  userStatus: {
    active: { label: '正常', tone: 'success' },
    disabled: { label: '已禁用', tone: 'danger' },
    deleted: { label: '已注销', tone: 'muted' },
  },
  consultationStatus: {
    draft: { label: '草稿', tone: 'muted' },
    in_progress: { label: '进行中', tone: 'info' },
    pending: { label: '待处理', tone: 'warn' },
    processing: { label: '处理中', tone: 'accent' },
    completed: { label: '已完成', tone: 'success' },
    closed: { label: '已关闭', tone: 'muted' },
  },
  risk: {
    low: { label: '低风险', tone: 'success' },
    medium: { label: '中风险', tone: 'warn' },
    high: { label: '高风险', tone: 'danger' },
  },
  severity: {
    mild: { label: '轻微', tone: 'success' },
    moderate: { label: '中等', tone: 'warn' },
    severe: { label: '严重', tone: 'danger' },
  },
  gender: {
    female: '女',
    male: '男',
    other: '其他',
    unknown: '未知',
  },
  knowledgeStatus: {
    pending: { label: '待审核', tone: 'warn' },
    published: { label: '已发布', tone: 'success' },
    rejected: { label: '已驳回', tone: 'danger' },
    offline: { label: '已下架', tone: 'muted' },
    deleted: { label: '已删除', tone: 'muted' },
  },
  recordStatus: {
    draft: { label: '草稿', tone: 'warn' },
    published: { label: '已发布', tone: 'success' },
  },
  reportStatus: {
    uploaded: { label: '待解读', tone: 'warn' },
    interpreted: { label: '已解读', tone: 'success' },
  },
  workStatus: {
    online: { label: '接诊中', tone: 'success' },
    offline: { label: '已离线', tone: 'muted' },
  },
  callStatus: {
    success: { label: '成功', tone: 'success' },
    failed: { label: '失败', tone: 'danger' },
    degraded: { label: '降级', tone: 'warn' },
  },
  badCaseStatus: {
    open: { label: '待处理', tone: 'warn' },
    resolved: { label: '已解决', tone: 'success' },
  },
  auditResult: {
    success: { label: '成功', tone: 'success' },
    failure: { label: '失败', tone: 'danger' },
  },
  consultType: {
    disease: '疾病问答',
    medication: '用药指导',
    report: '报告解读',
  },
  metricType: {
    blood_pressure: '血压',
    blood_glucose: '血糖',
    weight: '体重',
    temperature: '体温',
    heart_rate: '心率',
    other: '其他',
  },
  favoriteType: {
    knowledge: '知识',
    health_consultation: '健康咨询',
    medical_record: '病历',
  },
}

export function labelOf(group, value) {
  const item = dictionaries[group]?.[value]
  if (item === undefined) return value ?? '—'
  return typeof item === 'string' ? item : item.label
}

export function toneOf(group, value) {
  const item = dictionaries[group]?.[value]
  return typeof item === 'object' ? item.tone : 'muted'
}

export const metricUnits = {
  blood_pressure: 'mmHg',
  blood_glucose: 'mmol/L',
  weight: 'kg',
  temperature: '℃',
  heart_rate: '次/分',
  other: '',
}

export const KNOWLEDGE_ACTIONS = {
  approve: '审核通过',
  reject: '驳回',
  offline: '下架',
  resubmit: '重新提交',
}
