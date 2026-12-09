<template>
  <div class="empty">
    <div class="empty-icon">
      <Icon :name="icon" style="width: 20px; height: 20px" />
    </div>
    <div class="empty-title">{{ title }}</div>
    <div v-if="sub" class="empty-sub">{{ sub }}</div>
    <div v-if="$slots.default" style="margin-top: 14px">
      <slot />
    </div>
  </div>
</template>

<script setup>
import Icon from './Icon.vue'

defineProps({
  icon: { type: String, default: 'archive' },
  title: { type: String, default: '暂无数据' },
  sub: { type: String, default: '' },
})
</script>
