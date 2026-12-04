/* 澄明医疗 · 共享 Vue 组件 */
(function () {
  var UI = {};

  UI.Icon = {
    props: {
      name: { type: String, required: true },
      size: { type: [Number, String], default: 18 }
    },
    template: '<svg class="icon" :width="size" :height="size" aria-hidden="true"><use :href="\'#i-\' + name"></use></svg>'
  };

  UI.Avatar = {
    props: {
      text: { type: String, default: '?' },
      size: { type: Number, default: 36 },
      tone: { type: String, default: '' }
    },
    computed: {
      fontSize: function () { return Math.round(this.size * 0.4); }
    },
    template: '<span class="avatar" :class="{\'avatar-mint\': tone === \'mint\'}" :style="{width: size + \'px\', height: size + \'px\', fontSize: fontSize + \'px\'}">{{ text }}</span>'
  };

  UI.Tag = {
    props: {
      tone: { type: String, default: 'muted' },
      dot: { type: Boolean, default: true }
    },
    template: '<span class="tag" :class="\'tag-\' + tone"><i v-if="dot" class="dot"></i><slot></slot></span>'
  };

  UI.StatusTag = {
    props: { status: { type: String, required: true } },
    computed: {
      tone: function () { return window.statusTone(this.status); }
    },
    template: '<Tag :tone="tone">{{ status }}</Tag>'
  };

  UI.RiskTag = {
    props: { risk: { type: String, required: true } },
    computed: {
      tone: function () { return window.riskTone(this.risk); }
    },
    template: '<Tag :tone="tone">{{ risk }}风险</Tag>'
  };

  UI.Panel = {
    props: {
      title: { type: String, default: '' },
      sub: { type: String, default: '' },
      accent: { type: Boolean, default: false },
      notched: { type: Boolean, default: false },
      flat: { type: Boolean, default: false }
    },
    template:
      '<section class="panel" :class="{\'panel--accent\': accent, \'panel--notched\': notched, \'panel--flat\': flat}">' +
        '<div class="panel-head" v-if="title || $slots.actions">' +
          '<div><div class="panel-title">{{ title }}</div><div class="panel-sub" v-if="sub">{{ sub }}</div></div>' +
          '<div class="panel-actions"><slot name="actions"></slot></div>' +
        '</div>' +
        '<slot></slot>' +
      '</section>'
  };

  UI.Sparkline = {
    props: {
      data: { type: Array, default: function () { return []; } },
      tone: { type: String, default: 'mint' }
    },
    computed: {
      paths: function () {
        var d = this.data;
        if (!d.length) return { line: '', area: '' };
        var min = Math.min.apply(null, d);
        var max = Math.max.apply(null, d);
        var span = (max - min) || 1;
        var pts = d.map(function (v, i) {
          var x = 2 + (i / Math.max(d.length - 1, 1)) * 64;
          var y = 20 - ((v - min) / span) * 15;
          return [x, y];
        });
        var line = 'M' + pts.map(function (p) { return p[0].toFixed(1) + ',' + p[1].toFixed(1); }).join(' L');
        return { line: line, area: line + ' L66,22 L2,22 Z' };
      },
      color: function () {
        if (this.tone === 'blue') return 'var(--blue)';
        if (this.tone === 'amber') return 'var(--amber)';
        if (this.tone === 'coral') return 'var(--coral)';
        return 'var(--mint)';
      }
    },
    template:
      '<svg class="spark" viewBox="0 0 68 24" :style="{color: color}" aria-hidden="true">' +
        '<path class="area" :d="paths.area"></path>' +
        '<path class="line" :d="paths.line" pathLength="1"></path>' +
      '</svg>'
  };

  UI.StatCard = {
    props: {
      label: { type: String, required: true },
      value: { type: [String, Number], required: true },
      unit: { type: String, default: '' },
      delta: { type: String, default: '' },
      tone: { type: String, default: 'mint' },
      spark: { type: Array, default: null }
    },
    template:
      '<div class="stat-card" :class="\'stat-card--\' + tone">' +
        '<div class="stat-label">{{ label }}</div>' +
        '<div class="stat-value">{{ value }}<span class="unit" v-if="unit">{{ unit }}</span></div>' +
        '<div class="stat-foot"><span>{{ delta }}</span>' +
          '<Sparkline v-if="spark" :data="spark" :tone="tone"></Sparkline>' +
        '</div>' +
      '</div>'
  };

  UI.EcgLine = {
    props: {
      height: { type: Number, default: 110 },
      muted: { type: Boolean, default: false }
    },
    data: function () {
      return {
        path: 'M0,60 L54,60 L66,60 L72,46 L78,78 L86,60 L146,60 L158,60 L166,32 L174,90 L182,60 L246,60 L306,60 L318,60 L326,48 L334,74 L342,60 L424,60 L486,60 L498,60 L506,40 L514,82 L522,60 L600,60'
      };
    },
    template:
      '<svg class="ecg" :class="{\'ecg--muted\': muted}" :style="{height: height + \'px\'}" viewBox="0 0 600 120" preserveAspectRatio="none" aria-hidden="true">' +
        '<path class="ecg-baseline" d="M0,60 L600,60"></path>' +
        '<path class="ecg-path" :d="path" pathLength="1" vector-effect="non-scaling-stroke"></path>' +
        '<circle class="ecg-dot" cx="600" cy="60" r="3"></circle>' +
      '</svg>'
  };

  UI.LineChart = {
    props: {
      series: { type: Array, required: true },
      labels: { type: Array, required: true },
      height: { type: Number, default: 220 },
      labelEvery: { type: Number, default: 1 },
      dual: { type: Boolean, default: false }
    },
    computed: {
      maxValue: function () {
        var max = 0;
        this.series.forEach(function (s) {
          s.data.forEach(function (v) { if (v > max) max = v; });
        });
        return max || 1;
      },
      maxima: function () {
        return this.series.map(function (s) {
          return Math.max.apply(null, s.data) || 1;
        });
      },
      primaryMax: function () { return this.dual ? (this.maxima[0] || 1) : this.maxValue; },
      secondaryMax: function () { return this.maxima[1] || 1; },
      yTicks: function () {
        var max = this.primaryMax;
        return [max, Math.round(max * 0.66), Math.round(max * 0.33), 0];
      },
      secondaryTicks: function () {
        var max = this.secondaryMax;
        return [max, Math.round(max * 0.66), Math.round(max * 0.33), 0];
      },
      xPoints: function () {
        var count = this.labels.length;
        var left = 38, right = this.dual ? 574 : 610;
        return this.labels.map(function (_, i) {
          return left + (i / Math.max(count - 1, 1)) * (right - left);
        });
      },
      xLabels: function () {
        var self = this;
        return this.labels.map(function (label, i) {
          return {
            label: label,
            x: self.xPoints[i],
            show: i % self.labelEvery === 0 || i === self.labels.length - 1,
            anchor: i === 0 ? 'start' : (i === self.labels.length - 1 ? 'end' : 'middle')
          };
        });
      }
    },
    methods: {
      points: function (data, max) {
        var self = this;
        var top = 14, bottom = 190;
        var ceiling = max || this.maxValue;
        return data.map(function (v, i) {
          var x = self.xPoints[i];
          var y = bottom - (v / ceiling) * (bottom - top);
          return [x, y];
        });
      },
      linePath: function (data, max) {
        return 'M' + this.points(data, max).map(function (p) { return p[0].toFixed(1) + ',' + p[1].toFixed(1); }).join(' L');
      },
      areaPath: function (data, max) {
        var pts = this.points(data, max);
        if (!pts.length) return '';
        return this.linePath(data, max) + ' L' + pts[pts.length - 1][0].toFixed(1) + ',190 L' + pts[0][0].toFixed(1) + ',190 Z';
      }
    },
    template:
      '<svg class="chart" :viewBox="\'0 0 620 \' + height" role="img" aria-label="趋势图">' +
        '<g>' +
          '<line v-for="(t, i) in yTicks" :key="\'g\' + i" class="grid-line" x1="38" :y1="14 + i * 58" :x2="dual ? 574 : 610" :y2="14 + i * 58"></line>' +
          '<text v-for="(t, i) in yTicks" :key="\'y\' + i" x="0" :y="18 + i * 58">{{ t }}</text>' +
          '<g v-if="dual && series.length > 1"><text v-for="(t, i) in secondaryTicks" :key="\'sy\' + i" :x="612" :y="18 + i * 58" text-anchor="end" :fill="series[1].color">{{ t }}</text></g>' +
        '</g>' +
        '<g v-for="(s, si) in series" :key="\'s\' + si">' +
          '<path class="series-area" :d="areaPath(s.data, maxima[si] || maxValue)" :fill="s.color"></path>' +
          '<path class="series-line" :d="linePath(s.data, maxima[si] || maxValue)" :stroke="s.color" pathLength="1"></path>' +
        '</g>' +
        '<g>' +
          '<text v-for="(l, i) in xLabels" :key="\'x\' + i" v-show="l.show" :x="l.x" y="212" :text-anchor="l.anchor">{{ l.label }}</text>' +
        '</g>' +
      '</svg>'
  };

  UI.Donut = {
    props: {
      segments: { type: Array, required: true },
      size: { type: Number, default: 132 },
      thickness: { type: Number, default: 12 }
    },
    computed: {
      circles: function () {
        var radius = 48 - this.thickness / 2;
        var circ = 2 * Math.PI * radius;
        var offset = 0;
        var total = this.segments.reduce(function (sum, s) { return sum + s.value; }, 0) || 1;
        return this.segments.map(function (s) {
          var length = (s.value / total) * circ;
          var item = {
            color: s.color,
            dasharray: length + ' ' + (circ - length),
            dashoffset: -offset,
            radius: radius,
            circumference: circ
          };
          offset += length;
          return item;
        });
      }
    },
    template:
      '<svg class="donut" :width="size" :height="size" viewBox="0 0 120 120" aria-hidden="true">' +
        '<circle class="track" cx="60" cy="60" r="42" :stroke-width="thickness"></circle>' +
        '<circle v-for="(c, i) in circles" :key="i" cx="60" cy="60" :r="c.radius" :stroke="c.color" :stroke-width="thickness" :stroke-dasharray="c.dasharray" :stroke-dashoffset="c.dashoffset" stroke-linecap="butt"></circle>' +
      '</svg>'
  };

  UI.Bars = {
    props: {
      items: { type: Array, required: true },
      max: { type: Number, default: 0 }
    },
    computed: {
      maxValue: function () {
        if (this.max) return this.max;
        return Math.max.apply(null, this.items.map(function (i) { return i.value; })) || 1;
      }
    },
    template:
      '<div class="bars">' +
        '<div class="bar-row" v-for="(item, i) in items" :key="i">' +
          '<span class="muted">{{ item.name }}</span>' +
          '<div class="bar-track"><div class="bar-fill" :class="\'bar-fill--\' + (item.tone || \'mint\')" :style="{width: Math.max(4, item.value / maxValue * 100) + \'%\'}"></div></div>' +
          '<span class="mono muted" style="text-align:right">{{ item.value }}</span>' +
        '</div>' +
      '</div>'
  };

  UI.Modal = {
    props: {
      open: { type: Boolean, default: false },
      title: { type: String, default: '' },
      sub: { type: String, default: '' },
      wide: { type: Boolean, default: false }
    },
    emits: ['close'],
    template:
      '<Teleport to="body">' +
        '<Transition name="modal">' +
          '<div v-if="open" class="modal-backdrop" @click.self="$emit(\'close\')">' +
            '<div class="modal" :class="{\'modal--wide\': wide}" role="dialog" aria-modal="true">' +
              '<div class="modal-head">' +
                '<div><div class="modal-title">{{ title }}</div><div class="modal-sub" v-if="sub">{{ sub }}</div></div>' +
                '<button class="modal-close" type="button" aria-label="关闭" @click="$emit(\'close\')"><Icon name="close" :size="16"></Icon></button>' +
              '</div>' +
              '<slot></slot>' +
              '<div class="modal-foot" v-if="$slots.footer"><slot name="footer"></slot></div>' +
            '</div>' +
          '</div>' +
        '</Transition>' +
      '</Teleport>'
  };

  UI.ToastHost = {
    setup: function () { return { store: window.store }; },
    template:
      '<Teleport to="body">' +
        '<div class="toast-host">' +
          '<TransitionGroup name="toast-list">' +
            '<div v-for="t in store.toasts" :key="t.id" class="toast" :class="\'toast--\' + t.tone">' +
              '<Icon :name="t.tone === \'coral\' ? \'alert\' : \'check\'"></Icon>' +
              '<span>{{ t.message }}</span>' +
            '</div>' +
          '</TransitionGroup>' +
        '</div>' +
      '</Teleport>'
  };

  UI.Empty = {
    props: {
      text: { type: String, default: '这里还没有内容' },
      icon: { type: String, default: 'archive' }
    },
    template: '<div class="empty"><Icon :name="icon" :size="26"></Icon><span>{{ text }}</span></div>'
  };

  UI.Switch = {
    props: {
      modelValue: { type: Boolean, default: false },
      label: { type: String, default: '' }
    },
    emits: ['update:modelValue'],
    template:
      '<label class="switch">' +
        '<input type="checkbox" :checked="modelValue" @change="$emit(\'update:modelValue\', $event.target.checked)">' +
        '<span class="track"></span>' +
        '<span v-if="label">{{ label }}</span>' +
      '</label>'
  };

  UI.ScoreStars = {
    props: { score: { type: Number, default: 0 } },
    computed: {
      filled: function () { return Math.round(this.score); }
    },
    template:
      '<span class="score-stars" :aria-label="\'评分 \' + score">' +
        '<Icon v-for="i in 5" :key="i" name="star" :size="13" :class="{\'star-on\': i <= filled}"></Icon>' +
        '<span class="mono">{{ score.toFixed(1) }}</span>' +
      '</span>'
  };

  UI.SpineNav = {
    props: {
      role: { type: String, required: true },
      route: { type: String, required: true }
    },
    data: function () {
      return {
        nav: {
          patient: [
            { path: '/patient/home', label: '首页', icon: 'home' },
            { path: '/patient/consult', label: '智能问诊', icon: 'pulse', match: '/patient/consult' },
            { path: '/patient/health', label: '健康咨询', icon: 'chat' },
            { path: '/patient/archive', label: '健康档案', icon: 'archive' },
            { path: '/patient/profile', label: '个人中心', icon: 'user' }
          ],
          doctor: [
            { path: '/doctor/workbench', label: '工作台', icon: 'grid' },
            { path: '/doctor/case', label: '辅助诊断', icon: 'activity' },
            { path: '/doctor/record', label: '病历管理', icon: 'book' },
            { path: '/doctor/settings', label: '个人设置', icon: 'sliders' }
          ],
          admin: [
            { path: '/admin/dashboard', label: '数据看板', icon: 'grid' },
            { path: '/admin/users', label: '用户管理', icon: 'users' },
            { path: '/admin/knowledge', label: '知识库', icon: 'book' },
            { path: '/admin/monitor', label: '模型监控', icon: 'activity' },
            { path: '/admin/settings', label: '系统设置', icon: 'sliders' }
          ]
        }
      };
    },
    computed: {
      items: function () { return this.nav[this.role] || []; }
    },
    methods: {
      isActive: function (item) {
        return this.route === item.path || (item.match && this.route.indexOf(item.match) === 0);
      }
    },
    template:
      '<aside class="spine">' +
        '<a class="spine-brand" href="#/" title="返回演示入口">澄</a>' +
        '<nav class="spine-nav">' +
          '<a v-for="item in items" :key="item.path" :href="\'#\' + item.path" class="nav-item" :class="{active: isActive(item)}" :title="item.label">' +
            '<Icon :name="item.icon"></Icon><span class="nav-label">{{ item.label }}</span>' +
          '</a>' +
        '</nav>' +
        '<div class="spine-foot"><span class="spine-status" title="系统在线"></span></div>' +
      '</aside>'
  };

  UI.TopBar = {
    props: {
      role: { type: String, required: true },
      route: { type: String, required: true }
    },
    data: function () {
      return {
        clock: '',
        roles: [
          { id: 'patient', label: '患者' },
          { id: 'doctor', label: '医生' },
          { id: 'admin', label: '管理' }
        ],
        titles: {
          '/patient/home': '患者首页',
          '/patient/consult': '智能问诊',
          '/patient/result': '问诊建议',
          '/patient/history': '问诊记录',
          '/patient/health': '健康咨询',
          '/patient/archive': '健康档案',
          '/patient/profile': '个人中心',
          '/doctor/workbench': '医生工作台',
          '/doctor/case': '辅助诊断',
          '/doctor/record': '病历编辑',
          '/doctor/settings': '个人设置',
          '/admin/dashboard': '数据看板',
          '/admin/users': '用户管理',
          '/admin/knowledge': '知识库管理',
          '/admin/monitor': '模型监控',
          '/admin/settings': '系统设置'
        }
      };
    },
    computed: {
      pageTitle: function () { return this.titles[this.route] || '澄明医疗'; },
      roleLabel: function () {
        if (this.role === 'patient') return '患者端';
        if (this.role === 'doctor') return '医生端';
        return '管理端';
      },
      avatar: function () {
        if (this.role === 'patient') return window.MOCK.patient.avatar;
        if (this.role === 'doctor') return window.MOCK.doctor.avatar;
        return window.MOCK.admin.avatar;
      }
    },
    mounted: function () {
      var self = this;
      this.tick();
      this.timer = window.setInterval(function () { self.tick(); }, 1000);
    },
    beforeUnmount: function () {
      if (this.timer) window.clearInterval(this.timer);
    },
    methods: {
      tick: function () {
        var d = new Date();
        var p = function (n) { return String(n).padStart(2, '0'); };
        this.clock = p(d.getMonth() + 1) + '-' + p(d.getDate()) + ' ' + p(d.getHours()) + ':' + p(d.getMinutes()) + ':' + p(d.getSeconds());
      },
      switchRole: function (role) {
        if (role === this.role) return;
        window.go('/' + role + (role === 'doctor' ? '/workbench' : role === 'admin' ? '/dashboard' : '/home'));
      }
    },
    template:
      '<header class="topbar">' +
        '<div class="topbar-title"><h1>{{ pageTitle }}</h1><span class="topbar-sub">{{ roleLabel }} · 澄明医疗</span></div>' +
        '<div class="topbar-right">' +
          '<span class="clock mono">{{ clock }}</span>' +
          '<span class="demo-pill"><i class="dot"></i>{{ store.demoMode ? \'演示模式\' : \'真实调用\' }}</span>' +
          '<div class="role-switch">' +
            '<button v-for="r in roles" :key="r.id" :class="{active: role === r.id}" @click="switchRole(r.id)">{{ r.label }}</button>' +
          '</div>' +
          '<Avatar :text="avatar" :size="32" :tone="role === \'doctor\' ? \'mint\' : \'\'"></Avatar>' +
        '</div>' +
      '</header>'
  };

  UI.TopBar.setup = function () {
    return { store: window.store };
  };

  window.UI = UI;
})();
