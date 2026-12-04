/* 澄明医疗 · 应用入口与 hash 路由 */
(function () {
  var ref = Vue.ref;
  var computed = Vue.computed;

  var ROUTES = {
    '/': 'EntryPage',
    '/patient/home': 'PatientHome',
    '/patient/consult': 'PatientConsult',
    '/patient/result': 'PatientResult',
    '/patient/history': 'PatientHistory',
    '/patient/health': 'PatientHealth',
    '/patient/archive': 'PatientArchive',
    '/patient/profile': 'PatientProfile',
    '/doctor/workbench': 'DoctorWorkbench',
    '/doctor/case': 'DoctorCase',
    '/doctor/record': 'DoctorRecord',
    '/doctor/settings': 'DoctorSettings',
    '/admin/dashboard': 'AdminDashboard',
    '/admin/users': 'AdminUsers',
    '/admin/knowledge': 'AdminKnowledge',
    '/admin/monitor': 'AdminMonitor',
    '/admin/settings': 'AdminSettings'
  };

  var app = Vue.createApp({
    setup: function () {
      var route = ref(window.location.hash.replace(/^#/, '') || '/');
      function sync() {
        route.value = window.location.hash.replace(/^#/, '') || '/';
        window.scrollTo({ top: 0, behavior: 'auto' });
      }
      window.addEventListener('hashchange', sync);
      var pageName = computed(function () { return ROUTES[route.value] || 'NotFound'; });
      var role = computed(function () {
        if (route.value.indexOf('/doctor') === 0) return 'doctor';
        if (route.value.indexOf('/admin') === 0) return 'admin';
        if (route.value.indexOf('/patient') === 0) return 'patient';
        return 'entry';
      });
      return { route: route, pageName: pageName, role: role };
    },
    template:
      '<div v-if="route === \'/\'">' +
        '<component :is="pageName"></component>' +
      '</div>' +
      '<div v-else class="shell">' +
        '<SpineNav :role="role" :route="route"></SpineNav>' +
        '<div class="main">' +
          '<TopBar :role="role" :route="route"></TopBar>' +
          '<main class="content">' +
            '<Transition name="page" mode="out-in">' +
              '<component :is="pageName" :key="route"></component>' +
            '</Transition>' +
          '</main>' +
        '</div>' +
      '</div>' +
      '<ToastHost></ToastHost>'
  });

  Object.keys(window.UI || {}).forEach(function (name) {
    app.component(name, window.UI[name]);
  });
  Object.keys(window.PAGES || {}).forEach(function (name) {
    app.component(name, window.PAGES[name]);
  });

  app.config.errorHandler = function (err, instance, info) {
    console.error('[澄明原型渲染错误]', err, info);
    if (window.store && window.toast) {
      window.toast('页面渲染出错：' + (err && err.message ? err.message : '未知错误'), 'coral');
    }
  };

  app.mount('#app');
})();
