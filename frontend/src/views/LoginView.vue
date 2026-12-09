<template>
  <div class="auth-screen">
    <section class="auth-visual">
      <div class="auth-brand">
        <div class="brand-mark"><Icon name="pulse" /></div>
        <div>
          <div class="brand-name">澄明医疗</div>
          <div class="brand-sub">Chengming Medical · AI Platform</div>
        </div>
      </div>

      <div class="auth-hero">
        <h1>让每一次问诊<br><span class="accent">都有据可循</span></h1>
        <p>患者描述症状，AI 完成结构化追问与风险提示；医生在同一工作台复核、生成病历；管理员持续观察模型质量。三端闭环，数据真实来源于平台业务库。</p>
        <svg class="pulse-line" viewBox="0 0 460 54" fill="none" aria-hidden="true">
          <path d="M0 30h64l12-20 18 40 16-30 14 10h52l10-14 12 28 14-22 10 8h64l12-18 16 34 14-24 12 8h68" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </div>

      <div class="auth-stats">
        <div class="auth-stat">
          <div class="value">87</div>
          <div class="label">API Endpoints</div>
        </div>
        <div class="auth-stat">
          <div class="value">3</div>
          <div class="label">Portals</div>
        </div>
        <div class="auth-stat">
          <div class="value" :class="healthTone">{{ healthLabel }}</div>
          <div class="label">Backend</div>
        </div>
      </div>
    </section>

    <section class="auth-panel">
      <div class="auth-card">
        <h2>登录澄明医疗</h2>
        <p class="auth-sub">使用演示账号进入对应工作区，或注册新的患者账号。</p>

        <form @submit.prevent="handleLogin">
          <div class="field">
            <label for="username">账号</label>
            <input id="username" v-model.trim="form.username" class="input" autocomplete="username"
              placeholder="例如 patient@demo" required />
          </div>
          <div class="field">
            <label for="password">密码</label>
            <input id="password" v-model="form.password" class="input" type="password"
              autocomplete="current-password" placeholder="请输入密码" required />
          </div>
          <p v-if="error" class="error-text" style="margin-bottom: 12px">{{ error }}</p>
          <button class="btn btn-primary btn-lg btn-block" type="submit" :disabled="loading">
            <span v-if="loading" class="spinner" style="border-top-color: #06201a; border-color: rgba(6,32,26,.25); border-top-color: #06201a"></span>
            {{ loading ? '正在登录…' : '进入平台' }}
          </button>
        </form>

        <div class="auth-switch">
          还没有账号？<RouterLink class="link" to="/register">注册患者账号</RouterLink>
        </div>

        <div class="demo-accounts">
          <div class="demo-label">Demo Accounts · 密码统一 demo1234</div>
          <div class="demo-grid">
            <button v-for="account in accounts" :key="account.username" class="demo-account" type="button" @click="fill(account)">
              <span class="name">{{ account.label }}</span>
              <span class="role">{{ account.username }}</span>
            </button>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Icon from '@/components/Icon.vue'
import { login, homeForRole } from '@/stores/auth'
import { systemApi } from '@/api'
import { toast } from '@/stores/toast'

const route = useRoute()
const router = useRouter()
const form = reactive({ username: '', password: '' })
const loading = ref(false)
const error = ref('')
const health = ref(null)

const accounts = [
  { label: '患者 · 林知夏', username: 'patient@demo' },
  { label: '医生 · 周砚', username: 'doctor@demo' },
  { label: '医生 · 陆清和', username: 'luqh@demo' },
  { label: '超级管理员 · 陈默', username: 'admin@demo' },
  { label: '内容管理员 · 苏蔓', username: 'content@demo' },
]

const healthLabel = computed(() => {
  if (!health.value) return '检测中'
  return health.value.database === 'up' ? '在线' : '异常'
})
const healthTone = computed(() => (health.value?.database === 'up' ? 'up' : 'down'))

onMounted(async () => {
  try {
    health.value = await systemApi.health()
  } catch {
    health.value = null
  }
})

function fill(account) {
  form.username = account.username
  form.password = 'demo1234'
  error.value = ''
}

async function handleLogin() {
  if (!form.username || !form.password) {
    error.value = '请输入账号和密码'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const user = await login(form.username, form.password)
    toast.success(`欢迎回来，${user.displayName}`)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    router.replace(redirect && redirect.startsWith('/') ? redirect : homeForRole(user.roleType))
  } catch (err) {
    error.value = err.message || '登录失败'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-stat .value.up { color: var(--mint); }
.auth-stat .value.down { color: var(--coral); }
</style>
