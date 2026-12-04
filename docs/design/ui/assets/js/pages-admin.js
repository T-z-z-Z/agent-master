/* 澄明医疗 · 管理端页面 */
(function () {
  var ref = Vue.ref;
  var computed = Vue.computed;
  var go = window.go;
  var toast = window.toast;

  function pad(n) { return String(n).padStart(2, '0'); }

  /* ---------- 数据看板 ---------- */

  window.registerPage('AdminDashboard', {
    setup: function () {
      var range = ref('7 天');
      var ranges = ['今日', '7 天', '30 天'];
      var trend = computed(function () {
        if (range.value === '今日') {
          return {
            labels: window.MOCK.hourly.map(function (h) { return h.label + ':00'; }),
            calls: window.MOCK.hourly.map(function (h) { return h.value * 12; }),
            consults: window.MOCK.hourly.map(function (h) { return h.value; })
          };
        }
        if (range.value === '30 天') {
          var labels = [], calls = [], consults = [];
          for (var i = 29; i >= 0; i--) {
            var d = new Date(2026, 11, 4);
            d.setDate(d.getDate() - i);
            labels.push(pad(d.getMonth() + 1) + '-' + pad(d.getDate()));
            var base = window.MOCK.model.daily[i % 7];
            calls.push(base.calls + (i % 5) * 14);
            consults.push(base.consults + (i % 3) * 4);
          }
          return { labels: labels, calls: calls, consults: consults };
        }
        return {
          labels: window.MOCK.model.daily.map(function (d) { return d.label; }),
          calls: window.MOCK.model.daily.map(function (d) { return d.calls; }),
          consults: window.MOCK.model.daily.map(function (d) { return d.consults; })
        };
      });
      var series = computed(function () {
        return [
          { name: 'AI 调用', color: '#78a9ff', data: trend.value.calls },
          { name: '问诊量', color: '#6fe3c4', data: trend.value.consults }
        ];
      });
      var labelEvery = computed(function () {
        if (range.value === '30 天') return 4;
        if (range.value === '今日') return 2;
        return 1;
      });
      var deptBars = computed(function () {
        return window.MOCK.departments.map(function (d) {
          return { name: d.name, value: d.count, tone: 'mint' };
        });
      });
      var metrics = [
        { label: '总用户数', value: '2,418', unit: '人', delta: '较上月 +6.2%', tone: 'mint' },
        { label: '今日新增', value: '36', unit: '人', delta: '其中患者 31', tone: 'blue' },
        { label: '问诊总量', value: '1,284', unit: '单', delta: '今日已完成 163', tone: 'mint' },
        { label: 'AI 调用量', value: '8,642', unit: '次', delta: '降级 12 次', tone: 'blue' },
        { label: '医生处理量', value: '986', unit: '单', delta: '平均 12 分钟', tone: 'amber' }
      ];
      return {
        range: range, ranges: ranges, trend: trend, series: series, labelEvery: labelEvery,
        deptBars: deptBars, metrics: metrics, riskSplit: window.MOCK.riskSplit,
        ranking: window.MOCK.ranking, recent: window.MOCK.audit.slice(0, 4), go: go
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>数据看板</h2><p class="sub">数据来自业务记录与模型调用日志，包含初始化演示数据。</p></div>' +
          '<div class="page-head-actions"><div class="tabs"><button v-for="r in ranges" :key="r" :class="{active: range === r}" @click="range = r">{{ r }}</button></div></div>' +
        '</div>' +
        '<div class="metric-grid">' +
          '<StatCard v-for="m in metrics" :key="m.label" :label="m.label" :value="m.value" :unit="m.unit" :delta="m.delta" :tone="m.tone"></StatCard>' +
        '</div>' +
        '<div class="dashboard-grid">' +
          '<section class="stack">' +
            '<Panel title="问诊与调用趋势" :sub="range + \' · 按自然日聚合\'">' +
              '<template #actions><span class="legend-inline"><i style="background:#78a9ff"></i>AI 调用<i style="background:#6fe3c4"></i>问诊量</span></template>' +
              '<LineChart :series="series" :labels="trend.labels" :label-every="labelEvery" :height="250" dual></LineChart>' +
            '</Panel>' +
            '<div class="two-col">' +
              '<Panel title="科室分布" sub="按问诊量统计">' +
                '<Bars :items="deptBars" :max="486"></Bars>' +
              '</Panel>' +
              '<Panel title="风险等级分布" sub="近 30 天">' +
                '<div class="donut-wrap">' +
                  '<Donut :segments="riskSplit"></Donut>' +
                  '<div class="legend"><div v-for="r in riskSplit" :key="r.label" class="legend-item"><span class="legend-dot" :style="{background:r.color}"></span>{{ r.label }}<span class="value">{{ r.value }}%</span></div></div>' +
                '</div>' +
              '</Panel>' +
            '</div>' +
          '</section>' +
          '<aside class="stack">' +
            '<Panel title="实时动态" sub="最近关键操作">' +
              '<div class="activity-list">' +
                '<div v-for="a in recent" :key="a.time" class="activity-item">' +
                  '<span class="activity-dot"></span><div><strong>{{ a.action }}</strong><small>{{ a.actor }} · {{ a.target }}</small><time class="mono tiny muted">{{ a.time }}</time></div>' +
                '</div>' +
              '</div>' +
            '</Panel>' +
            '<Panel title="平台状态" sub="实时">' +
              '<div class="mini-stat-list">' +
                '<div><span>模型网关</span><strong style="color:var(--mint)">正常</strong></div>' +
                '<div><span>医生在线</span><strong class="mono">36</strong></div>' +
                '<div><span>待审核知识</span><strong class="mono">1</strong></div>' +
                '<div><span>坏例待处理</span><strong class="mono">1</strong></div>' +
              '</div>' +
            '</Panel>' +
            '<Panel title="统计口径">' +
              '<div class="notice"><Icon name="info"></Icon><span>初始化演示数据计入看板；降级调用单独计数，不计入真实成功率。</span></div>' +
              '<div class="notice notice--amber" style="margin-top:10px"><Icon name="alert"></Icon><span>症状类型分布读取问诊摘要中的统一分类字段。</span></div>' +
            '</Panel>' +
            '<div class="disclaimer"><Icon name="info"></Icon><span>管理端不展示患者完整问诊对话；质量分析仅查看脱敏样本。</span></div>' +
          '</aside>' +
        '</div>' +
        '<Panel title="医生处理排行" sub="按已完成问诊量 · 近 30 天" style="margin-top:14px">' +
          '<div class="table-wrap"><table class="table"><thead><tr><th>医生</th><th>科室</th><th>已完成</th><th>平均时长</th><th>效率</th></tr></thead><tbody>' +
            '<tr v-for="(d, i) in ranking" :key="d.name"><td><span class="cell-main">{{ d.name }}</span><span class="cell-sub">排名 {{ i + 1 }}</span></td><td>{{ d.dept }}</td><td class="mono">{{ d.done }}</td><td class="mono">{{ d.avg }}</td><td><div class="bar-track" style="width:120px"><div class="bar-fill" :style="{width: Math.min(100, d.done / 1.4) + \'%\'}"></div></div></td></tr>' +
          '</tbody></table></div>' +
        '</Panel>' +
      '</div>'
  });

  /* ---------- 用户管理 ---------- */

  window.registerPage('AdminUsers', {
    setup: function () {
      var tab = ref('患者');
      var tabs = ['患者', '医生'];
      var search = ref('');
      var list = computed(function () {
        var source = tab.value === '患者' ? window.store.users.patients : window.store.users.doctors;
        var q = search.value.trim();
        if (!q) return source;
        return source.filter(function (u) {
          return (u.name + u.account + (u.dept || '')).indexOf(q) > -1;
        });
      });
      var createOpen = ref(false);
      var newDoctor = ref({ name: '', account: '', dept: '呼吸内科', title: '主治医师', password: 'Demo@1234' });
      function toggleStatus(user) {
        if (tab.value === '患者') {
          user.status = user.status === '正常' ? '禁用' : '正常';
          toast(user.name + ' 已' + (user.status === '禁用' ? '禁用，现有会话失效' : '启用'), user.status === '禁用' ? 'amber' : 'mint');
        } else {
          user.status = user.status === '在线' ? '离线' : '在线';
          toast(user.name + ' 已切换为' + user.status, 'mint');
        }
      }
      function resetPassword(user) {
        toast('已为 ' + user.name + ' 生成一次性临时密码', 'mint');
      }
      function createDoctor() {
        if (!newDoctor.value.name.trim() || !newDoctor.value.account.trim() || !newDoctor.value.dept) {
          toast('请填写姓名、账号与科室', 'amber');
          return;
        }
        window.store.users.doctors.push({
          id: 'D-' + (60 + window.store.users.doctors.length),
          name: newDoctor.value.name.trim(),
          account: newDoctor.value.account.trim(),
          dept: newDoctor.value.dept,
          title: newDoctor.value.title,
          status: '在线',
          done: 0
        });
        toast('医生账号已创建，可使用初始密码登录', 'mint');
        createOpen.value = false;
        newDoctor.value = { name: '', account: '', dept: '呼吸内科', title: '主治医师', password: 'Demo@1234' };
      }
      return {
        tab: tab, tabs: tabs, search: search, list: list,
        createOpen: createOpen, newDoctor: newDoctor,
        toggleStatus: toggleStatus, resetPassword: resetPassword, createDoctor: createDoctor,
        go: go, toast: toast
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>用户管理</h2><p class="sub">管理员仅可见账号资料与统计信息，不可查看完整问诊对话。</p></div>' +
          '<div class="page-head-actions"><button class="btn btn-primary" @click="createOpen = true"><Icon name="plus"></Icon>创建医生</button></div>' +
        '</div>' +
        '<div class="toolbar">' +
          '<div class="tabs"><button v-for="t in tabs" :key="t" :class="{active: tab === t}" @click="tab = t">{{ t }}</button></div>' +
          '<div class="search-field"><Icon name="search"></Icon><input v-model="search" placeholder="搜索姓名、账号或科室…"></div>' +
        '</div>' +
        '<Panel flat>' +
          '<div class="table-wrap"><table class="table">' +
            '<thead v-if="tab === \'患者\'"><tr><th>患者</th><th>账号</th><th>注册时间</th><th>问诊数</th><th>状态</th><th style="text-align:right">操作</th></tr></thead>' +
            '<thead v-else><tr><th>医生</th><th>科室</th><th>职称</th><th>已完成</th><th>状态</th><th style="text-align:right">操作</th></tr></thead>' +
            '<tbody v-if="tab === \'患者\'">' +
              '<tr v-for="u in list" :key="u.id"><td><span class="cell-main">{{ u.name }}</span><span class="cell-sub">{{ u.id }}</span></td><td class="mono">{{ u.account }}</td><td class="mono">{{ u.joined }}</td><td class="mono">{{ u.visits }}</td><td><Tag :tone="u.status === \'正常\' ? \'mint\' : \'coral\'">{{ u.status }}</Tag></td><td><div class="table-actions"><button class="btn btn-sm btn-ghost" @click="resetPassword(u)">重置密码</button><button class="btn btn-sm" :class="u.status === \'正常\' ? \'btn-danger\' : \'btn-ghost\'" @click="toggleStatus(u)">{{ u.status === \'正常\' ? \'禁用\' : \'启用\' }}</button></div></td></tr>' +
              '<tr v-if="!list.length"><td colspan="6"><Empty text="没有匹配的患者"></Empty></td></tr>' +
            '</tbody>' +
            '<tbody v-else>' +
              '<tr v-for="u in list" :key="u.id"><td><span class="cell-main">{{ u.name }}</span><span class="cell-sub">{{ u.account }}</span></td><td>{{ u.dept }}</td><td>{{ u.title }}</td><td class="mono">{{ u.done }}</td><td><Tag :tone="u.status === \'在线\' ? \'mint\' : \'muted\'">{{ u.status }}</Tag></td><td><div class="table-actions"><button class="btn btn-sm btn-ghost" @click="resetPassword(u)">重置密码</button><button class="btn btn-sm" :class="u.status === \'在线\' ? \'btn-danger\' : \'btn-ghost\'" @click="toggleStatus(u)">{{ u.status === \'在线\' ? \'设为离线\' : \'设为在线\' }}</button></div></td></tr>' +
              '<tr v-if="!list.length"><td colspan="6"><Empty text="没有匹配的医生"></Empty></td></tr>' +
            '</tbody>' +
          '</table></div>' +
          '<div class="table-foot"><span class="tiny muted">演示数据 · 共 {{ list.length }} 条</span><div class="pager"><button class="btn btn-sm btn-ghost" disabled>上一页</button><span class="mono tiny">1 / 1</span><button class="btn btn-sm btn-ghost" disabled>下一页</button></div></div>' +
        '</Panel>' +
        '<div class="notice" style="margin-top:14px"><Icon name="shield"></Icon><span>被禁用账号立即无法登录、已登录会话失效；医生账号必须绑定科室才能接诊。</span></div>' +
        '<Modal :open="createOpen" title="创建医生账号" sub="演示阶段以管理员创建代替资质审核" @close="createOpen = false">' +
          '<div class="field-row"><label class="field"><span>姓名</span><input v-model="newDoctor.name" placeholder="例如：顾清"></label><label class="field"><span>账号</span><input v-model="newDoctor.account" placeholder="guqing@demo"></label></div>' +
          '<div class="field-row" style="margin-top:12px"><label class="field"><span>科室</span><select v-model="newDoctor.dept"><option>呼吸内科</option><option>心内科</option><option>皮肤科</option><option>儿科</option></select></label><label class="field"><span>职称</span><select v-model="newDoctor.title"><option>主治医师</option><option>副主任医师</option><option>住院医师</option></select></label></div>' +
          '<label class="field" style="margin-top:12px"><span>初始密码</span><input v-model="newDoctor.password"></label>' +
          '<div class="notice" style="margin-top:12px"><Icon name="info"></Icon><span>初始密码需满足强度要求，首次登录后建议修改。</span></div>' +
          '<template #footer><button class="btn btn-ghost" @click="createOpen = false">取消</button><button class="btn btn-primary" @click="createDoctor">创建账号</button></template>' +
        '</Modal>' +
      '</div>'
  });

  /* ---------- 知识库管理 ---------- */

  window.registerPage('AdminKnowledge', {
    setup: function () {
      var status = ref('全部');
      var statuses = ['全部', '待审核', '已发布', '已驳回', '已下架'];
      var search = ref('');
      var list = computed(function () {
        var q = search.value.trim();
        return window.store.knowledge.filter(function (k) {
          var matchStatus = status.value === '全部' || k.status === status.value;
          var matchQuery = !q || (k.title + k.category + k.summary).indexOf(q) > -1;
          return matchStatus && matchQuery;
        });
      });
      var counts = computed(function () {
        var result = { '全部': window.store.knowledge.length, '待审核': 0, '已发布': 0, '已驳回': 0, '已下架': 0 };
        window.store.knowledge.forEach(function (k) { result[k.status] += 1; });
        return result;
      });
      var reviewItem = ref(null);
      var rejectReason = ref('');
      var uploadOpen = ref(false);
      var uploadName = ref('');
      function approve() {
        if (!reviewItem.value) return;
        reviewItem.value.status = '已发布';
        toast('知识条目已审核通过并进入检索集合', 'mint');
        reviewItem.value = null;
        rejectReason.value = '';
      }
      function reject() {
        if (!reviewItem.value) return;
        if (!rejectReason.value.trim()) {
          toast('驳回必须填写原因', 'amber');
          return;
        }
        reviewItem.value.status = '已驳回';
        toast('已驳回，原因将展示给内容创建者', 'coral');
        reviewItem.value = null;
        rejectReason.value = '';
      }
      function submitUpload() {
        if (!uploadName.value.trim()) {
          toast('请选择或输入文档名', 'amber');
          return;
        }
        var title = uploadName.value.replace(/\.(pdf|docx|txt)$/i, '');
        window.store.knowledge.unshift({
          id: 'K-' + (100 + window.store.knowledge.length),
          title: title,
          category: '待分类',
          status: '待审核',
          source: '上传文档 · ' + uploadName.value,
          updated: '12-04 10:20',
          summary: '系统已提取正文并生成摘要与关键词，等待管理员审核。',
          keywords: ['待分类', '自动解析'],
          body: '上传文档已解析，管理员可编辑分类与摘要后审核。'
        });
        uploadOpen.value = false;
        uploadName.value = '';
        toast('文档已解析并进入待审核', 'mint');
      }
      return {
        status: status, statuses: statuses, search: search, list: list, counts: counts,
        reviewItem: reviewItem, rejectReason: rejectReason,
        uploadOpen: uploadOpen, uploadName: uploadName,
        knowledgeTone: window.knowledgeTone,
        approve: approve, reject: reject, submitUpload: submitUpload,
        go: go, toast: toast
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>知识库管理</h2><p class="sub">只有审核通过的内容才能被患者咨询与医生检索使用。</p></div>' +
          '<div class="page-head-actions"><button class="btn btn-primary" @click="uploadOpen = true"><Icon name="upload"></Icon>上传文档</button></div>' +
        '</div>' +
        '<div class="stat-grid" style="margin-bottom:16px">' +
          '<StatCard label="已发布" :value="counts[\'已发布\']" unit="条" delta="可被检索" tone="mint"></StatCard>' +
          '<StatCard label="待审核" :value="counts[\'待审核\']" unit="条" delta="需要人工确认" tone="amber"></StatCard>' +
          '<StatCard label="已驳回" :value="counts[\'已驳回\']" unit="条" delta="可编辑重提" tone="coral"></StatCard>' +
          '<StatCard label="已下架" :value="counts[\'已下架\']" unit="条" delta="重新上架需审核" tone="blue"></StatCard>' +
        '</div>' +
        '<div class="toolbar">' +
          '<div class="tabs"><button v-for="s in statuses" :key="s" :class="{active: status === s}" @click="status = s">{{ s }}<span v-if="counts[s]" class="tab-count">{{ counts[s] }}</span></button></div>' +
          '<div class="search-field"><Icon name="search"></Icon><input v-model="search" placeholder="搜索标题、分类或摘要…"></div>' +
        '</div>' +
        '<Panel flat>' +
          '<div class="table-wrap"><table class="table">' +
            '<thead><tr><th>标题</th><th>分类</th><th>状态</th><th>来源</th><th>更新时间</th><th style="text-align:right">操作</th></tr></thead>' +
            '<tbody>' +
              '<tr v-for="k in list" :key="k.id">' +
                '<td><span class="cell-main">{{ k.title }}</span><span class="cell-sub">{{ k.id }} · {{ k.keywords.join(\' / \') }}</span></td>' +
                '<td>{{ k.category }}</td>' +
                '<td><Tag :tone="knowledgeTone(k.status)">{{ k.status }}</Tag></td>' +
                '<td class="small">{{ k.source }}</td>' +
                '<td class="mono">{{ k.updated }}</td>' +
                '<td><div class="table-actions"><button class="btn btn-sm btn-ghost" @click="reviewItem = k">{{ k.status === \'待审核\' ? \'审核\' : \'查看\' }}</button></div></td>' +
              '</tr>' +
              '<tr v-if="!list.length"><td colspan="6"><Empty text="当前筛选下没有内容"></Empty></td></tr>' +
            '</tbody>' +
          '</table></div>' +
        '</Panel>' +
        '<Modal :open="reviewItem !== null" :title="reviewItem ? reviewItem.title : \'\'" :sub="reviewItem ? reviewItem.source : \'\'" @close="reviewItem = null; rejectReason = \'\'" wide>' +
          '<div v-if="reviewItem" class="review-doc">' +
            '<div class="review-meta"><Tag :tone="knowledgeTone(reviewItem.status)">{{ reviewItem.status }}</Tag><span class="mono tiny muted">{{ reviewItem.updated }}</span></div>' +
            '<div class="record-section"><span>自动摘要</span><p>{{ reviewItem.summary }}</p></div>' +
            '<div class="record-section"><span>关键词</span><p>{{ reviewItem.keywords.join(\'、\') }}</p></div>' +
            '<div class="record-section"><span>正文预览</span><p>{{ reviewItem.body }}</p></div>' +
            '<div class="notice notice--amber"><Icon name="alert"></Icon><span>知识内容需标注“科普内容，不构成诊疗建议”。</span></div>' +
            '<div v-if="reviewItem.status === \'待审核\'" style="margin-top:14px">' +
              '<label class="field"><span>驳回原因（驳回时必填）</span><textarea v-model="rejectReason" placeholder="说明需要修改的内容…"></textarea></label>' +
              '<div class="review-actions"><button class="btn btn-danger" @click="reject">驳回</button><button class="btn btn-primary" @click="approve">审核通过并发布</button></div>' +
            '</div>' +
            '<div v-else class="notice" style="margin-top:14px"><Icon name="info"></Icon><span>当前状态不可审核。已下架内容重新上架需重新审核。</span></div>' +
          '</div>' +
        '</Modal>' +
        '<Modal :open="uploadOpen" title="上传知识文档" sub="支持 PDF / DOCX / TXT，演示环境仅记录文件名" @close="uploadOpen = false">' +
          '<div class="upload-zone" @click="uploadName = \'上呼吸道感染护理指南.pdf\'"><Icon name="upload" :size="24"></Icon><strong>{{ uploadName || \'选择文档\' }}</strong><small>上传后自动解析正文、摘要与关键词</small></div>' +
          '<label class="field" style="margin-top:14px"><span>文档名</span><input v-model="uploadName" placeholder="上呼吸道感染护理指南.pdf"></label>' +
          '<div class="notice" style="margin-top:12px"><Icon name="info"></Icon><span>解析失败不会产生半成品条目；成功后进入待审核状态。</span></div>' +
          '<template #footer><button class="btn btn-ghost" @click="uploadOpen = false">取消</button><button class="btn btn-primary" @click="submitUpload">解析并提交</button></template>' +
        '</Modal>' +
      '</div>'
  });

  /* ---------- 模型监控 ---------- */

  window.registerPage('AdminMonitor', {
    setup: function () {
      var range = ref('7 天');
      var ranges = ['今日', '7 天', '30 天'];
      var alertOn = ref(false);
      var selectedSample = ref(null);
      var samples = window.MOCK.model.samples;
      var series = computed(function () {
        return [{ name: '调用量', color: '#78a9ff', data: window.MOCK.model.daily.map(function (d) { return d.calls; }) }];
      });
      var labels = computed(function () { return window.MOCK.model.daily.map(function (d) { return d.label; }); });
      var taskBars = computed(function () {
        return window.MOCK.model.tasks.map(function (t) { return { name: t.name, value: t.value, tone: t.tone }; });
      });
      function score(sample, value) {
        window.store.qualityScores[sample.id] = value;
        toast('已记录 ' + value + ' 分评分', 'mint');
      }
      function sampleScore(sample) {
        return window.store.qualityScores[sample.id] || sample.score;
      }
      return {
        range: range, ranges: ranges, alertOn: alertOn, selectedSample: selectedSample,
        samples: samples, series: series, labels: labels, taskBars: taskBars,
        badCases: window.MOCK.model.badCases, stats: window.MOCK.model.stats,
        score: score, sampleScore: sampleScore, store: window.store, go: go, toast: toast
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>模型监控</h2><p class="sub">真实调用与降级调用分开统计；质量分析只查看脱敏样本。</p></div>' +
          '<div class="page-head-actions">' +
            '<div class="tabs"><button v-for="r in ranges" :key="r" :class="{active: range === r}" @click="range = r">{{ r }}</button></div>' +
            '<Switch v-model="store.demoMode" label="演示模式"></Switch>' +
          '</div>' +
        '</div>' +
        '<div class="metric-grid">' +
          '<StatCard label="调用次数" :value="stats.calls.toLocaleString()" unit="次" delta="真实调用" tone="blue"></StatCard>' +
          '<StatCard label="成功率" :value="stats.success" unit="" delta="降级不计入" tone="mint"></StatCard>' +
          '<StatCard label="平均耗时" :value="stats.avg" unit="" delta="目标 ≤ 2.0s" tone="mint"></StatCard>' +
          '<StatCard label="Token 用量" :value="stats.tokens" unit="" delta="输入 + 输出" tone="blue"></StatCard>' +
          '<StatCard label="降级调用" :value="stats.degraded" unit="次" delta="单独统计" tone="amber"></StatCard>' +
        '</div>' +
        '<div v-if="alertOn" class="notice notice--coral" style="margin:14px 0"><Icon name="alert"></Icon><span>失败率 3.2% 已超过阈值 3%；平均耗时 5.4s 超过阈值 5s。请检查模型服务。</span></div>' +
        '<div v-else class="notice" style="margin:14px 0"><Icon name="shield"></Icon><span>当前失败率 {{ stats.failRate }}，平均耗时 {{ stats.avg }}，均在阈值内。可切换“演示模式”验证降级链路。</span></div>' +
        '<div class="monitor-grid">' +
          '<section class="stack">' +
            '<Panel title="调用趋势" sub="近 7 天真实调用">' +
              '<LineChart :series="series" :labels="labels" :height="220"></LineChart>' +
            '</Panel>' +
            '<Panel title="任务类型分布" sub="按调用量">' +
              '<Bars :items="taskBars" :max="3820"></Bars>' +
            '</Panel>' +
            '<Panel title="质量抽样" sub="管理员人工评分 · 1–5 分">' +
              '<div class="quality-list">' +
                '<div v-for="s in samples" :key="s.id" class="quality-item">' +
                  '<div class="quality-head"><div><strong>{{ s.scene }}</strong><small class="mono">{{ s.id }} · {{ s.time }}</small></div><ScoreStars :score="sampleScore(s)"></ScoreStars></div>' +
                  '<p>{{ s.summary }}</p>' +
                  '<div class="quality-actions"><button class="btn btn-sm btn-ghost" @click="selectedSample = s">查看脱敏对话</button><div class="score-buttons"><button v-for="n in [1,2,3,4,5]" :key="n" class="score-btn" :class="{active: sampleScore(s) === n}" @click="score(s, n)">{{ n }}</button></div></div>' +
                '</div>' +
              '</div>' +
            '</Panel>' +
          '</section>' +
          '<aside class="stack">' +
            '<Panel title="告警设置">' +
              '<div class="setting-row"><div><strong>模拟异常告警</strong><small>仅用于演示告警样式</small></div><Switch v-model="alertOn"></Switch></div>' +
              '<div class="mini-stat-list" style="margin-top:10px"><div><span>失败率阈值</span><strong class="mono">3%</strong></div><div><span>耗时阈值</span><strong class="mono">5s</strong></div></div>' +
            '</Panel>' +
            '<Panel title="坏例库" sub="低质量回答">' +
              '<div class="badcase-list">' +
                '<div v-for="b in badCases" :key="b.id" class="badcase-item"><div><strong>{{ b.scene }}</strong><small>{{ b.issue }}</small></div><Tag :tone="b.status === \'待处理\' ? \'amber\' : \'muted\'">{{ b.status }}</Tag></div>' +
              '</div>' +
            '</Panel>' +
            '<div class="disclaimer"><Icon name="info"></Icon><span>调用记录只保存脱敏摘要；降级调用不产生 Token，不计入成功率。</span></div>' +
          '</aside>' +
        '</div>' +
        '<Modal :open="selectedSample !== null" :title="selectedSample ? selectedSample.scene : \'\'" sub="脱敏样本 · 隐去姓名与联系方式" @close="selectedSample = null">' +
          '<div v-if="selectedSample">' +
            '<div class="record-section"><span>脱敏输入</span><p>{{ selectedSample.redacted }}</p></div>' +
            '<div class="record-section"><span>输出摘要</span><p>{{ selectedSample.summary }}</p></div>' +
            '<div class="record-section"><span>评分</span><p><ScoreStars :score="sampleScore(selectedSample)"></ScoreStars></p></div>' +
            '<div class="notice notice--amber"><Icon name="alert"></Icon><span>质量评分仅用于演示，不构成对模型能力的正式评估。</span></div>' +
          '</div>' +
        '</Modal>' +
      '</div>'
  });

  /* ---------- 系统设置 ---------- */

  window.registerPage('AdminSettings', {
    setup: function () {
      var tab = ref('参数配置');
      var tabs = ['参数配置', '模型参数', '权限管理', '审计日志'];
      var params = ref({
        maxRounds: 10,
        dailyLimit: 20,
        uploadSize: 10,
        timeout: 72,
        disclaimer: '本平台为教学演示系统，AI 生成内容仅供参考，不能替代执业医师的诊断与治疗。'
      });
      var model = ref({
        provider: '演示模型网关',
        name: 'claude-demo',
        temperature: 0.4,
        maxTokens: 1200,
        failThreshold: 3,
        latencyThreshold: 5
      });
      var roles = ref([
        { name: '超级管理员', desc: '全部菜单与操作权限', perms: { dashboard: true, users: true, knowledge: true, monitor: true, settings: true } },
        { name: '内容管理员', desc: '知识库审核与内容管理', perms: { dashboard: true, users: false, knowledge: true, monitor: false, settings: false } }
      ]);
      function save() {
        toast('配置已保存，对后续请求生效', 'mint');
      }
      function saveModel() {
        toast('模型参数已保存，下一次调用生效', 'mint');
      }
      function resetDemo() {
        toast('演示数据已重置（演示环境不执行真实重置）', 'amber');
      }
      return {
        tab: tab, tabs: tabs, params: params, model: model, roles: roles,
        audit: window.MOCK.audit, store: window.store,
        save: save, saveModel: saveModel, resetDemo: resetDemo, go: go, toast: toast
      };
    },
    template:
      '<div>' +
        '<div class="page-head">' +
          '<div><h2>系统设置</h2><p class="sub">参数、模型、权限与审计。关键变更会写入认证模块的审计日志。</p></div>' +
          '<div class="page-head-actions"><button class="btn btn-primary" @click="save"><Icon name="check"></Icon>保存设置</button></div>' +
        '</div>' +
        '<div class="tab-underline" style="margin-bottom:16px"><button v-for="t in tabs" :key="t" :class="{active: tab === t}" @click="tab = t">{{ t }}</button></div>' +
        '<div v-if="tab === \'参数配置\'" class="settings-grid">' +
          '<Panel title="业务参数" sub="修改后对后续请求生效，无需重启">' +
            '<div class="field-row"><label class="field"><span>单次问诊最大轮数</span><input type="number" v-model.number="params.maxRounds"></label><label class="field"><span>单日问诊上限</span><input type="number" v-model.number="params.dailyLimit"></label></div>' +
            '<div class="field-row" style="margin-top:12px"><label class="field"><span>上传大小限制（MB）</span><input type="number" v-model.number="params.uploadSize"></label><label class="field"><span>待处理超时（小时）</span><input type="number" v-model.number="params.timeout"></label></div>' +
            '<label class="field" style="margin-top:12px"><span>免责声明文案</span><textarea v-model="params.disclaimer" class="textarea"></textarea></label>' +
            '<div class="notice notice--amber" style="margin-top:12px"><Icon name="alert"></Icon><span>免责声明修改后三端同步展示；超时阈值修改后对后续判定生效。</span></div>' +
          '</Panel>' +
          '<Panel title="演示控制">' +
            '<div class="setting-row"><div><strong>演示模式</strong><small>开启后 AI 任务直接走降级，不发起真实调用</small></div><Switch v-model="store.demoMode"></Switch></div>' +
            '<div class="setting-row"><div><strong>重置演示数据</strong><small>只清除演示数据，保留管理员与系统配置</small></div><button class="btn btn-sm btn-danger" @click="resetDemo">重置</button></div>' +
            '<div class="notice" style="margin-top:12px"><Icon name="info"></Icon><span>演示模式开关为 P1；自动降级必须在 P0 阶段完成。</span></div>' +
          '</Panel>' +
        '</div>' +
        '<div v-if="tab === \'模型参数\'" class="settings-grid">' +
          '<Panel title="模型配置" sub="统一经模型网关调用">' +
            '<label class="field"><span>供应商 / 网关</span><input v-model="model.provider" readonly></label>' +
            '<label class="field" style="margin-top:12px"><span>模型名称</span><input v-model="model.name"></label>' +
            '<div class="field-row" style="margin-top:12px"><label class="field"><span>温度</span><input type="number" step="0.1" v-model.number="model.temperature"></label><label class="field"><span>最大输出长度</span><input type="number" v-model.number="model.maxTokens"></label></div>' +
            '<button class="btn btn-primary" style="margin-top:14px" @click="saveModel">保存模型参数</button>' +
          '</Panel>' +
          '<Panel title="告警阈值">' +
            '<div class="field-row"><label class="field"><span>失败率阈值（%）</span><input type="number" v-model.number="model.failThreshold"></label><label class="field"><span>平均耗时阈值（s）</span><input type="number" v-model.number="model.latencyThreshold"></label></div>' +
            '<div class="notice" style="margin-top:12px"><Icon name="info"></Icon><span>模型监控页读取这里的阈值；超过阈值时页面提示告警。</span></div>' +
          '</Panel>' +
        '</div>' +
        '<div v-if="tab === \'权限管理\'" class="stack">' +
          '<Panel title="管理员角色" sub="至少保留超级管理员与内容管理员">' +
            '<div class="role-list">' +
              '<div v-for="role in roles" :key="role.name" class="role-card">' +
                '<div class="role-head"><div><strong>{{ role.name }}</strong><small>{{ role.desc }}</small></div><Tag tone="mint">启用</Tag></div>' +
                '<div class="perm-grid">' +
                  '<label class="perm"><Switch v-model="role.perms.dashboard"></Switch><span>数据看板</span></label>' +
                  '<label class="perm"><Switch v-model="role.perms.users"></Switch><span>用户管理</span></label>' +
                  '<label class="perm"><Switch v-model="role.perms.knowledge"></Switch><span>知识库</span></label>' +
                  '<label class="perm"><Switch v-model="role.perms.monitor"></Switch><span>模型监控</span></label>' +
                  '<label class="perm"><Switch v-model="role.perms.settings"></Switch><span>系统设置</span></label>' +
                '</div>' +
              '</div>' +
            '</div>' +
            '<div class="notice notice--amber" style="margin-top:12px"><Icon name="alert"></Icon><span>权限变更后菜单与接口权限即时收敛；不允许移除最后一个可管理权限的账号。</span></div>' +
          '</Panel>' +
        '</div>' +
        '<div v-if="tab === \'审计日志\'" class="stack">' +
          '<Panel title="审计日志" sub="读取认证模块的唯一审计实体" flat>' +
            '<div class="table-wrap"><table class="table"><thead><tr><th>时间</th><th>操作人</th><th>动作</th><th>对象</th><th>结果</th></tr></thead><tbody>' +
              '<tr v-for="a in audit" :key="a.time"><td class="mono">{{ a.time }}</td><td>{{ a.actor }}</td><td>{{ a.action }}</td><td>{{ a.target }}</td><td><Tag tone="mint">{{ a.result }}</Tag></td></tr>' +
            '</tbody></table></div>' +
            '<div class="notice" style="margin-top:12px"><Icon name="shield"></Icon><span>日志只读，不记录密码与完整对话；关键操作均需二次确认。</span></div>' +
          '</Panel>' +
        '</div>' +
      '</div>'
  });
})();
