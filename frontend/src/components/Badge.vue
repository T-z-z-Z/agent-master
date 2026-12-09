<template>
  <span class="badge" :class="[`tone-${tone}`, { 'no-dot': noDot }]">
    <slot>{{ label }}</slot>
  </span>
</template>

<script setup>
defineProps({
  tone: { type: String, default: 'muted' },
  label: { type: String, default: '' },
  noDot: { type: Boolean, default: false },
})
</script>
