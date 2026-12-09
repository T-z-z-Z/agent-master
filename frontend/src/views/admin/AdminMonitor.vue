<template>
  <div>
    <div class="page-head">
      <div>
        <h1>模型监控</h1>
        <p class="sub">观察真实模型调用、降级比例、耗时告警，并对抽样回答进行人工质量评分与坏例治理。</p>
      </div>
      <div class="page-head-actions">
        <div class="chips">
          <button class="chip" :class="{ active: days === 7 }" type="button" @click="changeDays(7)">近 7 天</button>
          <button class="chip" :class="{ active: days === 30 }" type="button" @click="changeDays(30)">近 30 天</button>
        </div>
        <button class="btn" type="button" :disabled="overviewLoading" @click="loadOverview">
          <Icon name="refresh" />刷新
        </button>
      </div>
    </div>

    <div v-if="overview?.alertMessage" class="notice danger" style="margin-bottom: 16px">
      <Icon name="alert" />
      <span>{{ overview.alertMessage }}</span>
    </div>

    <div class="grid cols-6" style="margin-bottom: 18px; grid-template-columns: repeat(6, minmax(0, 1fr))">
      <StatCard label="总调用" :value="overview?.totalCalls ?? 0" icon="spark" />
      <StatCard label="成功率" :value="overview?.successRate ?? 0" unit="%" raw icon="check" tone="info" />
      <StatCard label="失败率" :value="overview?.failureRate ?? 0" unit="%" raw icon="alert" :tone="overview?.failureRate > 0 ? 'danger' : ''" />
      <StatCard label="降级率" :value="overview?.degradedRate ?? 0" unit="%" raw icon="wave" tone="warn" />
      <StatCard label="平均耗时" :value="overview?.avgLatencyMs ?? 0" unit="ms" raw icon="clock" />
      <StatCard label="今日调用" :value="overview?.todayCalls ?? 0" icon="activity" tone="violet" />
    </div>

    <div class="tabs">
      <button v-for="item in tabs" :key="item.value" class="tab" :class="{ active: tab === item.value }"
        type="button" @click="switchTab(item.value)">{{ item.label }}</button>
    </div>

    <!-- 调用记录 -->
    <section v-if="tab === 'calls'" class="panel">
      <div class="panel-body tight row wrap">
        <input v-model.trim="callFilters.scene" class="input input-sm" style="width: 190px"
          placeholder="场景，如 consultation" @keydown.enter="resetCalls" />
        <select v-model="callFilters.status" class="select select-sm" style="width: 130px" @change="resetCalls">
          <option value="">全部状态</option>
          <option value="success">成功</option>
          <option value="failed">失败</option>
          <option value="degraded">降级</option>
        </select>
        <button class="btn btn-sm" type="button" @click="resetCalls"><Icon name="search" />查询</button>
        <div class="spacer"></div>
        <span class="tiny muted mono">共 {{ callsTotal }} 条</span>
      </div>
      <div v-if="callsLoading"><LoadingBlock :rows="7" /></div>
      <div v-else-if="!calls.length">
        <EmptyState icon="pulse" title="暂无调用记录" sub="AI 问诊、辅助诊断与病历生成都会写入调用日志。" />
      </div>
      <template v-else>
        <div class="table-wrap">
          <table class="table">
            <thead>
              <tr>
                <th>#</th><th>场景 / 任务</th><th>模型</th><th>状态</th><th>耗时</th><th>Token</th>
                <th>开始时间</th><th style="text-align: right">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="call in calls" :key="call.id">
                <td class="num">{{ call.id }}</td>
                <td>
                  <div class="cell-main">{{ call.scene }}</div>
                  <div class="cell-sub mono">{{ call.taskType }}</div>
                </td>
                <td class="small muted">{{ call.modelName }}</td>
                <td><Badge :tone="toneOf('callStatus', call.status)">{{ labelOf('callStatus', call.status) }}</Badge></td>
                <td class="num small">{{ call.latencyMs }} ms</td>
                <td class="num small">{{ call.totalTokens ?? '—' }}</td>
                <td class="num small">{{ formatDateTime(call.startedAt) }}</td>
                <td>
                  <div class="actions">
                    <button class="btn btn-sm" type="button" @click="openCall(call)">详情</button>
                    <button class="btn btn-sm" type="button" @click="openReview(call)">评分</button>
                    <button class="btn btn-sm" type="button" @click="openBadCase(call)">坏例</button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <Pager :page="callsPage" :page-size="callsPageSize" :total="callsTotal" @update:page="goCallsPage" />
      </template>
    </section>

    <!-- 质量抽样 -->
    <section v-else-if="tab === 'sample'" class="panel">
      <div class="panel-head">
        <span class="panel-title">随机抽样 · 未评分成功调用</span>
        <div class="spacer"></div>
        <button class="btn btn-sm" type="button" :disabled="sampleLoading" @click="loadSample">
          <Icon name="refresh" />重新抽样
        </button>
      </div>
      <div v-if="sampleLoading"><LoadingBlock :rows="5" /></div>
      <div v-else-if="!sample.length">
        <EmptyState icon="check" title="暂无可抽样调用" sub="所有成功调用都已完成评分，或当前没有成功记录。" />
      </div>
      <div v-else class="list">
        <div v-for="call in sample" :key="call.id" class="list-item">
          <div class="item-main">
            <div class="item-title">
              <span class="mono">#{{ call.id }}</span>
              <Badge tone="info" no-dot>{{ call.scene }}</Badge>
              <span class="tiny muted mono">{{ call.taskType }}</span>
            </div>
            <div class="item-sub">模型 {{ call.modelName }} · {{ call.latencyMs }} ms · {{ call.totalTokens }} Token · {{ formatDateTime(call.startedAt) }}</div>
          </div>
          <div class="item-side">
            <button class="btn btn-sm btn-primary" type="button" @click="openReview(call)">评分</button>
          </div>
        </div>
      </div>
    </section>

    <!-- 评分记录 -->
    <section v-else-if="tab === 'quality'" class="panel">
      <div v-if="qualityLoading"><LoadingBlock :rows="6" /></div>
      <div v-else-if="!quality.length">
        <EmptyState icon="star" title="暂无质量评分" sub="在抽样或调用记录中评分后会显示在这里。" />
      </div>
      <template v-else>
        <div class="table-wrap">
          <table class="table">
            <thead><tr><th>调用</th><th>场景 / 任务</th><th>评分</th><th>评语</th><th>评分人</th><th>评分时间</th></tr></thead>
            <tbody>
              <tr v-for="item in quality" :key="item.id">
                <td class="num">#{{ item.callLogId }}</td>
                <td>
                  <div class="cell-main">{{ item.scene }}</div>
                  <div class="cell-sub mono">{{ item.taskType }}</div>
                </td>
                <td><span class="mono" style="color: var(--amber)">{{ item.score }} / 5</span></td>
                <td class="small text-2">{{ item.comment || '—' }}</td>
                <td class="small">{{ item.reviewerName || '—' }}</td>
                <td class="num small">{{ formatDateTime(item.reviewedAt) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <Pager :page="qualityPage" :page-size="qualityPageSize" :total="qualityTotal" @update:page="goQualityPage" />
      </template>
    </section>

    <!-- 坏例库 -->
    <section v-else-if="tab === 'bad'" class="panel">
      <div class="panel-body tight row wrap">
        <select v-model="badStatus" class="select select-sm" style="width: 130px" @change="resetBad">
          <option value="">全部状态</option>
          <option value="open">待处理</option>
          <option value="resolved">已解决</option>
        </select>
        <div class="spacer"></div>
        <span class="tiny muted mono">共 {{ badTotal }} 条</span>
      </div>
      <div v-if="badLoading"><LoadingBlock :rows="5" /></div>
      <div v-else-if="!badCases.length">
        <EmptyState icon="shield" title="暂无坏例" sub="在调用详情或列表中把低质量回答标记为坏例。" />
      </div>
      <template v-else>
        <div class="table-wrap">
          <table class="table">
            <thead><tr><th>调用</th><th>场景</th><th>问题描述</th><th>状态</th><th>标记人</th><th>时间</th><th style="text-align: right">操作</th></tr></thead>
            <tbody>
              <tr v-for="item in badCases" :key="item.id">
                <td class="num">#{{ item.callLogId }}</td>
                <td class="small text-2">{{ item.scene }}</td>
                <td class="small" style="max-width: 380px">{{ item.issue }}</td>
                <td><Badge :tone="toneOf('badCaseStatus', item.status)">{{ labelOf('badCaseStatus', item.status) }}</Badge></td>
                <td class="small">{{ item.createdByName || '—' }}</td>
                <td class="num small">{{ formatDateTime(item.createdAt) }}</td>
                <td>
                  <div class="actions">
                    <button v-if="item.status === 'open'" class="btn btn-sm btn-primary" type="button" @click="resolveBad(item)">
                      标记已解决
                    </button>
                    <span v-else class="tiny muted">{{ item.handledByName || '已处理' }}</span>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <Pager :page="badPage" :page-size="badPageSize" :total="badTotal" @update:page="goBadPage" />
      </template>
    </section>

    <!-- 调用详情 -->
    <ModalDialog v-model="callOpen" :title="`调用详情 #${callDetail?.id || ''}`" :sub="callDetail?.scene" size="wide">
      <div v-if="callLoading"><LoadingBlock :rows="5" /></div>
      <div v-else-if="callDetail" class="stack" style="gap: 14px">
        <dl class="kv wide">
          <dt>场景 / 任务</dt><dd>{{ callDetail.scene }} / {{ callDetail.taskType }}</dd>
          <dt>模型</dt><dd>{{ callDetail.modelName }}</dd>
          <dt>状态</dt><dd><Badge :tone="toneOf('callStatus', callDetail.status)">{{ labelOf('callStatus', callDetail.status) }}</Badge></dd>
          <dt>开始 / 结束</dt><dd>{{ formatDateTime(callDetail.startedAt) }} → {{ formatDateTime(callDetail.finishedAt) }}</dd>
          <dt>耗时</dt><dd>{{ callDetail.latencyMs }} ms</dd>
          <dt>Token</dt><dd>{{ callDetail.promptTokens }} 输入 + {{ callDetail.completionTokens }} 输出 = {{ callDetail.totalTokens }}</dd>
          <dt>业务对象</dt><dd>{{ callDetail.bizType }} #{{ callDetail.bizId }}</dd>
        </dl>
        <div v-if="callDetail.errorMessage" class="notice danger"><Icon name="alert" /><span>{{ callDetail.errorMessage }}</span></div>
        <div>
          <div class="section-title">输入摘要</div>
          <pre class="digest">{{ callDetail.inputDigest || '—' }}</pre>
        </div>
        <div>
          <div class="section-title">输出摘要</div>
          <pre class="digest">{{ callDetail.outputDigest || '—' }}</pre>
        </div>
      </div>
    </ModalDialog>

    <!-- 评分 -->
    <ModalDialog v-model="reviewOpen" title="质量评分" :sub="reviewTarget ? `调用 #${reviewTarget.id}` : ''" size="narrow">
      <div class="field" style="margin-bottom: 13px">
        <label>评分（1-5） <span class="req">*</span></label>
        <div class="chips">
          <button v-for="score in [1, 2, 3, 4, 5]" :key="score" class="chip"
            :class="{ active: reviewForm.score === score }" type="button" @click="reviewForm.score = score">
            {{ score }}
          </button>
        </div>
      </div>
      <div class="field">
        <label>评语</label>
        <textarea v-model.trim="reviewForm.comment" class="textarea" rows="3" maxlength="512"
          placeholder="例如：结构完整，建议补充复诊指征。" />
      </div>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="reviewOpen = false">取消</button>
        <button class="btn btn-primary" type="button" :disabled="reviewing || !reviewForm.score" @click="submitReview">
          {{ reviewing ? '提交中…' : '提交评分' }}
        </button>
      </template>
    </ModalDialog>

    <!-- 标记坏例 -->
    <ModalDialog v-model="badOpen" title="标记坏例" :sub="badTarget ? `调用 #${badTarget.id}` : ''" size="narrow">
      <div class="field">
        <label>问题描述 <span class="req">*</span></label>
        <textarea v-model.trim="badIssue" class="textarea" rows="3" maxlength="512"
          placeholder="5-512 个字符，例如：输出缺少风险提示，结构不完整。" />
      </div>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="badOpen = false">取消</button>
        <button class="btn btn-danger" type="button" :disabled="badSaving || badIssue.length < 5" @click="submitBadCase">
          {{ badSaving ? '提交中…' : '确认标记' }}
        </button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import StatCard from '@/components/StatCard.vue'
import Pager from '@/components/Pager.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import { adminApi } from '@/api'
import { toast } from '@/stores/toast'
import { labelOf, toneOf } from '@/utils/labels'
import { formatDateTime } from '@/utils/format'

const days = ref(7)
const overview = ref(null)
const overviewLoading = ref(true)

const tabs = [
  { value: 'calls', label: '调用记录' },
  { value: 'sample', label: '质量抽样' },
  { value: 'quality', label: '评分记录' },
  { value: 'bad', label: '坏例库' },
]
const tab = ref('calls')

async function loadOverview() {
  overviewLoading.value = true
  try {
    overview.value = await adminApi.monitorOverview({ days: days.value })
  } catch (error) {
    toast.error(error.message)
  } finally {
    overviewLoading.value = false
  }
}

function changeDays(value) {
  days.value = value
  loadOverview()
}

// 调用
const callFilters = reactive({ scene: '', status: '' })
const calls = ref([])
const callsPage = ref(1)
const callsPageSize = 20
const callsTotal = ref(0)
const callsLoading = ref(true)

async function loadCalls() {
  callsLoading.value = true
  try {
    const data = await adminApi.calls({
      scene: callFilters.scene || undefined,
      status: callFilters.status || undefined,
      page: callsPage.value,
      pageSize: callsPageSize,
    })
    calls.value = data?.items || []
    callsTotal.value = data?.total || 0
  } catch (error) {
    toast.error(error.message)
  } finally {
    callsLoading.value = false
  }
}

function resetCalls() {
  callsPage.value = 1
  loadCalls()
}
function goCallsPage(next) {
  callsPage.value = next
  loadCalls()
}

// 调用详情
const callOpen = ref(false)
const callLoading = ref(false)
const callDetail = ref(null)

async function openCall(call) {
  callDetail.value = call
  callOpen.value = true
  callLoading.value = true
  try {
    callDetail.value = await adminApi.callDetail(call.id)
  } catch (error) {
    toast.error(error.message)
  } finally {
    callLoading.value = false
  }
}

// 抽样
const sample = ref([])
const sampleLoading = ref(false)

async function loadSample() {
  sampleLoading.value = true
  try {
    sample.value = (await adminApi.sample()) || []
  } catch (error) {
    toast.error(error.message)
  } finally {
    sampleLoading.value = false
  }
}

// 评分记录
const quality = ref([])
const qualityPage = ref(1)
const qualityPageSize = 20
const qualityTotal = ref(0)
const qualityLoading = ref(false)

async function loadQuality() {
  qualityLoading.value = true
  try {
    const data = await adminApi.quality({ page: qualityPage.value, pageSize: qualityPageSize })
    quality.value = data?.items || []
    qualityTotal.value = data?.total || 0
  } catch (error) {
    toast.error(error.message)
  } finally {
    qualityLoading.value = false
  }
}
function goQualityPage(next) {
  qualityPage.value = next
  loadQuality()
}

// 坏例
const badCases = ref([])
const badStatus = ref('')
const badPage = ref(1)
const badPageSize = 20
const badTotal = ref(0)
const badLoading = ref(false)

async function loadBadCases() {
  badLoading.value = true
  try {
    const data = await adminApi.badCases({
      status: badStatus.value || undefined,
      page: badPage.value,
      pageSize: badPageSize,
    })
    badCases.value = data?.items || []
    badTotal.value = data?.total || 0
  } catch (error) {
    toast.error(error.message)
  } finally {
    badLoading.value = false
  }
}
function resetBad() {
  badPage.value = 1
  loadBadCases()
}
function goBadPage(next) {
  badPage.value = next
  loadBadCases()
}

async function resolveBad(item) {
  try {
    await adminApi.resolveBadCase(item.id)
    toast.success('坏例已标记为解决')
    await loadBadCases()
    await loadOverview()
  } catch (error) {
    toast.error(error.message)
  }
}

// 评分
const reviewOpen = ref(false)
const reviewTarget = ref(null)
const reviewForm = reactive({ score: 0, comment: '' })
const reviewing = ref(false)

function openReview(call) {
  reviewTarget.value = call
  reviewForm.score = 0
  reviewForm.comment = ''
  reviewOpen.value = true
}

async function submitReview() {
  if (!reviewTarget.value || !reviewForm.score) return
  reviewing.value = true
  try {
    await adminApi.reviewCall(reviewTarget.value.id, {
      score: reviewForm.score,
      comment: reviewForm.comment || undefined,
    })
    reviewOpen.value = false
    toast.success('评分已提交')
    await loadQuality()
    if (tab.value === 'sample') await loadSample()
  } catch (error) {
    toast.error(error.message)
  } finally {
    reviewing.value = false
  }
}

// 坏例标记
const badOpen = ref(false)
const badTarget = ref(null)
const badIssue = ref('')
const badSaving = ref(false)

function openBadCase(call) {
  badTarget.value = call
  badIssue.value = ''
  badOpen.value = true
}

async function submitBadCase() {
  if (!badTarget.value) return
  badSaving.value = true
  try {
    await adminApi.createBadCase({ callLogId: badTarget.value.id, issue: badIssue.value })
    badOpen.value = false
    toast.success('已标记为坏例')
    await loadBadCases()
    await loadOverview()
  } catch (error) {
    toast.error(error.message)
  } finally {
    badSaving.value = false
  }
}

function switchTab(value) {
  tab.value = value
  if (value === 'calls') loadCalls()
  if (value === 'sample') loadSample()
  if (value === 'quality') loadQuality()
  if (value === 'bad') loadBadCases()
}

onMounted(() => {
  loadOverview()
  loadCalls()
})
</script>

<style scoped>
.digest {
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
  max-height: 200px;
  overflow: auto;
}
@media (max-width: 1180px) {
  .grid.cols-6 { grid-template-columns: repeat(3, minmax(0, 1fr)) !important; }
}
@media (max-width: 720px) {
  .grid.cols-6 { grid-template-columns: repeat(2, minmax(0, 1fr)) !important; }
}
</style>
