<template>
  <div>
    <div class="page-head">
      <div>
        <RouterLink class="link small" to="/patient/consultations">← 返回问诊列表</RouterLink>
        <h1 style="margin-top: 7px">{{ consult?.chiefComplaint || '问诊会话' }}</h1>
        <p class="sub mono" v-if="consult">{{ consult.consultationNo }} · 创建于 {{ formatDateTime(consult.createdAt) }}</p>
      </div>
      <div class="page-head-actions" v-if="consult">
        <Badge :tone="toneOf('consultationStatus', consult.status)">{{ labelOf('consultationStatus', consult.status) }}</Badge>
        <Badge :tone="toneOf('risk', consult.riskLevel)">{{ labelOf('risk', consult.riskLevel) }}</Badge>
        <Badge v-if="consult.redFlag" tone="danger">红旗症状</Badge>
      </div>
    </div>

    <div v-if="loading" class="panel">
      <LoadingBlock :rows="8" />
    </div>

    <div v-else-if="consult" class="split">
      <div class="stack">
        <div v-if="consult.redFlag" class="notice danger">
          <Icon name="alert" />
          <span><strong>已识别高风险信号。</strong>系统已优先提示立即就医，请勿仅依赖线上问诊。如出现呼吸困难、胸痛、意识障碍或大出血，请立即拨打急救电话或前往急诊。</span>
        </div>

        <div v-if="consult.status === 'pending'" class="notice info">
          <Icon name="clock" />
          <span>问诊已提交至 <strong>{{ consult.departmentName || consult.suggestedDepartmentName || '目标科室' }}</strong>，正在等待医生接诊。接诊后你可以在这里看到处理进展。</span>
        </div>
        <div v-else-if="consult.status === 'processing'" class="notice info">
          <Icon name="user" />
          <span>医生 <strong>{{ consult.doctorName || '已接诊医生' }}</strong> 已接诊，正在处理你的问诊。完成后病历会出现在健康档案中。</span>
        </div>
        <div v-else-if="consult.status === 'completed'" class="notice">
          <Icon name="check" />
          <span>医生已完成回复。<RouterLink class="link" to="/patient/archive">前往健康档案查看病历</RouterLink>。</span>
        </div>
        <div v-else-if="consult.status === 'closed'" class="notice danger">
          <Icon name="info" />
          <span>该问诊已关闭{{ consult.closeReason ? `：${consult.closeReason}` : '。' }}</span>
        </div>

        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">问诊对话</span>
            <span class="panel-sub">{{ messages.length }} 条消息</span>
            <div class="spacer"></div>
            <span class="tiny muted" v-if="detail">
              患者轮次 {{ detail.patientMessageCount }} / {{ detail.maxRounds }}
            </span>
          </div>

          <div ref="chatScroll" class="chat-scroll" style="height: 430px">
            <div v-for="msg in messages" :key="msg.id" class="msg" :class="msg.senderType">
              <div class="msg-avatar">{{ senderInitial(msg.senderType) }}</div>
              <div class="msg-body">
                <div class="msg-meta">
                  <span>{{ senderLabel(msg.senderType) }}</span>
                  <span class="mono">{{ formatTime(msg.createdAt) }}</span>
                </div>
                <div class="msg-bubble" :class="{ summary: msg.messageType === 'summary' }">{{ msg.content }}</div>
              </div>
            </div>
            <div v-if="!messages.length" class="empty">
              <div class="empty-title">暂无消息</div>
              <div class="empty-sub">发送第一条症状描述开始问诊。</div>
            </div>
          </div>

          <div v-if="canChat" class="composer">
            <textarea v-model="message" class="textarea" rows="1" maxlength="1000"
              placeholder="继续描述症状、持续时间、伴随症状、既往史或用药情况…"
              @keydown.enter.exact.prevent="send" />
            <button class="btn btn-primary" type="button" :disabled="sending || !message.trim()" @click="send">
              <Icon name="send" />{{ sending ? '发送中' : '发送' }}
            </button>
          </div>
          <div v-else-if="errored" class="panel-foot">
            <span class="muted small">会话加载失败，请返回列表重试。</span>
          </div>
        </section>

        <section v-if="showAnalysis" class="panel">
          <div class="panel-head">
            <span class="panel-title">AI 症状分析</span>
            <span class="panel-sub">AI ANALYSIS</span>
            <div class="spacer"></div>
            <Badge v-if="analysis?.degraded || consult.degraded" tone="warn">降级演示</Badge>
          </div>
          <div class="panel-body stack" style="gap: 14px">
            <div>
              <div class="section-title">症状摘要</div>
              <p class="text-2" style="font-size: 13px; line-height: 1.8">{{ analysisText.summary || consult.symptomSummary || '—' }}</p>
            </div>
            <div>
              <div class="section-title">分析</div>
              <p class="text-2" style="font-size: 13px; line-height: 1.8">{{ analysisText.analysis || consult.aiAnalysis || '—' }}</p>
            </div>
            <div>
              <div class="section-title">就诊建议</div>
              <p class="text-2" style="font-size: 13px; line-height: 1.8">{{ analysisText.advice || consult.aiAdvice || '—' }}</p>
            </div>
            <div class="row wrap" style="gap: 8px">
              <Badge tone="accent" no-dot>建议科室：{{ analysisText.departmentName || consult.suggestedDepartmentName || '—' }}</Badge>
              <Badge tone="info" no-dot>紧急程度：{{ analysisText.urgency || consult.urgency || '—' }}</Badge>
            </div>
            <div v-if="analysis?.careAdvice?.length" class="grid cols-2">
              <div>
                <div class="section-title">居家观察</div>
                <ul style="margin: 0; padding-left: 18px; color: var(--text-2); font-size: 12px; line-height: 1.9">
                  <li v-for="item in analysis.careAdvice" :key="item">{{ item }}</li>
                </ul>
              </div>
              <div>
                <div class="section-title">需就医信号</div>
                <ul style="margin: 0; padding-left: 18px; color: #f2aca5; font-size: 12px; line-height: 1.9">
                  <li v-for="item in analysis.visitSignals" :key="item">{{ item }}</li>
                </ul>
              </div>
            </div>
            <p class="disclaimer">{{ analysisText.disclaimer || consult.disclaimer }}</p>
          </div>
        </section>
      </div>

      <div class="stack">
        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">症状槽位</span>
            <div class="spacer"></div>
            <span class="mono small text-2">{{ symptom?.completion ?? 0 }}%</span>
          </div>
          <div class="panel-body">
            <div class="meter" style="margin-bottom: 14px">
              <span :style="{ width: `${symptom?.completion ?? 0}%` }"></span>
            </div>
            <dl class="kv">
              <dt>持续时间</dt><dd>{{ symptom?.durationText || '未采集' }}</dd>
              <dt>严重程度</dt><dd>{{ symptom?.severity ? labelOf('severity', symptom.severity) : '未采集' }}</dd>
              <dt>体温</dt><dd>{{ symptom?.temperatureC != null ? `${symptom.temperatureC} ℃` : '未采集' }}</dd>
              <dt>伴随症状</dt><dd>{{ symptom?.accompanyingSymptoms || '未采集' }}</dd>
              <dt>既往史</dt><dd>{{ symptom?.pastHistory || '未采集' }}</dd>
              <dt>过敏史</dt><dd>{{ symptom?.allergyHistory || '未采集' }}</dd>
              <dt>用药情况</dt><dd>{{ symptom?.medicationHistory || '未采集' }}</dd>
            </dl>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">问诊信息</span>
          </div>
          <div class="panel-body">
            <dl class="kv">
              <dt>建议科室</dt><dd>{{ consult.suggestedDepartmentName || '—' }}</dd>
              <dt>接诊科室</dt><dd>{{ consult.departmentName || '—' }}</dd>
              <dt>接诊医生</dt><dd>{{ consult.doctorName || '—' }}</dd>
              <dt>症状分类</dt><dd>{{ consult.symptomCategory || '—' }}</dd>
              <dt>提交时间</dt><dd>{{ consult.submittedAt ? formatDateTime(consult.submittedAt) : '—' }}</dd>
            </dl>
          </div>
          <div v-if="canAct" class="panel-foot" style="flex-wrap: wrap">
            <button class="btn btn-sm" type="button" :disabled="analyzing || !detail?.canAnalyze"
              :title="!detail?.canAnalyze ? '需满足轮次与槽位条件' : ''" @click="analyze">
              <Icon name="spark" />{{ analyzing ? '分析中…' : '生成分析' }}
            </button>
            <button class="btn btn-primary btn-sm" type="button" :disabled="!detail?.canSubmit || submitting" @click="submitOpen = true">
              提交复核
            </button>
          </div>
          <div v-if="canAct && detail?.missingForSubmit?.length" class="panel-body" style="padding-top: 0">
            <div class="section-title" style="margin-bottom: 7px">提交前还需要</div>
            <div class="chips">
              <span v-for="item in detail.missingForSubmit" :key="item" class="chip" style="cursor: default; color: var(--amber); border-color: rgba(240,179,106,.3)">{{ item }}</span>
            </div>
          </div>
          <div v-if="consult.status === 'pending'" class="panel-foot">
            <button class="btn btn-danger btn-sm" type="button" @click="withdrawOpen = true">撤回问诊</button>
          </div>
        </section>

        <div class="notice">
          <Icon name="info" />
          <span>AI 建议仅供参考，不能替代医生诊断。紧急情况请立即线下就医。</span>
        </div>
      </div>
    </div>

    <ModalDialog v-model="submitOpen" title="提交医生复核" sub="SUBMIT FOR REVIEW" size="narrow">
      <p class="text-2" style="font-size: 13px; line-height: 1.8">
        提交后问诊将进入 <strong style="color: var(--mint)">{{ consult?.suggestedDepartmentName || '建议科室' }}</strong> 的待处理池，等待医生接诊。
        对话内容将不可再修改，同时授权接诊医生查看本单对话及本次问诊相关的健康基础信息。
      </p>
      <div class="notice" style="margin-top: 14px">
        <Icon name="shield" />
        <span>正常问诊需完成至少 3 轮有效追问与 2 项关键槽位，并先生成症状分析。红旗症状场景自动豁免。</span>
      </div>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="submitOpen = false">取消</button>
        <button class="btn btn-primary" type="button" :disabled="submitting" @click="submit">
          {{ submitting ? '提交中…' : '确认提交' }}
        </button>
      </template>
    </ModalDialog>

    <ModalDialog v-model="withdrawOpen" title="撤回问诊" sub="WITHDRAW" size="narrow">
      <p class="text-2" style="font-size: 13px; line-height: 1.8">
        撤回后问诊进入终态「已关闭」，不可恢复，医生将不再处理该问诊单。
      </p>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="withdrawOpen = false">取消</button>
        <button class="btn btn-danger" type="button" :disabled="withdrawing" @click="withdraw">
          {{ withdrawing ? '撤回中…' : '确认撤回' }}
        </button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import { patientApi } from '@/api'
