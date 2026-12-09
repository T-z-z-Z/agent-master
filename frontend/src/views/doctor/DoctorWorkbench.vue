<template>
  <div>
    <div class="page-head">
      <div>
        <h1>医生工作台</h1>
        <p class="sub">待处理问诊来自你所在科室；接诊后问诊锁定给你，其他医生不可同时接诊。</p>
      </div>
      <div class="page-head-actions">
        <button class="btn" type="button" :disabled="loading" @click="loadAll">
          <Icon name="refresh" />刷新
        </button>
        <RouterLink class="btn btn-ghost" to="/doctor/settings">工作状态设置</RouterLink>
      </div>
    </div>

    <div v-if="profile && profile.workStatus === 'offline'" class="notice danger" style="margin-bottom: 16px">
      <Icon name="alert" />
      <span>当前工作状态为<strong>离线</strong>，无法接诊新问诊。请前往<RouterLink class="link" to="/doctor/settings">个人设置</RouterLink>切换为在线。</span>
    </div>

    <div class="grid cols-5" style="margin-bottom: 18px">
      <StatCard label="待处理" :value="stats.pending" icon="clock" tone="warn" />
      <StatCard label="高风险待处理" :value="stats.highRiskPending" icon="alert" :tone="stats.highRiskPending ? 'danger' : ''" />
      <StatCard label="我的处理中" :value="stats.processing" icon="chat" tone="info" />
      <StatCard label="今日接诊" :value="stats.todayAccepted" icon="check" />
      <StatCard label="今日完成" :value="stats.todayCompleted" icon="document" tone="violet" />
    </div>

    <div class="split">
      <section class="panel">
        <div class="panel-head">
          <span class="panel-title">本科室待处理</span>
          <span class="panel-sub">{{ pendingTotal }} 条</span>
          <div class="spacer"></div>
          <div class="chips">
            <button v-for="option in riskOptions" :key="option.value" class="chip"
              :class="{ active: risk === option.value }" type="button" @click="filterRisk(option.value)">
              {{ option.label }}
            </button>
          </div>
        </div>

        <div v-if="loading"><LoadingBlock :rows="5" /></div>
        <div v-else-if="!pending.length">
          <EmptyState icon="check" title="当前没有待处理问诊" sub="高风险问诊会优先排序并出现在这里。" />
        </div>
        <template v-else>
          <div class="table-wrap">
            <table class="table">
              <thead>
                <tr>
                  <th>患者 / 主诉</th><th>风险</th><th>建议紧急程度</th><th>提交时间</th>
                  <th style="text-align: right">操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in pending" :key="item.id">
                  <td>
                    <div class="cell-main">{{ item.patientName }}
                      <span class="tiny muted">{{ item.patientAge ? `${item.patientAge} 岁` : '' }} {{ labelOf('gender', item.patientGender) }}</span>
                    </div>
                    <div class="cell-sub">{{ item.chiefComplaint }}</div>
                  </td>
                  <td><Badge :tone="toneOf('risk', item.riskLevel)">{{ labelOf('risk', item.riskLevel) }}</Badge></td>
                  <td class="small text-2">{{ item.urgency || '—' }}</td>
                  <td class="num small">{{ formatDateTime(item.submittedAt) }}</td>
                  <td>
                    <div class="actions">
                      <RouterLink class="btn btn-sm" :to="`/doctor/consultations/${item.id}`">查看</RouterLink>
                      <button class="btn btn-sm btn-primary" type="button" :disabled="acceptingId === item.id"
                        @click="accept(item)">
                        {{ acceptingId === item.id ? '接诊中…' : '接诊' }}
                      </button>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <Pager :page="page" :page-size="pageSize" :total="pendingTotal" @update:page="goPage" />
        </template>
      </section>

      <section class="panel">
        <div class="panel-head">
          <span class="panel-title">我的处理中</span>
          <span class="panel-sub">{{ processing.length }} 条</span>
        </div>
        <div v-if="loading"><LoadingBlock :rows="3" /></div>
        <div v-else-if="!processing.length">
          <EmptyState icon="chat" title="暂无处理中问诊" sub="从左侧清单接诊后会出现在这里。" />
        </div>
        <div v-else class="list">
          <RouterLink v-for="item in processing" :key="item.id" class="list-item clickable"
            :to="`/doctor/consultations/${item.id}`">
            <div class="item-main">
              <div class="item-title">
                <span>{{ item.patientName }}</span>
                <Badge :tone="toneOf('risk', item.riskLevel)">{{ labelOf('risk', item.riskLevel) }}</Badge>
              </div>
              <div class="item-sub">{{ item.chiefComplaint }}</div>
              <div class="tiny muted" style="margin-top: 3px">
                接诊于 {{ formatDateTime(item.acceptedAt) }}
              </div>
            </div>
            <Icon name="arrow" style="width: 16px; color: var(--mint-dim); margin-top: 6px" />
          </RouterLink>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import StatCard from '@/components/StatCard.vue'
import Pager from '@/components/Pager.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'
import { doctorApi } from '@/api'
import { toast } from '@/stores/toast'
import { labelOf, toneOf } from '@/utils/labels'
import { formatDateTime } from '@/utils/format'

const router = useRouter()

const riskOptions = [
  { value: 'all', label: '全部' },
  { value: 'high', label: '高风险' },
  { value: 'medium', label: '中风险' },
  { value: 'low', label: '低风险' },
]

const loading = ref(true)
const stats = ref({ pending: 0, highRiskPending: 0, processing: 0, todayAccepted: 0, todayCompleted: 0 })
const pending = ref([])
const processing = ref([])
const profile = ref(null)
const risk = ref('all')
const page = ref(1)
const pageSize = 10
const pendingTotal = ref(0)
const acceptingId = ref(null)

async function loadAll() {
  loading.value = true
  const results = await Promise.allSettled([
    doctorApi.stats(),
    doctorApi.pending({ risk: risk.value, page: page.value, pageSize }),
    doctorApi.processing(),
    doctorApi.getProfile(),
  ])
  const [statsRes, pendingRes, processingRes, profileRes] = results
  if (statsRes.status === 'fulfilled') stats.value = statsRes.value || stats.value
  if (pendingRes.status === 'fulfilled') {
    pending.value = pendingRes.value?.items || []
    pendingTotal.value = pendingRes.value?.total || 0
  }
  if (processingRes.status === 'fulfilled') processing.value = processingRes.value || []
  if (profileRes.status === 'fulfilled') profile.value = profileRes.value
  const failure = results.find((item) => item.status === 'rejected')
  if (failure) toast.error(failure.reason.message)
  loading.value = false
}

function filterRisk(value) {
  risk.value = value
  page.value = 1
  loadAll()
}

function goPage(next) {
  page.value = next
  loadAll()
}

async function accept(item) {
  acceptingId.value = item.id
  try {
    await doctorApi.accept(item.id)
    toast.success(`已接诊 ${item.patientName} 的问诊`)
    router.push(`/doctor/consultations/${item.id}`)
  } catch (error) {
    toast.error(error.message)
    await loadAll()
  } finally {
    acceptingId.value = null
  }
}

onMounted(loadAll)
</script>
