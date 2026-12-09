<template>
  <div>
    <div class="page-head">
      <div>
        <h1>审计日志</h1>
        <p class="sub">记录管理员的关键操作，包括知识审核、用户状态变更、权限调整与系统配置修改。日志不含密码、Token 与完整对话。</p>
      </div>
      <div class="page-head-actions">
        <button class="btn" type="button" :disabled="loading" @click="load">
          <Icon name="refresh" />刷新
        </button>
      </div>
    </div>

    <div class="panel" style="margin-bottom: 16px">
      <div class="panel-body tight row wrap">
        <input v-model.trim="filters.actorId" class="input input-sm" style="width: 130px" placeholder="操作人 ID" />
        <input v-model.trim="filters.action" class="input input-sm" style="width: 200px" placeholder="动作，如 knowledge.approve" />
        <input v-model="filters.from" class="input input-sm" type="datetime-local" style="width: 190px" title="开始时间" />
        <span class="muted small">至</span>
        <input v-model="filters.to" class="input input-sm" type="datetime-local" style="width: 190px" title="结束时间" />
        <button class="btn btn-sm" type="button" @click="resetAndLoad"><Icon name="search" />查询</button>
        <button class="btn btn-sm btn-ghost" type="button" @click="clearFilters">清空</button>
        <div class="spacer"></div>
        <span class="tiny muted mono">共 {{ total }} 条</span>
      </div>
    </div>

    <div class="panel">
      <div v-if="loading"><LoadingBlock :rows="8" /></div>
      <div v-else-if="!items.length">
        <EmptyState icon="shield" title="暂无审计日志" sub="管理员执行关键操作后会自动写入日志。" />
      </div>
      <template v-else>
        <div class="table-wrap">
          <table class="table">
            <thead>
              <tr>
                <th>#</th><th>操作人</th><th>动作</th><th>对象</th><th>结果</th><th>IP</th><th>时间</th>
                <th style="text-align: right">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in items" :key="item.id">
                <td class="num">{{ item.id }}</td>
                <td class="small">
                  {{ item.actorName || '—' }}
                  <span class="tiny muted mono">#{{ item.actorId }}</span>
                </td>
                <td class="mono small" style="color: var(--mint)">{{ item.action }}</td>
                <td class="small text-2">{{ item.targetType }}<span v-if="item.targetId" class="mono"> #{{ item.targetId }}</span></td>
                <td><Badge :tone="toneOf('auditResult', item.resultStatus)">{{ labelOf('auditResult', item.resultStatus) }}</Badge></td>
                <td class="num small">{{ item.ip || '—' }}</td>
                <td class="num small">{{ formatDateTime(item.createdAt) }}</td>
                <td>
                  <div class="actions">
                    <button class="btn btn-sm" type="button" @click="openDetail(item)">详情</button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <Pager :page="page" :page-size="pageSize" :total="total" @update:page="goPage" />
      </template>
    </div>

    <ModalDialog v-model="detailOpen" :title="`审计日志 #${detail?.id || ''}`" :sub="detail?.action" size="wide">
      <div v-if="detail" class="stack" style="gap: 14px">
        <dl class="kv wide">
          <dt>操作人</dt><dd>{{ detail.actorName }}（#{{ detail.actorId }}）</dd>
          <dt>动作</dt><dd class="mono" style="color: var(--mint)">{{ detail.action }}</dd>
          <dt>对象</dt><dd>{{ detail.targetType }} #{{ detail.targetId }}</dd>
          <dt>结果</dt><dd><Badge :tone="toneOf('auditResult', detail.resultStatus)">{{ labelOf('auditResult', detail.resultStatus) }}</Badge></dd>
          <dt>IP</dt><dd class="mono">{{ detail.ip || '—' }}</dd>
          <dt>时间</dt><dd>{{ formatDateTime(detail.createdAt) }}</dd>
        </dl>
        <div>
          <div class="section-title">变更前</div>
          <pre class="json">{{ pretty(detail.beforeSummary) }}</pre>
        </div>
        <div>
          <div class="section-title">变更后</div>
          <pre class="json">{{ pretty(detail.afterSummary) }}</pre>
        </div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import Pager from '@/components/Pager.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import { adminApi } from '@/api'
import { toast } from '@/stores/toast'
import { labelOf, toneOf } from '@/utils/labels'
import { formatDateTime } from '@/utils/format'

const filters = reactive({ actorId: '', action: '', from: '', to: '' })
const items = ref([])
const page = ref(1)
const pageSize = 20
const total = ref(0)
const loading = ref(true)

const detailOpen = ref(false)
const detail = ref(null)

async function load() {
  loading.value = true
  try {
    const data = await adminApi.auditLogs({
      actorId: filters.actorId ? Number(filters.actorId) : undefined,
      action: filters.action || undefined,
      from: filters.from || undefined,
      to: filters.to || undefined,
      page: page.value,
      pageSize,
    })
    items.value = data?.items || []
    total.value = data?.total || 0
  } catch (error) {
    toast.error(error.message)
  } finally {
    loading.value = false
  }
}

function resetAndLoad() {
  page.value = 1
  load()
}

function clearFilters() {
  Object.assign(filters, { actorId: '', action: '', from: '', to: '' })
  resetAndLoad()
}

function goPage(next) {
  page.value = next
  load()
}

function openDetail(item) {
  detail.value = item
  detailOpen.value = true
}

function pretty(text) {
  if (!text) return '—'
  try {
    return JSON.stringify(JSON.parse(text), null, 2)
  } catch {
    return text
  }
}

onMounted(load)
</script>

<style scoped>
.json {
  margin: 0;
  padding: 12px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: rgba(6, 12, 15, 0.5);
  font-family: var(--font-mono);
  font-size: 11.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
  color: var(--text-2);
  max-height: 240px;
  overflow: auto;
}
</style>