import { toast } from '@/stores/toast'
import { labelOf, toneOf } from '@/utils/labels'
import { formatDateTime, formatTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const id = route.params.id

const loading = ref(true)
const errored = ref(false)
const detail = ref(null)
const analysis = ref(null)
const message = ref('')
const sending = ref(false)
const analyzing = ref(false)
const submitting = ref(false)
const withdrawing = ref(false)
const submitOpen = ref(false)
const withdrawOpen = ref(false)
const chatScroll = ref(null)

const consult = computed(() => detail.value?.consultation || null)
const messages = computed(() => detail.value?.messages || [])
const symptom = computed(() => detail.value?.symptom || null)
const canChat = computed(() => ['draft', 'in_progress'].includes(consult.value?.status))
const canAct = computed(() => ['draft', 'in_progress'].includes(consult.value?.status))
const showAnalysis = computed(() => analysis.value || consult.value?.aiAnalysis || consult.value?.aiAdvice)

const analysisText = computed(() => ({
  summary: analysis.value?.summary || '',
  analysis: analysis.value?.analysis || '',
  advice: analysis.value?.advice || '',
  departmentName: analysis.value?.suggestedDepartmentName || '',
  urgency: analysis.value?.urgency || '',
  degraded: analysis.value?.degraded || false,
  disclaimer: analysis.value?.disclaimer || '',
}))

function senderLabel(type) {
  return { patient: '我', ai: '澄明智能助手', doctor: '医生', system: '系统' }[type] || type
}

function senderInitial(type) {
  return { patient: '我', ai: 'AI', doctor: '医', system: '系' }[type] || '?'
}

function scrollBottom() {
  nextTick(() => {
    if (chatScroll.value) chatScroll.value.scrollTop = chatScroll.value.scrollHeight
  })
}

async function load() {
  loading.value = true
  errored.value = false
  try {
    detail.value = await patientApi.getConsultation(id)
    scrollBottom()
  } catch (error) {
    errored.value = true
    toast.error(error.message)
    if (error.status === 404 || error.status === 403) {
      router.replace('/patient/consultations')
    }
  } finally {
    loading.value = false
  }
}

async function send() {
  const content = message.value.trim()
  if (!content || sending.value) return
  sending.value = true
  try {
    const result = await patientApi.sendMessage(id, { content })
    detail.value = result.detail
    message.value = ''
    if (result.degraded) toast.warn('模型暂不可用，本条回复为演示降级内容')
    scrollBottom()
  } catch (error) {
    toast.error(error.message)
  } finally {
    sending.value = false
  }
}

async function analyze() {
  analyzing.value = true
  try {
    analysis.value = await patientApi.analyze(id)
    await load()
    toast.success('症状分析已生成')
  } catch (error) {
    toast.error(error.message)
  } finally {
    analyzing.value = false
  }
}

async function submit() {
  submitting.value = true
  try {
    detail.value = await patientApi.submitConsultation(id)
    submitOpen.value = false
    toast.success('已提交医生复核，请等待接诊')
    scrollBottom()
  } catch (error) {
    toast.error(error.message)
  } finally {
    submitting.value = false
  }
}

async function withdraw() {
  withdrawing.value = true
  try {
    detail.value = await patientApi.withdrawConsultation(id)
    withdrawOpen.value = false
    toast.success('问诊已撤回')
  } catch (error) {
    toast.error(error.message)
  } finally {
    withdrawing.value = false
  }
}

onMounted(load)
</script>
