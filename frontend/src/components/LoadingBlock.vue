<template>
  <div :style="{ padding: padded ? '18px' : '0' }">
    <div v-for="index in rows" :key="index" class="skeleton skeleton-row" />
  </div>
</template>

<script setup>
defineProps({
  rows: { type: Number, default: 4 },
  padded: { type: Boolean, default: true },
})
</script>
