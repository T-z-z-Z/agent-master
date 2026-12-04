/* 澄明医疗 · 演示数据
   全部为虚构数据，仅用于 UI 原型演示。 */

window.MOCK = {
  patient: {
    id: 'P-1027',
    name: '林知夏',
    gender: '女',
    age: 29,
    phone: '138****2046',
    height: '164 cm',
    weight: '52.4 kg',
    allergies: '青霉素过敏',
    history: '轻度贫血（2024 年确诊）',
    account: 'patient@demo',
    avatar: '林'
  },
  doctor: {
    id: 'D-031',
    name: '周砚',
    dept: '呼吸内科',
    title: '主治医师',
    intro: '擅长呼吸道感染、慢性咳嗽与哮喘的规范化诊治。',
    account: 'doctor@demo',
    avatar: '周',
    online: true
  },
  admin: {
    name: '陈默',
    role: '超级管理员',
    account: 'admin@demo',
    avatar: '陈'
  },

  vitals: [
    { label: '血压', value: '118/76', unit: 'mmHg', delta: '较上周 -2', tone: 'mint', spark: [78, 80, 79, 77, 76, 76, 75] },
    { label: '空腹血糖', value: '5.2', unit: 'mmol/L', delta: '正常范围', tone: 'mint', spark: [5.4, 5.3, 5.1, 5.2, 5.4, 5.2, 5.2] },
    { label: '体温', value: '36.6', unit: '°C', delta: '今日 08:20', tone: 'blue', spark: [36.8, 37.1, 37.4, 37.2, 36.9, 36.7, 36.6] },
    { label: '静息心率', value: '72', unit: 'bpm', delta: '平稳', tone: 'mint', spark: [74, 73, 75, 72, 71, 73, 72] }
  ],

  bpTrend: [
    { label: '11-21', value: 122 }, { label: '11-22', value: 119 }, { label: '11-23', value: 121 },
    { label: '11-24', value: 117 }, { label: '11-25', value: 116 }, { label: '11-26', value: 119 },
    { label: '11-27', value: 118 }, { label: '11-28', value: 115 }, { label: '11-29', value: 117 },
    { label: '11-30', value: 120 }, { label: '12-01', value: 118 }, { label: '12-02', value: 116 },
    { label: '12-03', value: 117 }, { label: '12-04', value: 118 }
  ],

  consultations: [
    {
      id: 'C-2041', patient: '林知夏', age: 29, gender: '女', dept: '呼吸内科',
      status: '待处理', risk: '中', time: '12-04 09:12', wait: '18 分钟',
      chief: '咳嗽伴低热 3 天', doctor: '—',
      summary: '青年女性，咳嗽伴低热 3 天，夜间加重，少量白痰，无胸闷气促；青霉素过敏，已服用止咳糖浆。'
    },
    {
      id: 'C-2038', patient: '林知夏', age: 29, gender: '女', dept: '呼吸内科',
      status: '已完成', risk: '低', time: '11-28 15:40', wait: '—',
      chief: '咽痛伴鼻塞 2 天', doctor: '周砚',
      summary: '受凉后咽痛、鼻塞，无发热，咽部轻度充血，考虑病毒性上呼吸道感染。'
    },
    {
      id: 'C-2031', patient: '林知夏', age: 29, gender: '女', dept: '皮肤科',
      status: '已完成', risk: '低', time: '11-16 10:08', wait: '—',
      chief: '手腕皮疹伴瘙痒', doctor: '江照',
      summary: '接触新购金属表带后出现局部红斑、丘疹，考虑接触性皮炎。'
    },
    {
      id: 'C-2027', patient: '林知夏', age: 29, gender: '女', dept: '呼吸内科',
      status: '已关闭', risk: '低', time: '11-09 21:14', wait: '—',
      chief: '偶发干咳', doctor: '—',
      summary: '患者已撤回问诊，未提交医生复核。'
    },
    {
      id: 'C-2043', patient: '顾一舟', age: 54, gender: '男', dept: '呼吸内科',
      status: '待处理', risk: '高', time: '12-04 09:26', wait: '4 分钟',
      chief: '胸闷、气促 1 小时', doctor: '—',
      summary: '中年男性，突发胸闷气促 1 小时，伴冷汗，既往高血压史，需优先排除心血管急症。'
    },
    {
      id: 'C-2044', patient: '沈晚', age: 33, gender: '女', dept: '呼吸内科',
      status: '处理中', risk: '中', time: '12-04 09:31', wait: '—',
      chief: '发热伴咽痛 2 天', doctor: '周砚',
      summary: '发热 38.4℃，咽痛明显，无咳嗽咳痰，咽部充血，考虑急性咽炎。'
    },
    {
      id: 'C-2040', patient: '周予安', age: 8, gender: '男', dept: '儿科',
      status: '待处理', risk: '中', time: '12-04 08:52', wait: '38 分钟',
      chief: '发热伴皮疹 1 天', doctor: '—',
      summary: '儿童发热 38.9℃，躯干出现散在红色斑丘疹，精神尚可，需儿科评估。'
    },
    {
      id: 'C-2039', patient: '许棠', age: 41, gender: '女', dept: '心内科',
      status: '已完成', risk: '低', time: '12-03 16:20', wait: '—',
      chief: '心悸 3 天', doctor: '陆清和',
      summary: '阵发性心悸，动态心电图未见明显心律失常，建议规律作息并随访。'
    },
    {
      id: 'C-2020', patient: '林知夏', age: 29, gender: '女', dept: '心内科',
      status: '已完成', risk: '低', time: '08-19 14:10', wait: '—',
      chief: '体检报告解读', doctor: '陆清和',
      summary: '年度体检，血压与血常规基本正常，建议保持规律作息并定期复查。'
    }
  ],

  messages: [
    { from: 'ai', text: '你好，我是澄明 AI 问诊助手。请先告诉我最主要的不适，以及持续了多久。', time: '09:12' },
    { from: 'me', text: '最近三天一直咳嗽，还有点低烧，晚上咳得更厉害。', time: '09:13' },
    { from: 'ai', text: '了解了。请问体温大概多少？有没有咳痰、胸闷或呼吸困难？', time: '09:13' },
    { from: 'me', text: '昨天量是 37.8℃，有少量白痰，没有胸闷，呼吸正常。', time: '09:14' },
    { from: 'ai', text: '好的。再确认一下：你是否有药物过敏史，近期是否服用过药物？', time: '09:14' },
    { from: 'me', text: '青霉素过敏，吃了一次枇杷止咳糖浆。', time: '09:15' },
    { from: 'ai', text: '信息已足够。我正在整理症状摘要与就诊建议，你可以继续补充，或直接生成分析。', time: '09:15' }
  ],

  quickReplies: ['有少量白痰', '没有胸闷', '体温 37.8℃', '晚上咳得更厉害'],

  result: {
    summary: '青年女性，咳嗽伴低热 3 天，夜间加重，少量白痰，无胸闷气促；青霉素过敏，已服用止咳糖浆。',
    analysis: '以上表现更符合上呼吸道感染，需与急性支气管炎、流感早期鉴别。当前未发现呼吸困难、胸痛、意识改变等急症信号。',
    dept: '呼吸内科',
    urgency: '常规就诊 · 建议 24–48 小时内',
    risk: '中低',
    home: [
      '多饮温水，保证休息，避免熬夜与剧烈运动。',
      '每日早晚监测体温，记录咳嗽频率与痰液颜色。',
      '如体温持续超过 38.5℃ 或症状加重，及时线下就诊。'
    ],
    redflags: [
      '出现呼吸困难、明显胸痛或口唇发紫',
      '持续高热超过 3 天不退',
      '咯血、意识模糊或无法进食饮水'
    ]
  },

  knowledge: [
    {
      id: 'K-001', title: '上呼吸道感染的居家护理', category: '呼吸内科', status: '已发布',
      source: '项目组自写科普', updated: '12-03 14:20',
      summary: '上呼吸道感染多由病毒引起，以休息、补液和对症处理为主，抗生素并非必需。',
      keywords: ['上呼吸道感染', '咳嗽', '发热', '居家护理'],
      body: '上呼吸道感染常见症状包括鼻塞、流涕、咽痛、咳嗽和低热。多数为病毒感染，病程 5–7 天。居家护理以休息、补水、监测体温为主。出现持续高热、呼吸困难或症状超过一周未缓解时，应线下就诊。'
    },
    {
      id: 'K-002', title: '咳嗽超过两周需要做哪些检查', category: '呼吸内科', status: '已发布',
      source: '项目组自写科普', updated: '12-02 09:40',
      summary: '持续咳嗽超过两周属于慢性咳嗽，需要结合胸片、肺功能与过敏史进一步评估。',
      keywords: ['慢性咳嗽', '胸片', '肺功能'],
      body: '慢性咳嗽的常见原因包括咳嗽变异性哮喘、上气道咳嗽综合征、胃食管反流等。医生通常会结合病史、体格检查、胸片和肺功能进行判断。'
    },
    {
      id: 'K-003', title: '青霉素过敏人群用药注意事项', category: '药学', status: '已发布',
      source: '项目组自写科普', updated: '11-30 16:10',
      summary: '青霉素过敏者应主动告知医生过敏史，避免自行使用同类抗生素。',
      keywords: ['青霉素', '过敏', '抗生素'],
      body: '青霉素过敏可能表现为皮疹、瘙痒，严重时可出现呼吸困难。就诊时应主动告知过敏史，不自行购买或服用抗生素。具体用药需由医生评估。'
    },
    {
      id: 'K-004', title: '血常规报告怎么看', category: '检验科', status: '待审核',
      source: '上传文档 · 血常规科普.pdf', updated: '12-04 08:50',
      summary: '血常规主要关注白细胞、红细胞、血红蛋白和血小板四项指标。',
      keywords: ['血常规', '白细胞', '血红蛋白'],
      body: '血常规报告需结合参考区间解读。白细胞升高常见于感染，血红蛋白降低提示贫血可能，血小板异常需结合临床症状判断。'
    },
    {
      id: 'K-005', title: '儿童发热处理指南', category: '儿科', status: '已驳回',
      source: '上传文档 · 儿童发热.docx', updated: '12-02 11:05',
      summary: '儿童发热需结合精神状态与伴随症状判断，避免自行使用成人退热药。',
      keywords: ['儿童', '发热', '退热'],
      body: '儿童发热的处理需根据年龄、体温和精神状态综合判断。三个月以下婴儿发热应立即就医。'
    },
    {
      id: 'K-006', title: '高血压日常监测', category: '心内科', status: '已下架',
      source: '项目组自写科普', updated: '11-22 10:30',
      summary: '家庭血压监测应固定时间、固定体位，并记录晨起与睡前血压。',
      keywords: ['高血压', '血压监测'],
      body: '建议使用经过验证的上臂式电子血压计，测量前静坐 5 分钟，连续测量两次取平均值。'
    },
    {
      id: 'K-007', title: '急性咽炎的识别与护理', category: '耳鼻喉科', status: '已发布',
      source: '项目组自写科普', updated: '12-01 13:12',
      summary: '咽痛伴发热需关注吞咽困难与扁桃体化脓，必要时进行咽拭子检查。',
      keywords: ['咽炎', '咽痛', '发热'],
      body: '急性咽炎多由病毒或细菌感染引起。出现高热、吞咽困难或扁桃体脓性分泌物时，应及时就医。'
    },
    {
      id: 'K-008', title: '接触性皮炎的常见诱因', category: '皮肤科', status: '已发布',
      source: '项目组自写科普', updated: '11-18 15:44',
      summary: '金属、化妆品和清洁剂是常见诱因，脱离接触后多数可逐渐缓解。',
      keywords: ['接触性皮炎', '皮疹', '瘙痒'],
      body: '接触性皮炎表现为接触部位的红斑、丘疹和瘙痒。首先应脱离可疑接触物，必要时在医生指导下使用外用药物。'
    }
  ],

  cases: [
    { id: 'A-118', similarity: 92, chief: '咳嗽伴低热 3 天', key: '夜间咳嗽、少量白痰、无呼吸困难', diagnosis: '上呼吸道感染', dept: '呼吸内科', age: 27, gender: '女' },
    { id: 'A-094', similarity: 88, chief: '夜间咳嗽、白痰 5 天', key: '受凉后加重、咽部轻度充血', diagnosis: '急性支气管炎', dept: '呼吸内科', age: 31, gender: '男' },
    { id: 'A-071', similarity: 81, chief: '发热伴咽痛 2 天', key: '体温 38.2℃、咽痛明显、无咳嗽', diagnosis: '病毒性咽炎', dept: '呼吸内科', age: 25, gender: '女' }
  ],

  users: {
    patients: [
      { id: 'P-1027', name: '林知夏', account: 'patient@demo', status: '正常', joined: '2026-09-12', visits: 4 },
      { id: 'P-1031', name: '顾一舟', account: 'guyz@demo', status: '正常', joined: '2026-10-03', visits: 2 },
      { id: 'P-1044', name: '沈晚', account: 'shenwan@demo', status: '正常', joined: '2026-10-21', visits: 3 },
      { id: 'P-1052', name: '周予安', account: 'zhouya@demo', status: '正常', joined: '2026-11-02', visits: 1 },
      { id: 'P-1060', name: '许棠', account: 'xutang@demo', status: '禁用', joined: '2026-11-08', visits: 1 },
      { id: 'P-1068', name: '宋屿', account: 'songyu@demo', status: '正常', joined: '2026-11-19', visits: 0 }
    ],
    doctors: [
      { id: 'D-031', name: '周砚', account: 'doctor@demo', dept: '呼吸内科', title: '主治医师', status: '在线', done: 128 },
      { id: 'D-027', name: '陆清和', account: 'luqh@demo', dept: '心内科', title: '副主任医师', status: '在线', done: 96 },
      { id: 'D-044', name: '江照', account: 'jiangz@demo', dept: '皮肤科', title: '主治医师', status: '离线', done: 74 },
      { id: 'D-052', name: '温言', account: 'wenyan@demo', dept: '儿科', title: '住院医师', status: '在线', done: 51 }
    ]
  },

  model: {
    stats: {
      calls: 8642,
      success: '98.6%',
      avg: '1.8s',
      tokens: '86.4k',
      degraded: 12,
      failRate: '1.4%'
    },
    daily: [
      { label: '11-28', calls: 980, consults: 118 },
      { label: '11-29', calls: 1040, consults: 126 },
      { label: '11-30', calls: 1120, consults: 141 },
      { label: '12-01', calls: 1010, consults: 132 },
      { label: '12-02', calls: 1180, consults: 148 },
      { label: '12-03', calls: 1220, consults: 156 },
      { label: '12-04', calls: 1284, consults: 163 }
    ],
    tasks: [
      { name: '问诊对话', value: 3820, tone: 'mint' },
      { name: '症状分析', value: 1640, tone: 'blue' },
      { name: '健康咨询', value: 1260, tone: 'mint' },
      { name: '病历生成', value: 980, tone: 'amber' },
      { name: '知识分类', value: 642, tone: 'blue' },
      { name: '其他', value: 300, tone: 'muted' }
    ],
    samples: [
      { id: 'Q-8821', scene: '症状分析', score: 4.5, summary: '咳嗽伴低热 3 天，建议呼吸内科就诊，结构完整。', time: '09:14', redacted: '患者 A，29 岁，主诉咳嗽伴低热…' },
      { id: 'Q-8817', scene: '用药指导', score: 3.5, summary: '回答了注意事项，但未明确提示“请遵医嘱”。', time: '09:02', redacted: '患者 B，询问青霉素类用药…' },
      { id: 'Q-8810', scene: '病历生成', score: 5, summary: '主诉、现病史、诊断意见、医嘱四段完整。', time: '08:48', redacted: '患者 C，咽痛伴发热…' },
      { id: 'Q-8802', scene: '健康咨询', score: 4, summary: '命中知识库条目，来源标注清晰。', time: '08:31', redacted: '患者 D，询问高血压监测…' }
    ],
    badCases: [
      { id: 'B-021', scene: '用药指导', issue: '回答中出现了具体剂量建议', time: '12-03 17:22', status: '待处理' },
      { id: 'B-019', scene: '病历生成', issue: '现病史遗漏过敏史', time: '12-03 11:08', status: '已处理' }
    ]
  },

  ranking: [
    { name: '周砚', dept: '呼吸内科', done: 128, avg: '11 分钟' },
    { name: '陆清和', dept: '心内科', done: 96, avg: '14 分钟' },
    { name: '江照', dept: '皮肤科', done: 74, avg: '16 分钟' },
    { name: '温言', dept: '儿科', done: 51, avg: '18 分钟' }
  ],

  notifications: [
    { id: 'N-01', type: '医生回复', title: '周砚医生已回复你的问诊', body: '上呼吸道感染，建议多饮水并监测体温。', time: '11-28 16:05', read: false },
    { id: 'N-02', type: '审核结果', title: '你收藏的知识条目已更新', body: '《上呼吸道感染的居家护理》已更新护理建议。', time: '12-03 14:30', read: false },
    { id: 'N-03', type: '系统通知', title: '演示数据已初始化', body: '本次演示使用虚构数据，所有内容仅用于教学展示。', time: '12-04 08:00', read: true },
    { id: 'N-04', type: '医生回复', title: '江照医生已完成你的问诊', body: '接触性皮炎，建议脱离可疑接触物。', time: '11-16 10:42', read: true }
  ],

  favorites: [
    { id: 'F-01', type: '知识', title: '上呼吸道感染的居家护理', meta: '呼吸内科 · 科普', time: '12-03' },
    { id: 'F-02', type: '问答', title: '青霉素过敏人群如何选择抗生素？', meta: '健康咨询 · 用药指导', time: '11-30' },
    { id: 'F-03', type: '病历', title: '2026-11-28 呼吸内科门诊病历', meta: '周砚医生 · 已完成', time: '11-28' }
  ],

  templates: [
    { id: 'T-01', name: '呼吸内科标准病历', meta: '主诉 / 现病史 / 诊断意见 / 医嘱', active: true },
    { id: 'T-02', name: '上呼吸道感染模板', meta: '含居家护理与复诊提示', active: false },
    { id: 'T-03', name: '发热待查模板', meta: '含检查建议与风险提示', active: false }
  ],

  audit: [
    { time: '12-04 09:42', actor: '陈默', action: '审核通过知识条目', target: 'K-004 血常规报告怎么看', result: '成功' },
    { time: '12-04 09:15', actor: '陈默', action: '创建医生账号', target: '江照 · 皮肤科', result: '成功' },
    { time: '12-04 08:50', actor: '周砚', action: '完成问诊', target: 'C-2038 林知夏', result: '成功' },
    { time: '12-03 17:22', actor: '陈默', action: '标记坏例', target: 'B-021 用药指导', result: '成功' },
    { time: '12-03 14:20', actor: '陈默', action: '发布知识条目', target: 'K-001 上呼吸道感染的居家护理', result: '成功' },
    { time: '12-03 09:05', actor: '系统', action: '自动关闭超时问诊', target: 'C-2019 周予安', result: '成功' }
  ],

  departments: [
    { name: '呼吸内科', count: 486, pct: 38 },
    { name: '心内科', count: 272, pct: 21 },
    { name: '皮肤科', count: 198, pct: 15 },
    { name: '儿科', count: 176, pct: 14 },
    { name: '其他', count: 152, pct: 12 }
  ],

  riskSplit: [
    { label: '低风险', value: 62, color: '#6fe3c4' },
    { label: '中风险', value: 31, color: '#f0b36a' },
    { label: '高风险', value: 7, color: '#f07167' }
  ],

  hourly: [
    { label: '08', value: 3 }, { label: '09', value: 6 }, { label: '10', value: 8 },
    { label: '11', value: 5 }, { label: '12', value: 2 }, { label: '13', value: 4 },
    { label: '14', value: 7 }, { label: '15', value: 6 }, { label: '16', value: 3 }
  ]
};

