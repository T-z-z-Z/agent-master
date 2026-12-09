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
        <h1>建立你的<br><span class="accent">健康档案</span></h1>
        <p>注册后即可使用智能问诊、健康咨询、指标记录与知识检索。所有演示数据均为虚构内容，不会收集真实患者信息。</p>
      </div>

      <div class="auth-stats">
        <div class="auth-stat">
          <div class="value">10 轮</div>
          <div class="label">Max Rounds</div>
        </div>
        <div class="auth-stat">
          <div class="value">72h</div>
          <div class="label">SLA Window</div>
        </div>
        <div class="auth-stat">
          <div class="value">AI + 医生</div>
          <div class="label">Review Model</div>
        </div>
      </div>
    </section>

    <section class="auth-panel">
      <div class="auth-card">
        <h2>注册患者账号</h2>
        <p class="auth-sub">账号需 3-64 位，密码需 8-64 位且同时包含字母与数字。</p>

        <form @submit.prevent="handleRegister">
          <div class="field">
            <label for="username">账号 <span class="req">*</span></label>
            <input id="username" v-model.trim="form.username" class="input" autocomplete="username"
              placeholder="字母、数字或 _ . @ -" required />
          </div>
          <div class="form-grid">
            <div class="field">
              <label for="password">密码 <span class="req">*</span></label>
              <input id="password" v-model="form.password" class="input" type="password"
                autocomplete="new-password" placeholder="至少 8 位，含字母和数字" required />
            </div>
            <div class="field">
              <label for="displayName">显示名 <span class="req">*</span></label>
              <input id="displayName" v-model.trim="form.displayName" class="input" placeholder="2-64 个字符" required />
            </div>
          </div>
          <div class="form-grid">
            <div class="field">
              <label for="phone">手机号</label>
              <input id="phone" v-model.trim="form.phone" class="input" placeholder="选填" />
            </div>
            <div class="field">
              <label for="email">邮箱</label>
              <input id="email" v-model.trim="form.email" class="input" type="email" placeholder="选填" />
            </div>
          </div>
          <p v-if="error" class="error-text" style="margin: 12px 0">{{ error }}</p>
          <button class="btn btn-primary btn-lg btn-block" type="submit" :disabled="loading">
            {{ loading ? '正在注册…' : '注册并登录' }}
          </button>
        </form>

        <div class="auth-switch">
          已有账号？<RouterLink class="link" to="/login">返回登录</RouterLink>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import Icon from '@/components/Icon.vue'
import { authApi } from '@/api'
import { login } from '@/stores/auth'
import { toast } from '@/stores/toast'

const router = useRouter()
const loading = ref(false)
const error = ref('')
const form = reactive({ username: '', password: '', displayName: '', phone: '', email: '' })

async function handleRegister() {
  loading.value = true
  error.value = ''
  try {
    const payload = {
      username: form.username,
      password: form.password,
      displayName: form.displayName,
    }
    if (form.phone) payload.phone = form.phone
    if (form.email) payload.email = form.email
    await authApi.register(payload)
    await login(form.username, form.password)
    toast.success('注册成功，已为你登录')
    router.replace('/patient')
  } catch (err) {
    error.value = err.message || '注册失败'
  } finally {
    loading.value = false
  }
}
</script>
