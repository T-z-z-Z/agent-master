<template>
  <div>
    <svg class="chart" :viewBox="`0 0 ${W} ${H}`" role="img" :aria-label="ariaLabel">
      <g v-for="line in gridLines" :key="line.y">
        <line :x1="PAD.left" :x2="W - PAD.right" :y1="line.y" :y2="line.y" stroke="rgba(255,255,255,0.06)" stroke-width="1" />
        <text :x="PAD.left - 8" :y="line.y + 3.5" text-anchor="end" fill="#7e9a97" font-size="9.5" font-family="Cascadia Mono, monospace">
          {{ line.label }}
        </text>
      </g>
      <g v-for="series in resolvedSeries" :key="series.key">
        <polyline :points="series.points" fill="none" :stroke="series.color" stroke-width="2" stroke-linejoin="round" stroke-linecap="round" vector-effect="non-scaling-stroke" />
        <circle v-for="(point, index) in series.pointsArray" :key="index" :cx="point.x" :cy="point.y" r="2.4" :fill="series.color" opacity="0.9" />
      </g>
      <g v-if="data.length">
        <text v-for="label in xLabels" :key="label.x" :x="label.x" :y="H - 6" text-anchor="middle" fill="#7e9a97" font-size="9.5" font-family="Cascadia Mono, monospace">
          {{ label.text }}
        </text>
      </g>
    </svg>
    <div class="chart-legend" style="margin-top: 8px; padding-left: 38px">
      <span v-for="series in resolvedSeries" :key="series.key">
        <i class="legend-swatch" :style="{ background: series.color }"></i>{{ series.label }}
      </span>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  data: { type: Array, default: () => [] },
  series: {
    type: Array,
    default: () => [
      { key: 'consultations', label: '问诊量', color: '#6fe3c4' },
      { key: 'aiCalls', label: 'AI 调用', color: '#78a9ff' },
      { key: 'completed', label: '完成数', color: '#f0b36a' },
    ],
  },
  ariaLabel: { type: String, default: '趋势图' },
})

const W = 720
const H = 210
const PAD = { left: 38, right: 12, top: 14, bottom: 26 }

const maxValue = computed(() => {
  let max = 1
  props.data.forEach((row) => {
    props.series.forEach((series) => {
      const value = Number(row[series.key]) || 0
      if (value > max) max = value
    })
  })
  const step = Math.pow(10, Math.floor(Math.log10(max)))
  return Math.ceil(max / step) * step
})

const innerWidth = W - PAD.left - PAD.right
const innerHeight = H - PAD.top - PAD.bottom

function xAt(index) {
  if (props.data.length <= 1) return PAD.left + innerWidth / 2
  return PAD.left + (index * innerWidth) / (props.data.length - 1)
}

function yAt(value) {
  return PAD.top + innerHeight * (1 - (Number(value) || 0) / maxValue.value)
}

const resolvedSeries = computed(() =>
  props.series.map((series) => {
    const pointsArray = props.data.map((row, index) => ({ x: xAt(index), y: yAt(row[series.key]) }))
    return {
      ...series,
      pointsArray,
      points: pointsArray.map((point) => `${point.x.toFixed(1)},${point.y.toFixed(1)}`).join(' '),
    }
  }),
)

const gridLines = computed(() => {
  const lines = []
  for (let i = 0; i <= 4; i += 1) {
    const value = (maxValue.value / 4) * i
    lines.push({ y: yAt(value), label: Math.round(value) })
  }
  return lines
})

const xLabels = computed(() => {
  if (!props.data.length) return []
  const indexes = new Set([0, Math.floor((props.data.length - 1) / 2), props.data.length - 1])
  return [...indexes].map((index) => ({
    x: xAt(index),
    text: String(props.data[index].date || '').slice(5),
  }))
})
</script>
