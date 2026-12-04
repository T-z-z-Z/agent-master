/* 澄明医疗 · 医生端页面 */
(function () {
  var ref = Vue.ref;
  var computed = Vue.computed;
  var go = window.go;
  var toast = window.toast;

  /* ---------- 工作台 ---------- */

  window.registerPage('DoctorWorkbench', {
    setup: function () {
      var filter = ref('全部');
      var filters = ['全部', '高风险', '超时'];
      var queue = computed(function () {
        return window.store.consultations.filter(function (c) {
          return c.dept === '呼吸内科' && (c.status === '待处理' || c.status === '处理中');
        });
      });
      var filtered = computed(function () {
        if (filter.value === '高风险') return queue.value.filter(function (c) { return c.risk === '高'; });
        if (filter.value === '超时') return queue.value.filter(function (c) { return parseInt(c.wait) > 30; });
        return queue.value;
      });
      var hourlyBars = computed(function () {
        return window.MOCK.hourly.map(function (h) { return { name: h.label + ':00', value: h.value, tone: 'mint' }; });
      });
      var deptQueue = computed(function () {
        return window.MOCK.departments.slice(0, 4).map(function (d) {
          return { name: d.name, count: Math.round(d.count / 60) };
        });
      });
      function open(c) {
        window.store.selectedConsultationId = c.id;
        go('/doctor/case');
      }
      function accept(c) {
        if (c.status === '待处理') {
          c.status = '处理中';
          c.doctor = '周砚';
          c.wait = '—';
          toast('已接诊 ' + c.patient + '，问诊单已锁定给你', 'mint');
        }
        window.store.selectedConsultationId = c.id;
        go('/doctor/case');
      }
      return {
        filter: filter, filters: filters, queue: queue, filtered: filtered,
        hourlyBars: hourlyBars, deptQueue: deptQueue, open: open, accept: accept, go: go,
        store: window.store, doctor: window.MOCK.doctor
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>工作台</h2><p class="sub">呼吸内科 · 仅显示本科室待处理与处理中问诊单。</p></div>' +
          '<div class="page-head-actions">' +
            '<Switch v-model="store.doctorOnline" :label="store.doctorOnline ? \'在线接诊\' : \'离线\'"></Switch>' +
            '<button class="btn btn-ghost" @click="toast(\'已刷新队列\', \'mint\')"><Icon name="activity"></Icon>刷新</button>' +
          '</div>' +
        '</div>' +
        '<div class="stat-grid" style="margin-bottom:16px">' +
          '<StatCard label="待处理" value="2" unit="单" delta="含 1 单高风险" tone="amber"></StatCard>' +
          '<StatCard label="今日接诊" value="9" unit="单" delta="较昨日 +2" tone="mint"></StatCard>' +
          '<StatCard label="已完成" value="7" unit="单" delta="完成率 78%" tone="mint"></StatCard>' +
          '<StatCard label="平均处理时长" value="12" unit="分钟" delta="目标 ≤ 15 分钟" tone="blue"></StatCard>' +
        '</div>' +
        '<div class="workbench-layout">' +
          '<section class="stack">' +
            '<Panel title="待处理队列" sub="按风险与等待时长排序">' +
              '<template #actions>' +
                '<div class="tabs"><button v-for="f in filters" :key="f" :class="{active: filter === f}" @click="filter = f">{{ f }}</button></div>' +
              '</template>' +
              '<div class="table-wrap"><table class="table table--clickable">' +
                '<thead><tr><th>患者</th><th>主诉</th><th>风险</th><th>等待</th><th>状态</th><th style="text-align:right">操作</th></tr></thead>' +
                '<tbody>' +
                  '<tr v-for="c in filtered" :key="c.id" @click="open(c)">' +
                    '<td><span class="cell-main">{{ c.patient }}</span><span class="cell-sub">{{ c.age }} 岁 · {{ c.gender }}</span></td>' +
                    '<td>{{ c.chief }}</td>' +
                    '<td><RiskTag :risk="c.risk"></RiskTag></td>' +
                    '<td class="mono">{{ c.wait }}</td>' +
                    '<td><StatusTag :status="c.status"></StatusTag></td>' +
                    '<td><div class="table-actions"><button class="btn btn-sm btn-primary" @click.stop="accept(c)">{{ c.status === \'待处理\' ? \'接诊\' : \'继续处理\' }}</button></div></td>' +
                  '</tr>' +
                  '<tr v-if="!filtered.length"><td colspan="6"><Empty text="当前筛选下没有待处理问诊"></Empty></td></tr>' +
                '</tbody>' +
              '</table></div>' +
            '</Panel>' +
            '<Panel title="今日节律" sub="按小时统计接诊量">' +
              '<Bars :items="hourlyBars" :max="8"></Bars>' +
            '</Panel>' +
          '</section>' +
          '<aside class="stack">' +
            '<Panel title="科室队列" sub="院内实时">' +
              '<div class="dept-queue">' +
                '<div v-for="d in deptQueue" :key="d.name" class="dept-row">' +
                  '<span>{{ d.name }}</span><strong class="mono">{{ d.count }}</strong>' +
                '</div>' +
              '</div>' +
            '</Panel>' +
            '<Panel title="处理提醒">' +
              '<div class="notice notice--amber"><Icon name="alert"></Icon><span>顾一舟（54 岁）为高风险问诊，请优先接诊并关注胸闷气促变化。</span></div>' +
              '<div class="notice" style="margin-top:10px"><Icon name="clock"></Icon><span>待处理超过 72 小时将自动关闭，阈值可在系统设置中调整。</span></div>' +
            '</Panel>' +
            '<div class="disclaimer"><Icon name="info"></Icon><span>所有 AI 输出均为辅助建议，需医生判断。医生只能查看本人接诊患者的完整资料。</span></div>' +
          '</aside>' +
        '</div>' +
      '</div>'
  });

  /* ---------- 辅助诊断 ---------- */

  window.registerPage('DoctorCase', {
    setup: function () {
      var id = computed(function () { return window.store.selectedConsultationId; });
      var consultation = computed(function () { return window.findConsultation(id.value); });
      var diagnosis = ref('');
      var knowledgeQuery = ref('');
      var transcriptOpen = ref(false);
      var feedback = ref(null);
      var aiPoints = [
        { label: '鉴别方向', text: '上呼吸道感染（病毒性可能大）> 急性支气管炎 > 流感早期' },
        { label: '检查建议', text: '如体温持续 ≥ 38.5℃ 或咳嗽超过 1 周，考虑血常规 + C 反应蛋白；必要时胸片。' },
        { label: '风险提示', text: '当前无呼吸困难、胸痛等红旗信号；需关注夜间咳嗽加重与痰液颜色变化。' }
      ];
      var knowledgeResults = computed(function () {
        var q = knowledgeQuery.value.trim();
        var list = window.store.knowledge.filter(function (k) { return k.status === '已发布'; });
        if (!q) return list.slice(0, 3);
        return list.filter(function (k) {
          return (k.title + k.summary + k.keywords.join(' ')).indexOf(q) > -1;
        }).slice(0, 4);
      });
      function accept() {
        var c = consultation.value;
        if (c.status === '待处理') {
          c.status = '处理中';
          c.doctor = '周砚';
          c.wait = '—';
          toast('已接诊，问诊单已锁定给你', 'mint');
        }
      }
      function goRecord() {
        if (consultation.value.status === '待处理') accept();
        go('/doctor/record');
      }
      function markFeedback(value) {
        feedback.value = value;
        toast(value === 'up' ? '已记录：AI 建议有帮助' : '已记录：AI 建议无帮助', value === 'up' ? 'mint' : 'amber');
      }
      return {
        consultation: consultation, diagnosis: diagnosis, knowledgeQuery: knowledgeQuery,
        knowledgeResults: knowledgeResults, transcriptOpen: transcriptOpen, feedback: feedback,
        aiPoints: aiPoints, cases: window.MOCK.cases, messages: window.MOCK.messages,
        accept: accept, goRecord: goRecord, markFeedback: markFeedback, go: go, toast: toast
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>辅助诊断</h2><p class="sub">{{ consultation.id }} · {{ consultation.patient }} · {{ consultation.age }} 岁 · {{ consultation.gender }}</p></div>' +
          '<div class="page-head-actions">' +
            '<button class="btn btn-ghost" @click="go(\'/doctor/workbench\')"><Icon name="grid"></Icon>返回工作台</button>' +
            '<button class="btn btn-primary" @click="accept" :disabled="consultation.status !== \'待处理\'">{{ consultation.status === \'待处理\' ? \'接诊\' : \'已接诊\' }}</button>' +
          '</div>' +
        '</div>' +
        '<div class="case-banner panel panel--accent">' +
          '<div><span class="mono tiny muted">{{ consultation.id }}</span><h3>{{ consultation.chief }}</h3><p>{{ consultation.summary }}</p></div>' +
          '<div class="case-banner-tags"><RiskTag :risk="consultation.risk"></RiskTag><StatusTag :status="consultation.status"></StatusTag><Tag tone="blue">{{ consultation.dept }}</Tag></div>' +
        '</div>' +
        '<div class="case-layout">' +
          '<section class="stack">' +
            '<Panel title="症状摘要" sub="AI 已结构化整理">' +
              '<div class="summary-grid">' +
                '<div><span>主诉</span><strong>{{ consultation.chief }}</strong></div>' +
                '<div><span>持续时间</span><strong>3 天</strong></div>' +
                '<div><span>体温</span><strong class="mono">37.8℃</strong></div>' +
                '<div><span>伴随症状</span><strong>少量白痰、夜间咳嗽</strong></div>' +
                '<div><span>过敏史</span><strong style="color:var(--amber)">青霉素过敏</strong></div>' +
                '<div><span>用药</span><strong>止咳糖浆</strong></div>' +
              '</div>' +
            '</Panel>' +
            '<Panel title="对话记录" sub="仅接诊医生可查看完整对话">' +
              '<template #actions><button class="link" @click="transcriptOpen = !transcriptOpen">{{ transcriptOpen ? \'收起\' : \'展开\' }}</button></template>' +
              '<div v-if="transcriptOpen" class="transcript">' +
                '<div v-for="(m, i) in messages" :key="i" class="transcript-line" :class="\'from-\' + m.from">' +
                  '<span class="mono tiny muted">{{ m.time }}</span><span>{{ m.text }}</span>' +
                '</div>' +
              '</div>' +
              '<p v-else class="small muted">共 7 条消息。展开可查看患者与 AI 的完整对话，作为诊断参考。</p>' +
            '</Panel>' +
            '<Panel title="诊断意见" sub="医生填写，保存后进入病历草稿">' +
              '<textarea class="textarea" v-model="diagnosis" placeholder="填写鉴别诊断、检查计划或处理意见…"></textarea>' +
              '<div class="notice notice--amber" style="margin-top:10px"><Icon name="alert"></Icon><span>AI 建议不能替代医生判断。请结合问诊、查体与必要检查做出诊断。</span></div>' +
            '</Panel>' +
            '<Panel title="知识检索" sub="只检索已发布内容">' +
              '<div class="search-field"><Icon name="search"></Icon><input v-model="knowledgeQuery" placeholder="搜索疾病、指南或用药…"></div>' +
              '<div class="knowledge-list" style="margin-top:10px">' +
                '<button v-for="k in knowledgeResults" :key="k.id" @click="toast(\'已打开知识条目（演示）\', \'mint\')">' +
                  '<span class="tag tag-mint">{{ k.category }}</span><strong>{{ k.title }}</strong><small>{{ k.summary }}</small>' +
                '</button>' +
                '<Empty v-if="!knowledgeResults.length" text="没有匹配的知识条目"></Empty>' +
              '</div>' +
            '</Panel>' +
          '</section>' +
          '<aside class="stack">' +
            '<Panel title="AI 诊断建议" sub="基于当前问诊单生成">' +
              '<div class="ai-points">' +
                '<div v-for="p in aiPoints" :key="p.label"><span>{{ p.label }}</span><p>{{ p.text }}</p></div>' +
              '</div>' +
              '<div class="feedback-row"><span class="tiny muted">这个建议有帮助吗？</span><button class="btn btn-sm btn-ghost" @click="markFeedback(\'up\')">有帮助</button><button class="btn btn-sm btn-ghost" @click="markFeedback(\'down\')">无帮助</button></div>' +
              '<div class="disclaimer"><Icon name="info"></Icon><span>AI 辅助建议，需医生判断。</span></div>' +
            '</Panel>' +
            '<Panel title="相似病例" sub="本地演示病例库">' +
              '<div class="case-list">' +
                '<div v-for="c in cases" :key="c.id" class="case-item">' +
                  '<div class="case-item-head"><span class="mono tiny muted">{{ c.id }}</span><span class="similarity">{{ c.similarity }}% 相似</span></div>' +
                  '<strong>{{ c.chief }}</strong>' +
                  '<small>{{ c.diagnosis }} · {{ c.dept }}</small>' +
                  '<p>{{ c.key }}</p>' +
                '</div>' +
              '</div>' +
            '</Panel>' +
            '<button class="btn btn-primary btn-block" @click="goRecord"><Icon name="book"></Icon>生成病历草稿</button>' +
          '</aside>' +
        '</div>' +
      '</div>'
  });

  /* ---------- 病历编辑 ---------- */

  window.registerPage('DoctorRecord', {
    setup: function () {
      var consultation = computed(function () { return window.findConsultation(window.store.selectedConsultationId); });
      var templateName = ref('呼吸内科标准病历');
      var fields = ref({
        chief: '咳嗽伴低热 3 天',
        history: '患者 3 天前受凉后出现咳嗽，以夜间为著，伴少量白痰，自测体温 37.8℃。无胸闷、气促，无咯血。既往轻度贫血，青霉素过敏。已服用止咳糖浆一次。',
        diagnosis: '上呼吸道感染（病毒性可能大）；轻度贫血。',
        advice: '1. 多饮水，注意休息，避免熬夜。\n2. 每日监测体温，记录咳嗽与痰液变化。\n3. 如出现呼吸困难、持续高热超过 3 天或咯血，及时复诊。\n4. 青霉素过敏，避免自行使用抗生素。'
      });
      var regenerating = ref(false);
      var saveOpen = ref(false);
      var reply = ref('已为你完成本次问诊。建议按医嘱观察，如症状加重请及时复诊。');
      var lastSaved = ref('');
      function regenerate() {
        regenerating.value = true;
        window.setTimeout(function () {
          regenerating.value = false;
          fields.value = {
            chief: consultation.value.chief,
            history: consultation.value.summary,
            diagnosis: '上呼吸道感染（病毒性可能大）；轻度贫血。',
            advice: fields.value.advice
          };
          toast('已根据最新问诊单重新生成草稿', 'mint');
        }, 800);
      }
      function saveDraft() {
        lastSaved.value = '草稿已保存 · ' + new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' });
        toast('病历草稿已保存，患者不可见', 'amber');
      }
      function savePublish() {
        window.store.recordSaved = true;
        saveOpen.value = false;
        toast('病历已保存并回复患者，问诊单已完成', 'mint');
        window.setTimeout(function () { go('/doctor/workbench'); }, 700);
      }
      return {
        consultation: consultation, templateName: templateName, templates: window.MOCK.templates,
        fields: fields, regenerating: regenerating, saveOpen: saveOpen, reply: reply, lastSaved: lastSaved,
        regenerate: regenerate, saveDraft: saveDraft, savePublish: savePublish, go: go, toast: toast
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>病历编辑</h2><p class="sub">{{ consultation.id }} · {{ consultation.patient }} · {{ consultation.dept }}</p></div>' +
          '<div class="page-head-actions">' +
            '<button class="btn btn-ghost" @click="go(\'/doctor/case\')"><Icon name="activity"></Icon>返回诊断</button>' +
            '<button class="btn btn-ghost" @click="saveDraft">保存草稿</button>' +
            '<button class="btn btn-primary" @click="saveOpen = true"><Icon name="check"></Icon>保存病历并回复</button>' +
          '</div>' +
        '</div>' +
        '<div class="record-layout">' +
          '<section class="stack">' +
            '<Panel title="病历内容" sub="AI 草稿已生成，请医生逐项确认">' +
              '<template #actions><Tag tone="amber" dot>草稿 · 待确认</Tag></template>' +
              '<label class="field"><span>主诉</span><input v-model="fields.chief"></label>' +
              '<label class="field" style="margin-top:12px"><span>现病史</span><textarea v-model="fields.history" class="textarea" style="min-height:130px"></textarea></label>' +
              '<label class="field" style="margin-top:12px"><span>诊断意见</span><textarea v-model="fields.diagnosis" class="textarea"></textarea></label>' +
              '<label class="field" style="margin-top:12px"><span>医嘱</span><textarea v-model="fields.advice" class="textarea" style="min-height:140px"></textarea></label>' +
              '<div class="record-meta"><span v-if="lastSaved">{{ lastSaved }}</span><span class="muted tiny">一张问诊单仅对应一份病历；保存后修改会留痕。</span></div>' +
            '</Panel>' +
          '</section>' +
          '<aside class="stack">' +
            '<Panel title="AI 草稿" sub="基于问诊摘要与诊断意见生成">' +
              '<div class="notice notice--amber"><Icon name="alert"></Icon><span>AI 生成内容需医生确认。未经确认的草稿不会展示给患者。</span></div>' +
              '<button class="btn btn-block" style="margin-top:12px" @click="regenerate" :disabled="regenerating">{{ regenerating ? \'重新生成中…\' : \'重新生成草稿\' }}</button>' +
            '</Panel>' +
            '<Panel title="病历模板">' +
              '<div class="template-list">' +
                '<button v-for="t in templates" :key="t.id" class="template-item" :class="{active: templateName === t.name}" @click="templateName = t.name">' +
                  '<strong>{{ t.name }}</strong><small>{{ t.meta }}</small>' +
                '</button>' +
              '</div>' +
            '</Panel>' +
            '<Panel title="关联问诊">' +
              '<div class="mini-stat-list">' +
                '<div><span>问诊单</span><strong class="mono">{{ consultation.id }}</strong></div>' +
                '<div><span>患者</span><strong>{{ consultation.patient }}</strong></div>' +
                '<div><span>风险</span><strong><RiskTag :risk="consultation.risk"></RiskTag></strong></div>' +
              '</div>' +
            '</Panel>' +
            '<div class="disclaimer"><Icon name="info"></Icon><span>保存后患者只能查看最新版本，不能修改病历。</span></div>' +
          '</aside>' +
        '</div>' +
        '<Modal :open="saveOpen" title="保存病历并回复患者" sub="此操作将同时完成问诊单并触发健康档案归档" @close="saveOpen = false">' +
          '<div class="notice notice--amber"><Icon name="alert"></Icon><span>保存后患者将看到病历与回复。请确认内容已经医生审核。</span></div>' +
          '<label class="field" style="margin-top:14px"><span>回复患者</span><textarea v-model="reply" class="textarea"></textarea></label>' +
          '<template #footer><button class="btn btn-ghost" @click="saveOpen = false">取消</button><button class="btn btn-primary" @click="savePublish">保存并回复</button></template>' +
        '</Modal>' +
      '</div>'
  });

  /* ---------- 个人设置 ---------- */

  window.registerPage('DoctorSettings', {
    setup: function () {
      var doctor = window.MOCK.doctor;
      var form = ref({
        name: doctor.name,
        title: doctor.title,
        dept: doctor.dept,
        intro: doctor.intro
      });
      var noticeNew = ref(true);
      var noticeSound = ref(false);
      function save() {
        toast('个人资料已保存，患者端展示信息同步更新', 'mint');
      }
      function changePassword() {
        toast('密码修改成功，其他会话已失效', 'mint');
      }
      return {
        doctor: doctor, form: form, store: window.store,
        noticeNew: noticeNew, noticeSound: noticeSound,
        save: save, changePassword: changePassword, go: go, toast: toast
      };
    },
    template:
      '<div>' +
        '<div class="page-head"><div><h2>个人设置</h2><p class="sub">展示资料由你维护；科室由管理员绑定，只读。</p></div>' +
          '<div class="page-head-actions"><button class="btn btn-primary" @click="save">保存修改</button></div></div>' +
        '<div class="settings-layout">' +
          '<section class="stack">' +
            '<Panel title="个人资料">' +
              '<div class="profile-inline"><Avatar :text="doctor.avatar" :size="56" tone="mint"></Avatar><div><strong>{{ doctor.name }}</strong><small>{{ doctor.dept }} · {{ doctor.title }}</small></div></div>' +
              '<div class="field-row" style="margin-top:16px">' +
                '<label class="field"><span>姓名</span><input v-model="form.name"></label>' +
                '<label class="field"><span>职称</span><input v-model="form.title"></label>' +
              '</div>' +
              '<label class="field" style="margin-top:12px"><span>科室（只读）</span><input :value="form.dept" readonly></label>' +
              '<label class="field" style="margin-top:12px"><span>简介</span><textarea v-model="form.intro" class="textarea"></textarea></label>' +
            '</Panel>' +
            '<Panel title="账号安全">' +
              '<div class="field-row"><label class="field"><span>旧密码</span><input type="password" placeholder="••••••••"></label><label class="field"><span>新密码</span><input type="password" placeholder="至少 8 位"></label></div>' +
              '<button class="btn" style="margin-top:12px" @click="changePassword">修改密码</button>' +
            '</Panel>' +
          '</section>' +
          '<aside class="stack">' +
            '<Panel title="工作状态">' +
              '<div class="setting-row"><div><strong>{{ store.doctorOnline ? \'在线接诊\' : \'离线\' }}</strong><small>离线时不接收新问诊单，已接诊单不受影响</small></div><Switch v-model="store.doctorOnline"></Switch></div>' +
              '<div class="notice" style="margin-top:12px"><Icon name="info"></Icon><span>工作状态为 P1 能力；P0 演示默认在线。</span></div>' +
            '</Panel>' +
            '<Panel title="通知设置">' +
              '<div class="setting-row"><div><strong>新问诊单提醒</strong><small>站内红点与工作台提示</small></div><Switch v-model="noticeNew"></Switch></div>' +
              '<div class="setting-row"><div><strong>声音提醒</strong><small>仅演示，不播放真实声音</small></div><Switch v-model="noticeSound"></Switch></div>' +
            '</Panel>' +
            '<div class="disclaimer"><Icon name="info"></Icon><span>医生不能自行修改科室；如需调整科室，请联系管理员。</span></div>' +
          '</aside>' +
        '</div>' +
      '</div>'
  });
})();