/* ---------- 全局演示状态 ---------- */

window.store = Vue.reactive({
  toasts: [],
  demoMode: false,
  doctorOnline: true,
  submitted: false,
  recordSaved: false,
  selectedConsultationId: 'C-2041',
  consultations: JSON.parse(JSON.stringify(window.MOCK.consultations)),
  knowledge: JSON.parse(JSON.stringify(window.MOCK.knowledge)),
  users: JSON.parse(JSON.stringify(window.MOCK.users)),
  notifications: JSON.parse(JSON.stringify(window.MOCK.notifications)),
  favorites: JSON.parse(JSON.stringify(window.MOCK.favorites)),
  knowledgeFilter: '全部',
  qualityScores: {}
});

window.toast = function (message, tone) {
  var id = 'T-' + Date.now() + '-' + Math.random().toString(16).slice(2);
  window.store.toasts.push({ id: id, message: message, tone: tone || 'mint' });
  window.setTimeout(function () {
    var i = window.store.toasts.findIndex(function (t) { return t.id === id; });
    if (i > -1) window.store.toasts.splice(i, 1);
  }, 3000);
};

window.go = function (path) {
  window.location.hash = '#' + path;
};

window.findConsultation = function (id) {
  return window.store.consultations.find(function (c) { return c.id === id; }) || window.store.consultations[0];
};

window.statusTone = function (status) {
  if (status === '已完成') return 'mint';
  if (status === '待处理') return 'amber';
  if (status === '处理中') return 'blue';
  return 'muted';
};

window.riskTone = function (risk) {
  if (risk === '高') return 'coral';
  if (risk === '中') return 'amber';
  return 'mint';
};

window.knowledgeTone = function (status) {
  if (status === '已发布') return 'mint';
  if (status === '待审核') return 'amber';
  if (status === '已驳回') return 'coral';
  return 'muted';
};

/* 页面注册表：页面脚本在 app.js 之前加载 */
window.PAGES = window.PAGES || {};
window.registerPage = function (name, component) {
  window.PAGES[name] = component;
};
