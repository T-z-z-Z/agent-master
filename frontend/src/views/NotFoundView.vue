<template>
  <div style="min-height: 100vh; display: grid; place-items: center; padding: 24px">
    <div class="panel" style="width: min(460px, 100%); text-align: center">
      <div class="panel-body" style="padding: 48px 32px">
        <div class="mono" style="font-size: 54px; color: var(--mint); opacity: 0.7">404</div>
        <h1 style="font-size: 20px; margin: 10px 0 6px">页面不存在</h1>
        <p class="muted small">你访问的地址没有对应的页面，可能已被移动或删除。</p>
        <RouterLink class="btn btn-primary" style="margin-top: 22px" :to="home">返回工作区</RouterLink>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { auth, homeForRole } from '@/stores/auth'

const home = computed(() => (auth.user ? homeForRole(auth.user.roleType) : '/login'))
</script>
