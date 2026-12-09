<template>
  <div class="pager">
    <span class="pager-info mono">{{ total }} 条 · 第 {{ page }} / {{ pages }} 页</span>
    <div class="row" style="gap: 6px">
      <button class="btn btn-sm" :disabled="page <= 1" @click="go(page - 1)">上一页</button>
      <button class="btn btn-sm" :disabled="page >= pages" @click="go(page + 1)">下一页</button>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  page: { type: Number, default: 1 },
  pageSize: { type: Number, default: 20 },
  total: { type: Number, default: 0 },
})
const emit = defineEmits(['update:page'])

const pages = computed(() => Math.max(1, Math.ceil(props.total / (props.pageSize || 1))))

function go(next) {
  if (next < 1 || next > pages.value) return
  emit('update:page', next)
}
</script>

<style scoped>
.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 18px;
  border-top: 1px solid var(--line-soft);
  flex-wrap: wrap;
}
.pager-info {
  font-size: 11px;
  color: var(--muted);
}
</style>
