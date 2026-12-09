<template>
  <div class="stat" :class="tone ? `tone-${tone}` : ''">
    <div class="stat-label">
      <span>{{ label }}</span>
      <Icon v-if="icon" :name="icon" style="width: 15px; height: 15px; opacity: 0.55" />
    </div>
    <div class="stat-value">
      {{ displayValue }}<small v-if="unit">{{ unit }}</small>
    </div>
    <div v-if="foot || $slots.foot" class="stat-foot">
      <slot name="foot">{{ foot }}</slot>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import Icon from './Icon.vue'
import { formatNumber } from '@/utils/format'

const props = defineProps({
  label: { type: String, required: true },
  value: { type: [Number, String], default: 0 },
  unit: { type: String, default: '' },
  foot: { type: String, default: '' },
  tone: { type: String, default: '' },
  icon: { type: String, default: '' },
  raw: { type: Boolean, default: false },
})

const displayValue = computed(() => (props.raw ? props.value : formatNumber(props.value)))
</script>
