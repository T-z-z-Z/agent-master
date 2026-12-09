<template>
  <div class="toast-host" aria-live="polite">
    <TransitionGroup name="toast">
      <div v-for="item in toasts" :key="item.id" class="toast" :class="item.tone">
        <Icon :name="iconOf(item.tone)" />
        <span style="flex: 1">{{ item.message }}</span>
        <button class="toast-close" type="button" aria-label="关闭提示" @click="dismissToast(item.id)">
          <Icon name="close" style="width: 13px; height: 13px" />
        </button>
      </div>
    </TransitionGroup>
  </div>
</template>

<script setup>
import Icon from './Icon.vue'
import { toasts, dismissToast } from '@/stores/toast'

function iconOf(tone) {
  return { success: 'check', error: 'alert', warn: 'alert', info: 'info' }[tone] || 'info'
}
</script>

<style scoped>
.toast-enter-active,
.toast-leave-active {
  transition: all 0.22s ease;
}
.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateX(16px);
}
</style>
