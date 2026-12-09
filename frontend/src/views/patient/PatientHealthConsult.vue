<template>
  <div>
    <div class="page-head">
      <div>
        <h1>健康咨询</h1>
        <p class="sub">疾病知识、用药安全与检查报告解读。健康咨询独立保存，不生成问诊单，也不进入医生工作台。</p>
      </div>
      <div class="page-head-actions">
        <RouterLink class="btn btn-ghost" to="/patient/consultations">需要医生复核？去问诊</RouterLink>
      </div>
    </div>

    <div class="split">
      <div class="stack">
        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">发起咨询</span>
            <span class="panel-sub">ASK A QUESTION</span>
          </div>
          <div class="panel-body">
            <div class="chips" style="margin-bottom: 14px">
              <button v-for="option in types" :key="option.value" class="chip"
                :class="{ active: type === option.value }" type="button" @click="type = option.value">
                {{ option.label }}
              </button>
            </div>

            <div v-if="type === 'report'" class="field" style="margin-bottom: 14px">
              <label>选择本人报告 <span class="req">*</span></label>
              <select v-model="reportId" class="select">
                <option value="">请选择一份检查报告</option>
                <option v-for="report in reports" :key="report.id" :value="report.id">
                  {{ report.reportType }} · {{ report.reportDate }} · {{ report.hospital }}
                </option>
              </select>
              <span class="hint" v-if="!reports.length">当前没有检查报告，请先在健康档案中查看演示数据。</span>
            </div>

            <div class="field">
              <label for="question">你的问题 <span class="req">*</span></label>
              <textarea id="question" v-model.trim="question" class="textarea" maxlength="1000"
                :placeholder="placeholder" />
              <span class="hint">{{ question.length }} / 1000，至少 5 个字符</span>
            </div>

            <div class="row between" style="margin-top: 14px">
              <span class="tiny muted">回答会标注来源：知识库命中 / AI 生成 / 降级演示。</span>
              <button class="btn btn-primary" type="button" :disabled="submitting || question.length < 5" @click="ask">
                <Icon name="spark" />{{ submitting ? '思考中…' : '获取回答' }}
              </button>
            </div>
          </div>
        </section>

        <section v-if="answer" class="panel">
          <div class="panel-head">
            <span class="panel-title">回答</span>
            <div class="spacer"></div>
            <Badge :tone="sourceTone(answer.sourceType)">{{ sourceLabel(answer.sourceType) }}</Badge>
            <Badge v-if="answer.degraded" tone="warn">降级</Badge>
          </div>
          <div class="panel-body">
            <p class="section-title" style="margin-bottom: 6px">问题</p>
            <p class="text-2" style="font-size: 13px; margin-bottom: 16px">{{ answer.question }}</p>
            <p class="section-title" style="margin-bottom: 6px">回答</p>
            <p style="font-size: 13.5px; line-height: 1.9; white-space: pre-wrap">{{ answer.answer }}</p>
            <div class="row wrap" style="margin-top: 16px; gap: 8px">
              <RouterLink v-if="answer.knowledgeId" class="btn btn-sm"
                :to="`/patient/knowledge/${answer.knowledgeId}`">
                <Icon name="book" />查看知识原文
              </RouterLink>
              <span class="tiny muted mono">#{{ answer.id }} · {{ formatDateTime(answer.createdAt) }}</span>
            </div>
            <p class="disclaimer">{{ answer.disclaimer }}</p>
          </div>
        </section>

        <div v-else class="panel">
          <EmptyState icon="spark" title="等待你的第一个问题"
            sub="例如：咳嗽三天需要去医院吗？布洛芬和感冒药能一起吃吗？" />
        </div>
      </div>

      <section class="panel">
        <div class="panel-head">
          <span class="panel-title">咨询记录</span>
          <span class="panel-sub">{{ total }} 条</span>
          <div class="spacer"></div>
          <button class="btn btn-icon btn-sm" type="button" title="刷新" @click="loadHistory">
            <Icon name="refresh" style="width: 14px; height: 14px" />
          </button>
        </div>
        <div v-if="historyLoading">
          <LoadingBlock :rows="4" />
        </div>
        <div v-else-if="!history.length">
          <EmptyState icon="clock" title="暂无咨询记录" sub="提交第一个问题后会显示在这里。" />
        </div>
        <div v-else class="list">
          <button v-for="item in history" :key="item.id" class="list-item clickable" type="button"
            style="width: 100%; text-align: left; background: none" @click="openHistory(item)">
            <div class="item-main">
              <div class="item-title">
                <Badge tone="info" no-dot>{{ labelOf('consultType', item.type) }}</Badge>
                <span style="font-size: 12.5px">{{ item.question }}</span>
              </div>
              <div class="item-sub">{{ item.answer }}</div>
            </div>
            <div class="item-side">{{ formatRelative(item.createdAt) }}</div>
          </button>
        </div>
        <Pager :page="page" :page-size="pageSize" :total="total" @update:page="goPage" />
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import Pager from '@/components/Pager.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'
import { patientApi } from '@/api'
import { toast } from '@/stores/toast'
import { labelOf } from '@/utils/labels'
import { formatDateTime, formatRelative } from '@/utils/format'

const types = [
  { value: 'disease', label: '疾病问答' },
  { value: 'medication', label: '用药指导' },
  { value: 'report', label: '报告解读' },
]

const type = ref('disease')
const question = ref('')
const reportId = ref('')
const reports = ref([])
const submitting = ref(false)
const answer = ref(null)

const history = ref([])
const page = ref(1)
const pageSize = 8
const total = ref(0)
const historyLoading = ref(true)

const placeholder = computed(() => {
  if (type.value === 'medication') return '例如：服用降压药期间可以同时吃感冒药吗？'
  if (type.value === 'report') return '例如：这份血常规里白细胞偏高需要担心吗？'
  return '例如：咳嗽三天，伴低烧，需要去医院吗？'
})

function sourceLabel(source) {
  return { knowledge: '知识库命中', ai: 'AI 生成', fallback: '降级演示' }[source] || source || '—'
}
function sourceTone(source) {
  return { knowledge: 'success', ai: 'info', fallback: 'warn' }[source] || 'muted'
}

async function loadReports() {
  try {
    reports.value = (await patientApi.listReports()) || []
  } catch {
    reports.value = []
  }
}

async function loadHistory() {
  historyLoading.value = true
  try {
    const data = await patientApi.listHealthConsults({ page: page.value, pageSize })
    history.value = data?.items || []
    total.value = data?.total || 0
  } catch (error) {
    toast.error(error.message)
  } finally {
    historyLoading.value = false
  }
}

function goPage(next) {
  page.value = next
  loadHistory()
}

async function ask() {
  if (question.value.length < 5) {
    toast.warn('问题至少 5 个字符')
    return
  }
  if (type.value === 'report' && !reportId.value) {
    toast.warn('报告解读需要选择一份本人报告')
    return
  }
  submitting.value = true
  try {
    const payload = { type: type.value, question: question.value }
    if (type.value === 'report') payload.reportId = Number(reportId.value)
    answer.value = await patientApi.createHealthConsult(payload)
    toast.success('回答已生成')
    page.value = 1
    await loadHistory()
    await loadReports()
  } catch (error) {
    toast.error(error.message)
  } finally {
    submitting.value = false
  }
}

async function openHistory(item) {
  try {
    answer.value = await patientApi.getHealthConsult(item.id)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } catch (error) {
    toast.error(error.message)
  }
}

onMounted(() => {
  loadReports()
  loadHistory()
})
</script>
