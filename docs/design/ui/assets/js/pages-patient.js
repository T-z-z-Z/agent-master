/* 澄明医疗 · 患者端页面 */
(function () {
  var ref = Vue.ref;
  var computed = Vue.computed;
  var nextTick = Vue.nextTick;
  var go = window.go;
  var toast = window.toast;

  function nowTime() {
    var d = new Date();
    return String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');
  }

  /* ---------- 入口 / 登录 ---------- */

  window.registerPage('EntryPage', {
    setup: function () {
      var activeRole = ref('patient');
      var roles = [
        { id: 'patient', label: '患者端', name: '林知夏', desc: '29 岁 · 呼吸内科随访', account: 'patient@demo', avatar: '林', home: '/patient/home' },
        { id: 'doctor', label: '医生端', name: '周砚', desc: '呼吸内科 · 主治医师', account: 'doctor@demo', avatar: '周', home: '/doctor/workbench' },
        { id: 'admin', label: '管理端', name: '陈默', desc: '超级管理员 · 内容与运营', account: 'admin@demo', avatar: '陈', home: '/admin/dashboard' }
      ];
      var roleInfo = computed(function () {
        return roles.find(function (r) { return r.id === activeRole.value; });
      });
      function enter() {
        toast('已进入' + roleInfo.value.label + '演示', 'mint');
        go(roleInfo.value.home);
      }
      return {
        activeRole: activeRole,
        roles: roles,
        roleInfo: roleInfo,
        enter: enter,
        go: go
      };
    },
    template:
      '<div class="entry">' +
        '<section class="entry-left">' +
          '<div class="entry-brand">' +
            '<div class="mark">澄</div>' +
            '<div><strong>澄明医疗</strong><span>CHENGMING HEALTH</span></div>' +
          '</div>' +
          '<div class="entry-hero">' +
            '<p class="entry-kicker">AI 辅助 · 医生把关</p>' +
            '<h1>让每一次问诊，<br>都有医生的判断在后面。</h1>' +
            '<p class="entry-sub">从症状采集到病历归档，澄明把 AI 的速度与医生的判断放在同一条临床路径上。患者得到清晰的下一步，医生拿到完整的上下文。</p>' +
          '</div>' +
          '<div class="entry-vital panel panel--notched">' +
            '<div class="vital-head"><span>实时问诊节律</span><span class="live"><i></i>LIVE</span></div>' +
            '<EcgLine :height="112"></EcgLine>' +
            '<div class="vital-foot"><span>今日已完成 1,284 次问诊</span><span>36 位医生在线</span><span>平均响应 1.8s</span></div>' +
          '</div>' +
          '<div class="entry-meta">教学演示系统 · 所有患者、医生与病历数据均为虚构</div>' +
        '</section>' +
        '<section class="entry-right">' +
          '<div class="login-card panel">' +
            '<div class="login-title">进入演示</div>' +
            '<div class="login-sub">选择一个角色，使用预置演示账号进入。</div>' +
            '<div class="role-tabs">' +
              '<button v-for="r in roles" :key="r.id" :class="{active: activeRole === r.id}" @click="activeRole = r.id">{{ r.label }}</button>' +
            '</div>' +
            '<div class="login-account">' +
              '<Avatar :text="roleInfo.avatar" :size="44" :tone="roleInfo.id === \'doctor\' ? \'mint\' : \'\'"></Avatar>' +
              '<div><strong>{{ roleInfo.name }}</strong><span>{{ roleInfo.desc }}</span></div>' +
            '</div>' +
            '<label class="field"><span>演示账号</span><input :value="roleInfo.account" readonly></label>' +
            '<label class="field"><span>密码</span><input type="password" value="demo1234" readonly></label>' +
            '<button class="btn btn-primary btn-block" @click="enter">进入{{ roleInfo.label }}</button>' +
            '<div class="login-hint">账号已预填，点击即可进入。切换角色会加载对应端的演示数据。</div>' +
          '</div>' +
          '<p class="entry-disclaimer">本平台为教学演示系统。AI 生成内容仅供参考，不能替代执业医师的诊断与治疗。</p>' +
        '</section>' +
      '</div>'
  });

  /* ---------- 患者首页 ---------- */

  window.registerPage('PatientHome', {
    setup: function () {
      var patient = window.MOCK.patient;
      var vitals = window.MOCK.vitals;
      var consultations = computed(function () {
        return window.store.consultations.filter(function (c) { return c.patient === '林知夏'; });
      });
      var active = computed(function () {
        return consultations.value.find(function (c) { return c.status === '待处理'; }) || consultations.value[0];
      });
      var recent = computed(function () { return consultations.value.slice(0, 4); });
      var knowledge = computed(function () {
        return window.store.knowledge.filter(function (k) { return k.status === '已发布'; }).slice(0, 2);
      });
      function openActive() { go('/patient/consult'); }
      return {
        patient: patient,
        vitals: vitals,
        consultations: consultations,
        active: active,
        recent: recent,
        knowledge: knowledge,
        openActive: openActive,
        statusTone: window.statusTone,
        go: go
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>上午好，{{ patient.name }}</h2><p class="sub">今天感觉怎么样？有不舒服的地方，可以先和我说说。</p></div>' +
          '<div class="page-head-actions">' +
            '<button class="btn btn-ghost" @click="go(\'/patient/archive\')"><Icon name="archive"></Icon>查看档案</button>' +
            '<button class="btn btn-primary" @click="go(\'/patient/consult\')"><Icon name="pulse"></Icon>发起问诊</button>' +
          '</div>' +
        '</div>' +
        '<div class="patient-home-grid">' +
          '<div class="stack">' +
            '<Panel accent notched class="hero-consult">' +
              '<div class="hero-consult-top">' +
                '<div>' +
                  '<div class="hero-eyebrow"><span class="live"><i></i>进行中</span><span class="muted tiny">C-2041 · 12-04 09:12</span></div>' +
                  '<h3>咳嗽伴低热 3 天</h3>' +
                  '<p class="text-2">AI 已完成症状采集，建议前往呼吸内科。你可以继续补充，或直接生成分析。</p>' +
                '</div>' +
                '<RiskTag risk="中"></RiskTag>' +
              '</div>' +
              '<div class="hero-consult-meta">' +
                '<span><Icon name="clock" :size="14"></Icon>等待医生复核</span>' +
                '<span><Icon name="shield" :size="14"></Icon>已授权接诊医生查看本单</span>' +
              '</div>' +
              '<div class="hero-actions">' +
                '<button class="btn btn-primary" @click="openActive">继续问诊</button>' +
                '<button class="btn btn-ghost" @click="go(\'/patient/result\')">查看建议</button>' +
              '</div>' +
              '<EcgLine :height="54" muted class="hero-ecg"></EcgLine>' +
            '</Panel>' +
            '<div class="quick-grid">' +
              '<button class="quick-action" @click="go(\'/patient/consult\')"><Icon name="pulse"></Icon><span>智能问诊</span><small>多轮症状采集</small></button>' +
              '<button class="quick-action" @click="go(\'/patient/health\')"><Icon name="chat"></Icon><span>健康咨询</span><small>疾病与用药科普</small></button>' +
              '<button class="quick-action" @click="go(\'/patient/archive\')"><Icon name="archive"></Icon><span>健康档案</span><small>病历与检查报告</small></button>' +
              '<button class="quick-action" @click="go(\'/patient/profile\')"><Icon name="star"></Icon><span>我的收藏</span><small>常见问题与知识</small></button>' +
            '</div>' +
            '<Panel title="最近问诊" sub="按时间倒序 · 仅显示本人记录">' +
              '<template #actions><button class="link" @click="go(\'/patient/history\')">全部记录</button></template>' +
              '<div class="timeline">' +
                '<button v-for="c in recent" :key="c.id" class="timeline-item" @click="go(\'/patient/history\')">' +
                  '<span class="timeline-rail"><i :class="\'tone-\' + statusTone(c.status)"></i></span>' +
                  '<span class="timeline-main"><strong>{{ c.chief }}</strong><small>{{ c.dept }} · {{ c.time }} {{ c.doctor !== \'—\' ? \'· \' + c.doctor : \'\' }}</small></span>' +
                  '<StatusTag :status="c.status"></StatusTag>' +
                '</button>' +
              '</div>' +
            '</Panel>' +
          '</div>' +
          '<aside class="stack">' +
            '<Panel title="健康快照" sub="最近一次记录 · 虚构数据">' +
              '<div class="health-mini-grid">' +
                '<div class="health-mini" v-for="v in vitals" :key="v.label">' +
                  '<span class="muted tiny">{{ v.label }}</span>' +
                  '<strong class="mono">{{ v.value }}<small>{{ v.unit }}</small></strong>' +
                  '<Sparkline :data="v.spark" :tone="v.tone"></Sparkline>' +
                '</div>' +
              '</div>' +
            '</Panel>' +
            '<Panel title="今日提醒">' +
              '<div class="reminder-list">' +
                '<div class="reminder"><span class="reminder-time mono">09:30</span><div><strong>监测体温</strong><small>记录早晚体温与咳嗽情况</small></div></div>' +
                '<div class="reminder"><span class="reminder-time mono">20:00</span><div><strong>补充水分</strong><small>少量多次饮水，避免熬夜</small></div></div>' +
              '</div>' +
            '</Panel>' +
            '<Panel title="为你推荐" sub="已审核的科普内容">' +
              '<div class="knowledge-mini">' +
                '<button v-for="k in knowledge" :key="k.id" @click="go(\'/patient/health\')">' +
                  '<span class="tag tag-mint">{{ k.category }}</span>' +
                  '<strong>{{ k.title }}</strong>' +
                  '<small>{{ k.summary }}</small>' +
                '</button>' +
              '</div>' +
            '</Panel>' +
          '</aside>' +
        '</div>' +
        '<div class="disclaimer" style="margin-top:18px"><Icon name="info"></Icon><span>本平台为教学演示系统，AI 生成内容仅供参考，不能替代执业医师的诊断与治疗。</span></div>' +
      '</div>'
  });

  /* ---------- 智能问诊 ---------- */

  window.registerPage('PatientConsult', {
    setup: function () {
      var messages = ref(JSON.parse(JSON.stringify(window.MOCK.messages)));
      var input = ref('');
      var typing = ref(false);
      var body = ref(null);
      var slots = ref([
        { label: '主诉', value: '咳嗽、低热', done: true },
        { label: '持续时间', value: '3 天', done: true },
        { label: '体温', value: '37.8℃', done: true },
        { label: '伴随症状', value: '少量白痰', done: true },
        { label: '过敏史', value: '青霉素过敏', done: true },
        { label: '用药情况', value: '止咳糖浆', done: false }
      ]);
      var progress = computed(function () {
        var done = slots.value.filter(function (s) { return s.done; }).length;
        return Math.round((done / slots.value.length) * 100);
      });
      var aiReplies = [
        '我记录一下。请问有没有胸闷、气短或呼吸困难？',
        '了解了。最近是否接触过发热或咳嗽的人？',
        '好的。症状在夜间是否更明显？我再确认一下用药情况。'
      ];
      function scroll() {
        nextTick(function () {
          if (body.value) body.value.scrollTop = body.value.scrollHeight;
        });
      }
      function send() {
        var text = input.value.trim();
        if (!text || typing.value) return;
        messages.value.push({ from: 'me', text: text, time: nowTime() });
        input.value = '';
        slots.value.forEach(function (s) { s.done = true; });
        typing.value = true;
        scroll();
        var userCount = messages.value.filter(function (m) { return m.from === 'me'; }).length;
        window.setTimeout(function () {
          typing.value = false;
          messages.value.push({ from: 'ai', text: aiReplies[Math.min(userCount - 4, aiReplies.length - 1)] || '信息已足够。你可以继续补充，或直接生成分析。', time: nowTime() });
          scroll();
        }, 900);
      }
      function useQuick(text) { input.value = text; }
      function generate() { go('/patient/result'); }
      return {
        messages: messages,
        input: input,
        typing: typing,
        body: body,
        slots: slots,
        progress: progress,
        quickReplies: window.MOCK.quickReplies,
        send: send,
        useQuick: useQuick,
        generate: generate,
        go: go
      };
    },
    mounted: function () {
      var self = this;
      nextTick(function () {
        if (self.body) self.body.scrollTop = self.body.scrollHeight;
      });
    },
    template:
      '<div class="consult-layout">' +
        '<section class="consult-main panel">' +
          '<div class="consult-head">' +
            '<div><div class="panel-title">智能问诊</div><div class="panel-sub">C-2041 · 林知夏 · 呼吸内科</div></div>' +
            '<div class="consult-head-tags"><Tag tone="mint" dot>进行中</Tag><Tag tone="amber" dot>演示模式</Tag></div>' +
          '</div>' +
          '<div class="chat-body" ref="body">' +
            '<div v-for="(m, i) in messages" :key="i" class="msg" :class="\'msg-\' + m.from">' +
              '<Avatar v-if="m.from === \'ai\'" text="澄" :size="30" tone="mint"></Avatar>' +
              '<div class="msg-content">' +
                '<div class="bubble">{{ m.text }}</div>' +
                '<time class="tiny muted">{{ m.time }}</time>' +
              '</div>' +
              '<Avatar v-if="m.from === \'me\'" text="林" :size="30"></Avatar>' +
            '</div>' +
            '<div v-if="typing" class="msg msg-ai">' +
              '<Avatar text="澄" :size="30" tone="mint"></Avatar>' +
              '<div class="msg-content"><div class="bubble typing"><i></i><i></i><i></i></div></div>' +
            '</div>' +
          '</div>' +
          '<div class="quick-replies">' +
            '<button v-for="q in quickReplies" :key="q" @click="useQuick(q)">{{ q }}</button>' +
          '</div>' +
          '<div class="chat-input">' +
            '<input v-model="input" @keyup.enter="send" placeholder="描述你的症状，或补充医生需要的信息…">' +
            '<button class="btn btn-primary" @click="send" :disabled="typing">发送</button>' +
          '</div>' +
        '</section>' +
        '<aside class="consult-side stack">' +
          '<Panel title="症状采集" :sub="\'已完成 \' + progress + \'%\'">' +
            '<template #actions><span class="mono tiny muted">{{ progress }}%</span></template>' +
            '<div class="progress-track"><div class="progress-fill" :style="{width: progress + \'%\'}"></div></div>' +
            '<div class="slot-list">' +
              '<div v-for="s in slots" :key="s.label" class="slot-item" :class="{done: s.done}">' +
                '<span class="slot-check"><Icon :name="s.done ? \'check\' : \'plus\'" :size="12"></Icon></span>' +
                '<div><strong>{{ s.label }}</strong><small>{{ s.value }}</small></div>' +
              '</div>' +
            '</div>' +
            '<button class="btn btn-primary btn-block" @click="generate">生成分析</button>' +
          '</Panel>' +
          '<Panel title="风险提示">' +
            '<div class="notice"><Icon name="shield"></Icon><span>当前未发现呼吸困难、胸痛等红旗症状。如出现上述情况，请立即线下就医。</span></div>' +
          '</Panel>' +
          '<div class="disclaimer"><Icon name="info"></Icon><span>AI 建议仅供参考，不能替代医生诊断。提交复核即授权接诊医生查看本单资料。</span></div>' +
        '</aside>' +
      '</div>'
  });

  /* ---------- 问诊建议 ---------- */

  window.registerPage('PatientResult', {
    setup: function () {
      var result = window.MOCK.result;
      var dept = ref(result.dept);
      var confirmOpen = ref(false);
      var submitted = computed(function () { return window.store.submitted; });
      function askSubmit() {
        if (submitted.value) return;
        confirmOpen.value = true;
      }
      function confirmSubmit() {
        window.store.submitted = true;
        confirmOpen.value = false;
        toast('问诊单已提交至呼吸内科，等待医生接诊', 'mint');
        window.setTimeout(function () { go('/patient/history'); }, 600);
      }
      return {
        result: result,
        dept: dept,
        confirmOpen: confirmOpen,
        submitted: submitted,
        askSubmit: askSubmit,
        confirmSubmit: confirmSubmit,
        go: go
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>问诊建议</h2><p class="sub">AI 已根据本轮对话生成结构化摘要，请确认后再决定是否提交医生复核。</p></div>' +
          '<div class="page-head-actions">' +
            '<button class="btn btn-ghost" @click="go(\'/patient/consult\')"><Icon name="chat"></Icon>返回对话</button>' +
            '<button class="btn btn-primary" @click="askSubmit" :disabled="submitted">' +
              '<Icon :name="submitted ? \'check\' : \'arrow\'"></Icon>{{ submitted ? \'已提交复核\' : \'提交医生复核\' }}' +
            '</button>' +
          '</div>' +
        '</div>' +
        '<div class="result-banner panel panel--accent">' +
          '<div class="result-banner-main">' +
            '<span class="tag tag-amber"><i class="dot"></i>风险等级 {{ result.risk }}</span>' +
            '<h3>建议就诊：{{ dept }}</h3>' +
            '<p>{{ result.urgency }}</p>' +
          '</div>' +
          '<div class="result-banner-side"><span class="mono">C-2041</span><small>生成于 09:16 · 基于 7 轮对话</small></div>' +
        '</div>' +
        '<div class="result-grid">' +
          '<div class="stack">' +
            '<Panel title="症状摘要"><p class="lead-text">{{ result.summary }}</p></Panel>' +
            '<Panel title="分析">' +
              '<p class="lead-text">{{ result.analysis }}</p>' +
              '<div class="notice notice--amber" style="margin-top:12px"><Icon name="alert"></Icon><span>当前结论不等同于诊断。若症状加重或出现红旗信号，请立即线下就医。</span></div>' +
            '</Panel>' +
            '<Panel title="居家观察建议">' +
              '<ul class="check-list"><li v-for="item in result.home" :key="item"><Icon name="check" :size="14"></Icon><span>{{ item }}</span></li></ul>' +
            '</Panel>' +
            '<Panel title="需要立即就医的信号">' +
              '<ul class="check-list check-list--alert"><li v-for="item in result.redflags" :key="item"><Icon name="alert" :size="14"></Icon><span>{{ item }}</span></li></ul>' +
            '</Panel>' +
          '</div>' +
          '<aside class="stack">' +
            '<Panel title="提交医生复核" sub="提交后进入所选科室待处理池">' +
              '<label class="field"><span>最终科室</span><select v-model="dept"><option>呼吸内科</option><option>全科医学科</option><option>感染科</option></select></label>' +
              '<div class="notice" style="margin-top:12px"><Icon name="shield"></Icon><span>提交即授权接诊医生查看本单对话、症状摘要及本次问诊相关的过敏史与既往史。</span></div>' +
              '<button class="btn btn-primary btn-block" style="margin-top:14px" @click="askSubmit" :disabled="submitted">{{ submitted ? \'已提交，等待接诊\' : \'确认提交\' }}</button>' +
              '<button class="link" style="margin-top:10px;display:block;text-align:center" @click="go(\'/doctor/workbench\')">切换到医生端查看</button>' +
            '</Panel>' +
            '<Panel title="AI 免责声明">' +
              '<p class="small muted">本建议由演示模型生成，仅用于教学展示，不构成诊断、处方或治疗意见。</p>' +
            '</Panel>' +
          '</aside>' +
        '</div>' +
        '<Modal :open="confirmOpen" title="提交医生复核" sub="请确认科室与授权范围" @close="confirmOpen = false">' +
          '<p class="lead-text">将把本次问诊单提交至 <strong style="color: var(--mint)">{{ dept }}</strong>。接诊医生可查看本单对话、症状摘要与本次问诊相关的健康信息。</p>' +
          '<div class="notice notice--amber" style="margin-top:12px"><Icon name="alert"></Icon><span>提交后患者不能继续修改对话内容，撤回仅限待处理状态。</span></div>' +
          '<template #footer>' +
            '<button class="btn btn-ghost" @click="confirmOpen = false">取消</button>' +
            '<button class="btn btn-primary" @click="confirmSubmit">确认提交</button>' +
          '</template>' +
        '</Modal>' +
      '</div>'
  });

  /* ---------- 问诊记录 ---------- */

  window.registerPage('PatientHistory', {
    setup: function () {
      var filter = ref('全部');
      var tabs = ['全部', '待处理', '已完成', '已关闭'];
      var list = computed(function () {
        var all = window.store.consultations.filter(function (c) { return c.patient === '林知夏'; });
        if (filter.value === '全部') return all;
        return all.filter(function (c) { return c.status === filter.value; });
      });
      var totalCount = computed(function () { return list.value.length; });
      var pendingCount = computed(function () {
        return list.value.filter(function (c) { return c.status === '待处理'; }).length;
      });
      var doneCount = computed(function () {
        return list.value.filter(function (c) { return c.status === '已完成'; }).length;
      });
      function open(c) {
        window.store.selectedConsultationId = c.id;
        go('/patient/result');
      }
      return {
        filter: filter, tabs: tabs, list: list, open: open,
        totalCount: totalCount, pendingCount: pendingCount, doneCount: doneCount,
        go: go
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>问诊记录</h2><p class="sub">查看本人全部问诊单。已完成问诊会自动归入健康档案。</p></div>' +
          '<div class="page-head-actions"><button class="btn btn-primary" @click="go(\'/patient/consult\')"><Icon name="plus"></Icon>新建问诊</button></div>' +
        '</div>' +
        '<div class="history-layout">' +
          '<section class="stack">' +
            '<div class="tabs"><button v-for="t in tabs" :key="t" :class="{active: filter === t}" @click="filter = t">{{ t }}</button></div>' +
            '<div class="history-list">' +
              '<button v-for="c in list" :key="c.id" class="history-card" @click="open(c)">' +
                '<div class="history-card-main">' +
                  '<div class="history-card-top"><span class="mono muted tiny">{{ c.id }}</span><StatusTag :status="c.status"></StatusTag></div>' +
                  '<strong>{{ c.chief }}</strong>' +
                  '<small>{{ c.dept }} · {{ c.time }} · {{ c.doctor !== \'—\' ? c.doctor : \'尚未接诊\' }}</small>' +
                '</div>' +
                '<RiskTag :risk="c.risk"></RiskTag>' +
                '<Icon name="chevron" :size="16" class="muted"></Icon>' +
              '</button>' +
              '<Empty v-if="!list.length" text="这个状态下还没有记录"></Empty>' +
            '</div>' +
          '</section>' +
          '<aside class="stack">' +
            '<Panel title="记录概览">' +
              '<div class="mini-stat-list">' +
                '<div><span>累计问诊</span><strong class="mono">{{ totalCount }}</strong></div>' +
                '<div><span>待处理</span><strong class="mono">{{ pendingCount }}</strong></div>' +
                '<div><span>已完成</span><strong class="mono">{{ doneCount }}</strong></div>' +
              '</div>' +
            '</Panel>' +
            '<Panel title="说明">' +
              '<p class="small muted">已完成问诊可在健康档案中查看病历。已关闭问诊仅保留只读记录，不进入档案。</p>' +
            '</Panel>' +
          '</aside>' +
        '</div>' +
      '</div>'
  });

  /* ---------- 健康咨询 ---------- */

  window.registerPage('PatientHealth', {
    setup: function () {
      var tab = ref('疾病知识');
      var tabs = ['疾病知识', '用药指导', '报告解读'];
      var query = ref('');
      var asking = ref(false);
      var answer = ref({
        source: '知识库',
        title: '上呼吸道感染的居家护理',
        body: '上呼吸道感染多由病毒引起，常见症状包括鼻塞、流涕、咽痛、咳嗽和低热。多数病程 5–7 天，以休息、补水和监测体温为主。',
        points: ['保证休息与补水', '每日监测体温', '症状超过一周未缓解应线下就诊'],
        warning: '科普内容，不构成诊疗建议。'
      });
      var reportText = ref('');
      var recentConsults = [
        { q: '上呼吸道感染多久能好', type: '疾病知识', time: '12-03' },
        { q: '青霉素过敏还能用什么抗生素', type: '用药指导', time: '11-30' },
        { q: '血常规白细胞偏高说明什么', type: '报告解读', time: '11-28' }
      ];
      var recommended = computed(function () {
        return window.store.knowledge.filter(function (k) { return k.status === '已发布'; }).slice(0, 4);
      });
      var questionBank = {
        '疾病知识': ['咳嗽超过两周需要做哪些检查', '上呼吸道感染多久能好', '接触性皮炎会传染吗'],
        '用药指导': ['青霉素过敏还能用什么抗生素', '止咳糖浆需要按疗程服用吗', '退烧药多久可以重复使用'],
        '报告解读': ['血常规白细胞偏高说明什么', '血红蛋白偏低需要复查吗', 'C 反应蛋白升高怎么看']
      };
      function ask(text) {
        var q = (text || query.value).trim();
        if (!q) return;
        query.value = q;
        asking.value = true;
        answer.value = null;
        window.setTimeout(function () {
          asking.value = false;
          if (tab.value === '用药指导') {
            answer.value = {
              source: '知识库',
              title: '青霉素过敏人群用药注意事项',
              body: '青霉素过敏者应主动告知医生过敏史，避免自行使用同类抗生素。出现皮疹、瘙痒或呼吸困难时应立即停药并就医。',
              points: ['不自行购买抗生素', '就诊时主动说明过敏史', '用药后出现不适应立即就医'],
              warning: '本回答仅提供科普信息，不给出个体化剂量或处方建议。'
            };
          } else if (tab.value === '报告解读') {
            answer.value = {
              source: 'AI 解读',
              title: '检查报告解读',
              body: '白细胞计数升高常见于细菌感染或炎症反应，需要结合症状、C 反应蛋白和中性粒细胞比例综合判断。单次轻度升高不等于严重疾病。',
              points: ['结合症状与其他指标', '必要时复查', '由接诊医生做最终判断'],
              warning: '解读结果不构成诊断，请以医生意见为准。'
            };
          } else {
            answer.value = {
              source: '知识库',
              title: '上呼吸道感染的居家护理',
              body: '上呼吸道感染多由病毒引起，常见症状包括鼻塞、流涕、咽痛、咳嗽和低热。多数病程 5–7 天，以休息、补水和监测体温为主。',
              points: ['保证休息与补水', '每日监测体温', '症状超过一周未缓解应线下就诊'],
              warning: '科普内容，不构成诊疗建议。'
            };
          }
        }, 700);
      }
      function switchTab(t) {
        tab.value = t;
        answer.value = null;
        query.value = '';
      }
      function readReport() {
        if (!reportText.value.trim()) {
          toast('请先粘贴检查指标或选择演示报告', 'amber');
          return;
        }
        ask('检查报告解读');
      }
      return {
        tab: tab, tabs: tabs, query: query, asking: asking, answer: answer,
        reportText: reportText, recommended: recommended, questionBank: questionBank,
        recentConsults: recentConsults,
        ask: ask, switchTab: switchTab, readReport: readReport, go: go, toast: toast
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>健康咨询</h2><p class="sub">疾病知识、用药提示与检查报告解读。咨询记录独立保存，不进入医生工作台。</p></div>' +
          '<div class="page-head-actions"><Tag tone="mint" dot>知识库优先</Tag><Tag tone="blue" dot>AI 兜底</Tag></div>' +
        '</div>' +
        '<div class="tabs" style="margin-bottom:14px"><button v-for="t in tabs" :key="t" :class="{active: tab === t}" @click="switchTab(t)">{{ t }}</button></div>' +
        '<div class="health-layout">' +
          '<section class="stack">' +
            '<Panel :title="tab" :sub="tab === \'用药指导\' ? \'仅提供科普信息，不给出个体化剂量\' : \'优先命中已审核知识库内容\'">' +
              '<div class="qa-input">' +
                '<Icon name="search"></Icon>' +
                '<input v-model="query" @keyup.enter="ask()" :placeholder="\'输入你想了解的问题，例如：\' + questionBank[tab][0]">' +
                '<button class="btn btn-primary" @click="ask()" :disabled="asking">提问</button>' +
              '</div>' +
              '<div class="quick-replies" style="margin-top:10px">' +
                '<button v-for="q in questionBank[tab]" :key="q" @click="ask(q)">{{ q }}</button>' +
              '</div>' +
              '<div v-if="asking" class="answer-loading"><span class="typing"><i></i><i></i><i></i></span><span>正在检索知识库与生成回答…</span></div>' +
              '<div v-if="answer" class="answer-block">' +
                '<div class="answer-head"><Tag :tone="answer.source === \'知识库\' ? \'mint\' : \'blue\'">{{ answer.source }}</Tag><strong>{{ answer.title }}</strong></div>' +
                '<p class="lead-text">{{ answer.body }}</p>' +
                '<ul class="check-list"><li v-for="p in answer.points" :key="p"><Icon name="check" :size="14"></Icon><span>{{ p }}</span></li></ul>' +
                '<div class="notice notice--amber" style="margin-top:12px"><Icon name="alert"></Icon><span>{{ answer.warning }}</span></div>' +
                '<div class="answer-actions"><button class="btn btn-sm btn-ghost" @click="go(\'/patient/profile\')"><Icon name="star"></Icon>收藏</button><button class="btn btn-sm btn-ghost" @click="switchTab(tab)">重新提问</button></div>' +
              '</div>' +
              '<div v-if="tab === \'报告解读\'" class="report-box">' +
                '<label class="field"><span>检查指标文本</span><textarea v-model="reportText" placeholder="粘贴血常规、生化等检查指标，或选择一份演示报告…"></textarea></label>' +
                '<button class="btn btn-primary" style="margin-top:10px" @click="readReport">解读报告</button>' +
              '</div>' +
              '<div v-if="tab === \'用药指导\'" class="notice" style="margin-top:12px"><Icon name="info"></Icon><span>用药指导只提供科普信息，不给出个体化剂量与处方建议。请遵医嘱用药。</span></div>' +
            '</Panel>' +
            '<Panel title="最近咨询" sub="独立记录 · 不进入医生工作台">' +
              '<div class="history-list">' +
                '<button v-for="c in recentConsults" :key="c.q" class="history-card" @click="ask(c.q)">' +
                  '<div class="history-card-main"><span class="tag tag-muted">{{ c.type }}</span><strong style="margin-top:5px">{{ c.q }}</strong><small>{{ c.time }}</small></div>' +
                  '<Icon name="chevron" :size="15" class="muted"></Icon>' +
                '</button>' +
              '</div>' +
            '</Panel>' +
          '</section>' +
          '<aside class="stack">' +
            '<Panel title="推荐阅读" sub="仅展示已发布内容">' +
              '<div class="knowledge-list">' +
                '<button v-for="k in recommended" :key="k.id" @click="ask(k.title)">' +
                  '<span class="tag tag-mint">{{ k.category }}</span>' +
                  '<strong>{{ k.title }}</strong>' +
                  '<small>{{ k.summary }}</small>' +
                  '<span class="tiny muted">{{ k.source }}</span>' +
                '</button>' +
              '</div>' +
            '</Panel>' +
            '<div class="disclaimer"><Icon name="info"></Icon><span>健康咨询不生成问诊单，不进入医生工作台。如需医生判断，请使用智能问诊并提交复核。</span></div>' +
          '</aside>' +
        '</div>' +
      '</div>'
  });

  /* ---------- 健康档案 ---------- */

  window.registerPage('PatientArchive', {
    setup: function () {
      var tab = ref('病历');
      var tabs = ['病历', '健康记录', '检查报告'];
      var records = computed(function () {
        return window.store.consultations.filter(function (c) {
          return c.patient === '林知夏' && c.status === '已完成';
        });
      });
      var showRecord = ref(null);
      var uploadOpen = ref(false);
      var reportName = ref('');
      var reports = ref([
        { name: '血常规报告_2026-11-28.pdf', type: 'PDF', size: '1.2 MB', time: '11-28' },
        { name: '胸片报告_2026-11-16.jpg', type: 'JPG', size: '860 KB', time: '11-16' }
      ]);
      function upload() {
        if (!reportName.value.trim()) {
          toast('请先选择或输入文件名', 'amber');
          return;
        }
        reports.value.unshift({
          name: reportName.value.trim(),
          type: 'PDF',
          size: '1.0 MB',
          time: '12-04'
        });
        reportName.value = '';
        uploadOpen.value = false;
        toast('检查报告已上传', 'mint');
      }
      function removeReport(index) {
        reports.value.splice(index, 1);
        toast('报告已删除', 'amber');
      }
      var bpSeries = computed(function () {
        return [{ name: '收缩压', color: '#6fe3c4', data: window.MOCK.bpTrend.map(function (d) { return d.value; }) }];
      });
      var bpLabels = computed(function () {
        return window.MOCK.bpTrend.map(function (d) { return d.label; });
      });
      return {
        tab: tab, tabs: tabs, records: records, showRecord: showRecord,
        uploadOpen: uploadOpen, reportName: reportName, reports: reports,
        vitals: window.MOCK.vitals, bpSeries: bpSeries, bpLabels: bpLabels,
        upload: upload, removeReport: removeReport, go: go, toast: toast
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>健康档案</h2><p class="sub">病历只读展示；健康记录与检查报告由你维护。</p></div>' +
          '<div class="page-head-actions"><button class="btn btn-ghost" @click="toast(\'演示环境暂不导出\', \'amber\')"><Icon name="download"></Icon>导出摘要</button></div>' +
        '</div>' +
        '<div class="tabs" style="margin-bottom:14px"><button v-for="t in tabs" :key="t" :class="{active: tab === t}" @click="tab = t">{{ t }}</button></div>' +
        '<div class="archive-layout">' +
          '<section class="stack">' +
        '<div v-if="tab === \'病历\'" class="stack">' +
          '<div class="record-grid">' +
          '<button v-for="c in records" :key="c.id" class="record-card" @click="showRecord = c">' +
            '<div class="record-card-top"><span class="mono tiny muted">{{ c.time }}</span><Tag tone="mint">已归档</Tag></div>' +
            '<strong>{{ c.chief }}</strong>' +
            '<small>{{ c.dept }} · {{ c.doctor }}</small>' +
            '<span class="record-card-foot">查看病历 <Icon name="arrow" :size="14"></Icon></span>' +
          '</button>' +
          '<Empty v-if="!records.length" text="还没有已完成的病历"></Empty>' +
          '</div>' +
          '<Panel title="健康摘要" sub="最近一次记录 · 虚构数据">' +
            '<div class="health-mini-grid">' +
              '<div class="health-mini" v-for="v in vitals" :key="v.label">' +
                '<span class="muted tiny">{{ v.label }}</span>' +
                '<strong class="mono">{{ v.value }}<small>{{ v.unit }}</small></strong>' +
                '<Sparkline :data="v.spark" :tone="v.tone"></Sparkline>' +
              '</div>' +
            '</div>' +
          '</Panel>' +
          '<Panel title="最近检查报告" sub="仅展示本人报告">' +
            '<div class="report-list">' +
              '<div v-for="r in reports" :key="r.name" class="report-item">' +
                '<span class="report-icon"><Icon name="archive"></Icon></span>' +
                '<div class="report-main"><strong>{{ r.name }}</strong><small>{{ r.type }} · {{ r.size }} · {{ r.time }}</small></div>' +
                '<button class="btn btn-sm btn-ghost" @click="toast(\'演示环境不提供下载\', \'amber\')">查看</button>' +
              '</div>' +
            '</div>' +
          '</Panel>' +
        '</div>' +
        '<div v-if="tab === \'健康记录\'" class="stack">' +
          '<div class="stat-grid">' +
            '<StatCard v-for="v in vitals" :key="v.label" :label="v.label" :value="v.value" :unit="v.unit" :delta="v.delta" :tone="v.tone" :spark="v.spark"></StatCard>' +
          '</div>' +
          '<Panel title="收缩压趋势" sub="近 14 天 · mmHg">' +
            '<LineChart :series="bpSeries" :labels="bpLabels" :label-every="2" :height="230"></LineChart>' +
          '</Panel>' +
          '<Panel title="最近记录">' +
            '<div class="table-wrap"><table class="table"><thead><tr><th>日期</th><th>血压</th><th>血糖</th><th>体温</th><th>记录人</th></tr></thead><tbody>' +
              '<tr><td class="mono">12-04 08:20</td><td class="mono">118/76</td><td class="mono">5.2</td><td class="mono">36.6℃</td><td>本人</td></tr>' +
              '<tr><td class="mono">12-03 08:15</td><td class="mono">117/75</td><td class="mono">5.4</td><td class="mono">36.7℃</td><td>本人</td></tr>' +
              '<tr><td class="mono">12-02 08:30</td><td class="mono">116/74</td><td class="mono">5.2</td><td class="mono">36.9℃</td><td>本人</td></tr>' +
            '</tbody></table></div>' +
          '</Panel>' +
        '</div>' +
        '<div v-if="tab === \'检查报告\'" class="stack">' +
          '<Panel title="检查报告" sub="仅支持图片与 PDF，演示环境不解析真实文件">' +
            '<template #actions><button class="btn btn-primary btn-sm" @click="uploadOpen = true"><Icon name="upload"></Icon>上传报告</button></template>' +
            '<div class="report-list">' +
              '<div v-for="(r, i) in reports" :key="r.name" class="report-item">' +
                '<span class="report-icon"><Icon name="archive"></Icon></span>' +
                '<div class="report-main"><strong>{{ r.name }}</strong><small>{{ r.type }} · {{ r.size }} · {{ r.time }}</small></div>' +
                '<button class="btn btn-sm btn-ghost" @click="toast(\'演示环境不提供下载\', \'amber\')">查看</button>' +
                '<button class="btn btn-sm btn-danger" @click="removeReport(i)">删除</button>' +
              '</div>' +
              '<Empty v-if="!reports.length" text="还没有上传检查报告"></Empty>' +
            '</div>' +
          '</Panel>' +
        '</div>' +
          '</section>' +
          '<aside class="stack">' +
            '<Panel title="档案概览">' +
              '<div class="mini-stat-list">' +
                '<div><span>患者</span><strong>林知夏</strong></div>' +
                '<div><span>病历</span><strong class="mono">{{ records.length }}</strong></div>' +
                '<div><span>健康记录</span><strong class="mono">3</strong></div>' +
                '<div><span>检查报告</span><strong class="mono">{{ reports.length }}</strong></div>' +
                '<div><span>最后更新</span><strong class="mono">12-04</strong></div>' +
              '</div>' +
            '</Panel>' +
            '<Panel title="最近更新">' +
              '<div class="timeline">' +
                '<div class="timeline-item"><span class="timeline-rail"><i class="tone-mint"></i></span><span class="timeline-main"><strong>血压记录</strong><small>118/76 mmHg · 12-04</small></span></div>' +
                '<div class="timeline-item"><span class="timeline-rail"><i class="tone-blue"></i></span><span class="timeline-main"><strong>血常规报告</strong><small>已上传 · 11-28</small></span></div>' +
                '<div class="timeline-item"><span class="timeline-rail"><i class="tone-mint"></i></span><span class="timeline-main"><strong>门诊病历</strong><small>呼吸内科 · 周砚 · 11-28</small></span></div>' +
              '</div>' +
            '</Panel>' +
            '<div class="disclaimer"><Icon name="info"></Icon><span>病历由医生保存后只读展示；健康记录与检查报告由患者本人维护。</span></div>' +
          '</aside>' +
        '</div>' +
        '<Modal :open="showRecord !== null" title="病历详情" sub="只读 · 由接诊医生保存" @close="showRecord = null" wide>' +
          '<div v-if="showRecord" class="record-detail">' +
            '<div class="record-detail-head"><div><strong>{{ showRecord.chief }}</strong><small>{{ showRecord.dept }} · {{ showRecord.doctor }} · {{ showRecord.time }}</small></div><Tag tone="mint">已发布</Tag></div>' +
            '<div class="record-section"><span>主诉</span><p>{{ showRecord.chief }}，持续 3 天。</p></div>' +
            '<div class="record-section"><span>现病史</span><p>{{ showRecord.summary }}</p></div>' +
            '<div class="record-section"><span>诊断意见</span><p>上呼吸道感染（病毒性可能大）。</p></div>' +
            '<div class="record-section"><span>医嘱</span><p>多饮水、注意休息；监测体温；如出现呼吸困难或持续高热，及时复诊。</p></div>' +
            '<div class="disclaimer"><Icon name="info"></Icon><span>病历内容由医生确认后发布，患者不可修改。</span></div>' +
          '</div>' +
        '</Modal>' +
        '<Modal :open="uploadOpen" title="上传检查报告" sub="演示环境仅记录文件名，不上传真实文件" @close="uploadOpen = false">' +
          '<div class="upload-zone" @click="reportName = \'血常规报告_2026-12-04.pdf\'">' +
            '<Icon name="upload" :size="24"></Icon>' +
            '<strong>{{ reportName || \'选择文件\' }}</strong>' +
            '<small>支持 JPG / PNG / PDF，单文件不超过 10 MB</small>' +
          '</div>' +
          '<label class="field" style="margin-top:14px"><span>文件名</span><input v-model="reportName" placeholder="血常规报告_2026-12-04.pdf"></label>' +
          '<template #footer><button class="btn btn-ghost" @click="uploadOpen = false">取消</button><button class="btn btn-primary" @click="upload">上传</button></template>' +
        '</Modal>' +
      '</div>'
  });

  /* ---------- 个人中心 ---------- */

  window.registerPage('PatientProfile', {
    setup: function () {
      var tab = ref('个人资料');
      var tabs = ['个人资料', '我的收藏', '消息通知', '设置'];
      var patient = window.MOCK.patient;
      var notifications = computed(function () { return window.store.notifications; });
      var unread = computed(function () { return notifications.value.filter(function (n) { return !n.read; }).length; });
      var favorites = computed(function () { return window.store.favorites; });
      var logoutOpen = ref(false);
      var deleteOpen = ref(false);
      var hasPending = computed(function () {
        return window.store.consultations.some(function (c) {
          return c.patient === '林知夏' && (c.status === '待处理' || c.status === '处理中');
        });
      });
      function markAll() {
        notifications.value.forEach(function (n) { n.read = true; });
        toast('全部消息已标记为已读', 'mint');
      }
      function logout() {
        logoutOpen.value = false;
        toast('已退出演示账号', 'mint');
        go('/');
      }
      function removeFavorite(id) {
        var i = window.store.favorites.findIndex(function (f) { return f.id === id; });
        if (i > -1) window.store.favorites.splice(i, 1);
        toast('已取消收藏', 'amber');
      }
      return {
        tab: tab, tabs: tabs, patient: patient, notifications: notifications, unread: unread,
        favorites: favorites, logoutOpen: logoutOpen, deleteOpen: deleteOpen, hasPending: hasPending,
        store: window.store, markAll: markAll, logout: logout, removeFavorite: removeFavorite, go: go, toast: toast
      };
    },
    template:
      '<div>' +
        '<div class="page-head"><div><h2>个人中心</h2><p class="sub">管理个人资料、收藏、消息与演示账号设置。</p></div></div>' +
        '<div class="profile-layout">' +
          '<section class="stack">' +
            '<div class="profile-card panel panel--accent">' +
              '<Avatar :text="patient.avatar" :size="64" tone="mint"></Avatar>' +
              '<div class="profile-main"><h3>{{ patient.name }}</h3><p>{{ patient.gender }} · {{ patient.age }} 岁 · 演示患者</p><div class="profile-tags"><Tag tone="mint">青霉素过敏</Tag><Tag tone="muted">轻度贫血</Tag></div></div>' +
            '</div>' +
            '<div class="tab-underline">' +
              '<button v-for="t in tabs" :key="t" :class="{active: tab === t}" @click="tab = t">{{ t }}<span v-if="t === \'消息通知\' && unread" class="tab-badge">{{ unread }}</span></button>' +
            '</div>' +
            '<div v-if="tab === \'个人资料\'" class="stack">' +
              '<Panel title="基本信息">' +
                '<div class="field-row"><label class="field"><span>昵称</span><input :value="patient.name"></label><label class="field"><span>联系方式</span><input :value="patient.phone"></label></div>' +
                '<div class="field-row" style="margin-top:12px"><label class="field"><span>身高</span><input :value="patient.height"></label><label class="field"><span>体重</span><input :value="patient.weight"></label></div>' +
                '<label class="field" style="margin-top:12px"><span>过敏史</span><input :value="patient.allergies"></label>' +
                '<label class="field" style="margin-top:12px"><span>既往病史</span><input :value="patient.history"></label>' +
                '<button class="btn btn-primary" style="margin-top:14px" @click="toast(\'资料已保存（演示）\', \'mint\')">保存修改</button>' +
              '</Panel>' +
              '<div class="notice"><Icon name="shield"></Icon><span>健康基础信息只允许本人查看与修改；新问诊会自动带入过敏史与既往史。</span></div>' +
            '</div>' +
            '<div v-if="tab === \'我的收藏\'" class="stack">' +
              '<div v-for="f in favorites" :key="f.id" class="favorite-item">' +
                '<Tag :tone="f.type === \'知识\' ? \'mint\' : f.type === \'问答\' ? \'blue\' : \'amber\'">{{ f.type }}</Tag>' +
                '<div class="favorite-main"><strong>{{ f.title }}</strong><small>{{ f.meta }} · {{ f.time }}</small></div>' +
                '<button class="btn btn-sm btn-ghost" @click="removeFavorite(f.id)">取消收藏</button>' +
              '</div>' +
              '<Empty v-if="!favorites.length" text="还没有收藏内容"></Empty>' +
            '</div>' +
            '<div v-if="tab === \'消息通知\'" class="stack">' +
              '<div class="list-head"><span class="small muted">共 {{ notifications.length }} 条，{{ unread }} 条未读</span><button class="link" @click="markAll">全部已读</button></div>' +
              '<div v-for="n in notifications" :key="n.id" class="notice-item" :class="{unread: !n.read}">' +
                '<span class="notice-dot"></span>' +
                '<div class="notice-main"><div class="notice-title"><strong>{{ n.title }}</strong><Tag tone="muted">{{ n.type }}</Tag></div><p>{{ n.body }}</p><small>{{ n.time }}</small></div>' +
              '</div>' +
            '</div>' +
            '<div v-if="tab === \'设置\'" class="stack">' +
              '<Panel title="隐私与演示设置">' +
                '<div class="setting-row"><div><strong>消息提醒</strong><small>医生回复与审核结果站内提醒</small></div><Switch v-model="store.demoMode" label="演示模式"></Switch></div>' +
                '<div class="setting-row"><div><strong>隐私说明</strong><small>查看数据使用范围与脱敏规则</small></div><button class="btn btn-sm btn-ghost" @click="toast(\'隐私说明为演示内容\', \'amber\')">查看</button></div>' +
                '<div class="setting-row"><div><strong>医疗免责声明</strong><small>AI 建议不能替代执业医师诊断</small></div><button class="btn btn-sm btn-ghost" @click="toast(\'AI 建议仅供参考，不能替代医生诊断\', \'amber\')">查看</button></div>' +
              '</Panel>' +
              '<Panel title="账号操作">' +
                '<div class="setting-row"><div><strong>退出登录</strong><small>结束当前演示会话</small></div><button class="btn btn-sm btn-ghost" @click="logoutOpen = true">退出</button></div>' +
                '<div class="setting-row"><div><strong>注销演示账号</strong><small>存在待处理/处理中问诊时不可注销</small></div><button class="btn btn-sm btn-danger" @click="deleteOpen = true">注销</button></div>' +
              '</Panel>' +
            '</div>' +
          '</section>' +
          '<aside class="stack">' +
            '<Panel title="健康基础信息">' +
              '<div class="mini-stat-list">' +
                '<div><span>血型</span><strong>O 型</strong></div>' +
                '<div><span>过敏史</span><strong style="color:var(--amber)">{{ patient.allergies }}</strong></div>' +
                '<div><span>既往病史</span><strong>{{ patient.history }}</strong></div>' +
              '</div>' +
            '</Panel>' +
            '<div class="disclaimer"><Icon name="info"></Icon><span>演示账号与数据均为虚构，禁止录入真实患者信息。</span></div>' +
          '</aside>' +
        '</div>' +
        '<Modal :open="logoutOpen" title="退出登录" sub="退出后需要重新选择角色进入" @close="logoutOpen = false">' +
          '<p class="lead-text">确定退出当前演示账号吗？</p>' +
          '<template #footer><button class="btn btn-ghost" @click="logoutOpen = false">取消</button><button class="btn btn-primary" @click="logout">退出登录</button></template>' +
        '</Modal>' +
        '<Modal :open="deleteOpen" title="注销演示账号" sub="注销后历史数据保留并脱敏" @close="deleteOpen = false">' +
          '<div v-if="hasPending" class="notice notice--coral"><Icon name="alert"></Icon><span>你还有待处理或处理中的问诊单，暂不能注销。请先等待医生处理完成或撤回待处理问诊。</span></div>' +
          '<p v-else class="lead-text">注销后账号不可登录，历史数据会保留并脱敏。确定继续吗？</p>' +
          '<template #footer><button class="btn btn-ghost" @click="deleteOpen = false">取消</button><button class="btn btn-danger" :disabled="hasPending" @click="deleteOpen = false; toast(\'演示环境不执行注销\', \'amber\')">确认注销</button></template>' +
        '</Modal>' +
      '</div>'
  });

  /* ---------- 404 ---------- */

  window.registerPage('NotFound', {
    template:
      '<div class="empty" style="min-height:60vh"><Icon name="alert" :size="30"></Icon><span>页面不存在</span><a class="link" href="#/">返回演示入口</a></div>'
  });
})();
