<template>
  <div class="shell" :class="{ 'nav-open': navOpen }">
    <aside class="spine" aria-label="主导航">
      <div class="brand">
        <div class="brand-mark">
          <Icon name="pulse" />
        </div>
        <div>
          <div class="brand-name">澄明医疗</div>
          <div class="brand-sub">Clinical Console</div>
        </div>
      </div>

      <div class="spine-role">
        <span>当前工作区</span>
        <strong>{{ roleLabel }}</strong>
      </div>

      <nav class="spine-nav">
        <template v-for="group in navGroups" :key="group.label">
          <div class="nav-group-label">{{ group.label }}</div>
          <RouterLink v-for="item in group.items" :key="item.to" :to="item.to" class="nav-item"
            :class="{ active: isActive(item) }" @click="navOpen = false">
            <Icon :name="item.icon" />
            <span>{{ item.label }}</span>
            <span v-if="item.badge" class="nav-count">{{ item.badge }}</span>
          </RouterLink>
        </template>
      </nav>

      <div class="spine-foot">
        <div class="avatar">{{ initials(auth.user?.displayName) }}</div>
        <div class="spine-user">
          <div class="spine-user-name">{{ auth.user?.displayName || '未登录' }}</div>
          <div class="spine-user-role">{{ auth.user?.username || '—' }}</div>
        </div>
        <button class="btn btn-icon btn-sm" type="button" title="退出登录" aria-label="退出登录" @click="handleLogout">
          <Icon name="logout" style="width: 15px; height: 15px" />
        </button>
      </div>
    </aside>

    <div v-if="navOpen" class="nav-overlay" @click="navOpen = false"></div>

    <div class="main">
      <header class="topbar">
        <button class="btn btn-icon nav-toggle" type="button" aria-label="打开导航" @click="navOpen = true">
          <Icon name="menu" style="width: 18px; height: 18px" />
        </button>
        <div class="topbar-title">
          <span class="eyebrow">{{ route.meta.eyebrow || 'CONSOLE' }}</span>
          <h2>{{ route.meta.title || '澄明医疗' }}</h2>
        </div>
        <div class="topbar-spacer"></div>
        <div class="topbar-meta">
          <Badge :tone="roleTone" no-dot>{{ roleLabel }}</Badge>
          <span class="topbar-date">{{ today }}</span>
        </div>
      </header>

      <main class="content">
        <RouterView />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Icon from './Icon.vue'
import Badge from './Badge.vue'
import { auth, logout, can } from '@/stores/auth'
import { toast } from '@/stores/toast'
import { initials } from '@/utils/format'
import { labelOf, toneOf } from '@/utils/labels'

const route = useRoute()
const router = useRouter()
const navOpen = ref(false)

watch(() => route.fullPath, () => { navOpen.value = false })

const role = computed(() => auth.user?.roleType || 'patient')
const roleLabel = computed(() => labelOf('role', role.value))
const roleTone = computed(() => toneOf('role', role.value))

const today = computed(() => {
  const now = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][now.getDay()]
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')} 周${week}`
})

const NAVS = {
  patient: [
    {
      label: '我的健康',
      items: [
        { to: '/patient', label: '概览', icon: 'home', exact: true },
        { to: '/patient/consultations', label: '智能问诊', icon: 'chat' },
        { to: '/patient/health-consult', label: '健康咨询', icon: 'spark' },
        { to: '/patient/archive', label: '健康档案', icon: 'archive' },
      ],
    },
    {
      label: '资源与设置',
      items: [
        { to: '/patient/knowledge', label: '知识库', icon: 'book' },
        { to: '/patient/center', label: '个人中心', icon: 'user' },
      ],
    },
  ],
  doctor: [
    {
      label: '诊疗工作',
      items: [
        { to: '/doctor', label: '工作台', icon: 'grid', exact: true },
        { to: '/doctor/knowledge', label: '知识检索', icon: 'book' },
      ],
    },
    {
      label: '账号',
      items: [{ to: '/doctor/settings', label: '个人设置', icon: 'sliders' }],
    },
  ],
  admin: [
    {
      label: '运营中心',
      items: [
        { to: '/admin', label: '数据看板', icon: 'activity', exact: true, permission: 'admin.dashboard.view' },
        { to: '/admin/users', label: '用户管理', icon: 'users', permission: 'admin.user.manage' },
        { to: '/admin/knowledge', label: '知识库管理', icon: 'book', permission: 'admin.knowledge.manage' },
      ],
    },
    {
      label: '平台治理',
      items: [
        { to: '/admin/monitor', label: '模型监控', icon: 'pulse', permission: 'admin.monitor.view' },
        { to: '/admin/settings', label: '系统设置', icon: 'sliders', permission: 'admin.settings.manage' },
        { to: '/admin/audit', label: '审计日志', icon: 'shield', permission: 'admin.audit.view' },
      ],
    },
  ],
}

const navGroups = computed(() => {
  const groups = NAVS[role.value] || NAVS.patient
  return groups
    .map((group) => ({
      ...group,
      items: group.items.filter((item) => !item.permission || can(item.permission)),
    }))
    .filter((group) => group.items.length)
})

function isActive(item) {
  if (item.exact) return route.path === item.to
  return route.path === item.to || route.path.startsWith(`${item.to}/`)
}

async function handleLogout() {
  await logout()
  toast.success('已退出登录')
  router.push('/login')
}
</script>
