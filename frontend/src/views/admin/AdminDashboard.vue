<template>
  <div>
    <div class="page-head">
      <div>
        <h1>数据看板</h1>
        <p class="sub">指标来自平台业务库与模型调用记录，包含初始化演示数据。降级调用单独计数，不计入真实成功率。</p>
      </div>
      <div class="page-head-actions">
        <div class="chips">
          <button class="chip" :class="{ active: days === 7 }" type="button" @click="changeDays(7)">近 7 天</button>
          <button class="chip" :class="{ active: days === 30 }" type="button" @click="changeDays(30)">近 30 天</button>
        </div>
        <button class="btn" type="button" :disabled="loading" @click="load">
          <Icon name="refresh" />刷新
        </button>
      </div>
    </div>

    <div v-if="loading">
      <div class="grid cols-5" style="margin-bottom: 16px">
        <div v-for="i in 5" :key="i" class="skeleton skeleton-block" />
      </div>
      <div class="skeleton" style="height: 280px"></div>
    </div>

    <template v-else-if="data">
      <div class="grid cols-5" style="margin-bottom: 16px">
        <StatCard label="今日问诊" :value="metrics.todayConsultations" icon="chat" />
        <StatCard label="当前待处理" :value="metrics.pending" icon="clock" tone="warn" />
        <StatCard label="累计完成" :value="metrics.completed" icon="check" />
        <StatCard label="完成率" :value="metrics.completionRate" unit="%" raw icon="target" tone="info" />
        <StatCard label="今日 AI 调用" :value="metrics.aiCallsToday" icon="spark" tone="violet" />
      </div>
      <div class="grid cols-5" style="margin-bottom: 18px">
        <StatCard label="降级率" :value="metrics.degradedRate" unit="%" raw icon="alert" :tone="metrics.degradedRate > 0 ? 'warn' : ''" />
        <StatCard label="平均耗时" :value="metrics.avgLatencyMs" unit="ms" raw icon="clock" />
        <StatCard label="在线医生" :value="metrics.onlineDoctors" icon="user" tone="info" />
        <StatCard label="已发布知识" :value="metrics.publishedKnowledge" icon="book" />
        <StatCard label="新增患者" :value="metrics.newPatients" icon="users" tone="violet" />
      </div>

      <div class="split">
        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">业务趋势</span>
            <span class="panel-sub">{{ data.rangeDays }} DAYS</span>
            <div class="spacer"></div>
            <RouterLink class="link small" to="/admin/monitor">查看模型监控</RouterLink>
          </div>
          <div class="panel-body">
            <TrendChart :data="data.trends || []" />
          </div>
        </section>

        <div class="stack">
          <section class="panel">
            <div class="panel-head"><span class="panel-title">平台状态</span></div>
            <div class="panel-body">
              <dl class="kv">
                <dt>高风险待处理</dt><dd><Badge :tone="status.highRiskPending ? 'danger' : 'success'">{{ status.highRiskPending }}</Badge></dd>
                <dt>超时待处理</dt><dd><Badge :tone="status.overduePending ? 'warn' : 'success'">{{ status.overduePending }}</Badge></dd>
                <dt>未解决坏例</dt><dd><Badge :tone="status.openBadCases ? 'warn' : 'success'">{{ status.openBadCases }}</Badge></dd>
                <dt>演示模式</dt><dd><Badge :tone="status.demoMode ? 'warn' : 'success'">{{ status.demoMode ? '已开启' : '关闭' }}</Badge></dd>
                <dt>模型供应商</dt><dd class="mono">{{ status.aiProvider || '—' }}</dd>
              </dl>
              <div class="notice" style="margin-top: 14px">
                <Icon name="info" />
                <span>超时阈值读取系统配置 `consultation.pending_timeout_hours`，默认 72 小时。</span>
              </div>
            </div>
          </section>

          <section class="panel">
            <div class="panel-head"><span class="panel-title">快捷入口</span></div>
            <div class="panel-body row wrap" style="gap: 8px">
              <RouterLink class="btn btn-sm" to="/admin/users">用户管理</RouterLink>
              <RouterLink class="btn btn-sm" to="/admin/knowledge">知识审核</RouterLink>
              <RouterLink class="btn btn-sm" to="/admin/audit">审计日志</RouterLink>
            </div>
          </section>
        </div>
      </div>

      <div class="grid cols-2" style="margin-top: 16px">
        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">症状分类分布</span>
            <span class="panel-sub">DISTRIBUTION</span>
          </div>
          <div class="panel-body">
            <div v-if="!distributions.length" class="muted small">暂无分布数据。</div>
            <div v-else class="bar-list">
              <div v-for="item in distributions" :key="item.name" class="bar-item">
                <span class="bar-label">{{ item.name }}</span>
                <div class="bar-track">
                  <div class="bar-fill" :style="{ width: `${barWidth(item.value)}%` }"></div>
                </div>
                <span class="bar-value">{{ item.value }}</span>
              </div>
            </div>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">医生处理排行</span>
            <span class="panel-sub">RANKING</span>
          </div>
          <div v-if="!ranking.length" class="panel-body muted small">暂无排行数据。</div>
          <div v-else class="table-wrap">
            <table class="table">
              <thead><tr><th>#</th><th>医生</th><th>科室</th><th style="text-align: right">完成数</th></tr></thead>
              <tbody>
                <tr v-for="(item, index) in ranking" :key="item.doctorId">
                  <td class="num">{{ index + 1 }}</td>
                  <td class="cell-main">{{ item.name }}</td>
                  <td class="small text-2">{{ item.department }}</td>
                  <td class="num" style="text-align: right">{{ item.completed }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import StatCard from '@/components/StatCard.vue'
import TrendChart from '@/components/TrendChart.vue'
import { adminApi } from '@/api'
import { toast } from '@/stores/toast'

const days = ref(7)
const loading = ref(true)
const data = ref(null)

const metrics = computed(() => data.value?.metrics || {})
const status = computed(() => data.value?.platformStatus || {})
const distributions = computed(() => data.value?.distributions || [])
const ranking = computed(() => data.value?.doctorRanking || [])

const maxDistribution = computed(() => Math.max(1, ...distributions.value.map((item) => item.value)))

function barWidth(value) {
  return Math.max(4, Math.round((value / maxDistribution.value) * 100))
}

async function load() {
  loading.value = true
  try {
    data.value = await adminApi.dashboard({ days: days.value })
  } catch (error) {
    toast.error(error.message)
  } finally {
    loading.value = false
  }
}

function changeDays(value) {
  days.value = value
  load()
}

onMounted(load)
</script>
