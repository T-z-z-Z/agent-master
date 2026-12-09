<template>
  <div>
    <div class="page-head">
      <div>
        <RouterLink class="link small" to="/doctor">← 返回工作台</RouterLink>
        <h1 style="margin-top: 7px">{{ consult?.chiefComplaint || '问诊处理' }}</h1>
        <p class="sub mono" v-if="consult">
          {{ consult.consultationNo }} · {{ patientInfo?.patientName || '患者' }}
          <template v-if="patientInfo?.patientAge"> · {{ patientInfo.patientAge }} 岁</template>
          <template v-if="patientInfo?.patientGender"> · {{ labelOf('gender', patientInfo.patientGender) }}</template>
        </p>
      </div>
      <div class="page-head-actions" v-if="consult">
        <Badge :tone="toneOf('consultationStatus', consult.status)">{{ labelOf('consultationStatus', consult.status) }}</Badge>
        <Badge :tone="toneOf('risk', consult.riskLevel)">{{ labelOf('risk', consult.riskLevel) }}</Badge>
        <Badge v-if="consult.redFlag" tone="danger">红旗症状</Badge>
      </div>
    </div>

    <div v-if="loading" class="panel"><LoadingBlock :rows="8" /></div>

    <template v-else-if="consult">
      <!-- 待接诊 -->
      <div v-if="consult.status === 'pending'" class="stack">
        <div class="notice" style="border-color: rgba(111,227,196,.3); background: rgba(111,227,196,.06); color: #bdeee0">
          <Icon name="clock" />
          <span>该问诊处于待处理状态。接诊后将锁定给你，并解锁完整对话、AI 辅助诊断与病历编辑。</span>
        </div>

        <div class="grid cols-2">
          <section class="panel">
            <div class="panel-head"><span class="panel-title">问诊摘要</span></div>
            <div class="panel-body">
              <dl class="kv wide">
                <dt>主诉</dt><dd>{{ consult.chiefComplaint }}</dd>
                <dt>症状分类</dt><dd>{{ consult.symptomCategory || '—' }}</dd>
                <dt>紧急程度</dt><dd>{{ consult.urgency || '—' }}</dd>
                <dt>建议科室</dt><dd>{{ consult.suggestedDepartmentName || '—' }}</dd>
                <dt>提交时间</dt><dd>{{ formatDateTime(consult.submittedAt) }}</dd>
                <dt>风险等级</dt><dd><Badge :tone="toneOf('risk', consult.riskLevel)">{{ labelOf('risk', consult.riskLevel) }}</Badge></dd>
              </dl>
              <div class="disclaimer">{{ consult.disclaimer }}</div>
            </div>
          </section>

          <section class="panel">
            <div class="panel-head"><span class="panel-title">AI 初步输出</span></div>
            <div class="panel-body stack" style="gap: 12px">
              <div>
                <div class="section-title">症状摘要</div>
                <p class="text-2 small" style="line-height: 1.8">{{ consult.symptomSummary || '暂无' }}</p>
              </div>
              <div>
                <div class="section-title">分析</div>
                <p class="text-2 small" style="line-height: 1.8">{{ consult.aiAnalysis || '暂无' }}</p>
              </div>
              <div>
                <div class="section-title">就诊建议</div>
                <p class="text-2 small" style="line-height: 1.8">{{ consult.aiAdvice || '暂无' }}</p>
              </div>
            </div>
            <div class="panel-foot">
              <button class="btn btn-primary" type="button" :disabled="accepting" @click="accept">
                {{ accepting ? '接诊中…' : '接诊并查看完整对话' }}
              </button>
            </div>
          </section>
        </div>

        <div v-if="consult.redFlag" class="notice danger">
          <Icon name="alert" />
          <span>该问诊命中红旗症状，请优先处理并确认患者是否已获得紧急就医指引。</span>
        </div>
      </div>

      <!-- 已接诊 -->
      <template v-else>
        <div class="split">
          <section class="panel">
            <div class="panel-head">
              <span class="panel-title">问诊对话</span>
              <span class="panel-sub">{{ messages.length }} 条</span>
              <div class="spacer"></div>
              <span class="tiny muted">医生回复通过发布病历完成</span>
            </div>
            <div ref="chatScroll" class="chat-scroll" style="height: 470px">
              <div v-for="msg in messages" :key="msg.id" class="msg doctor-view" :class="msg.senderType">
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
                <div class="empty-title">暂无对话内容</div>
                <div class="empty-sub">该问诊的消息记录为空。</div>
              </div>
            </div>
          </section>

          <div class="stack">
            <section class="panel">
              <div class="panel-head"><span class="panel-title">患者与本次问诊</span></div>
              <div class="panel-body">
                <dl class="kv">
                  <dt>患者</dt><dd>{{ patientInfo?.patientName || '—' }}</dd>
                  <dt>年龄 / 性别</dt>
                  <dd>{{ patientInfo?.patientAge ?? '—' }} 岁 / {{ labelOf('gender', patientInfo?.patientGender) }}</dd>
                  <dt>接诊科室</dt><dd>{{ consult.departmentName || '—' }}</dd>
                  <dt>紧急程度</dt><dd>{{ consult.urgency || '—' }}</dd>
                  <dt>接诊时间</dt><dd>{{ consult.acceptedAt ? formatDateTime(consult.acceptedAt) : '—' }}</dd>
                </dl>
              </div>
            </section>

            <section class="panel">
              <div class="panel-head">
                <span class="panel-title">症状槽位</span>
                <div class="spacer"></div>
                <span class="mono small text-2">{{ detail.symptom?.completion ?? 0 }}%</span>
              </div>
              <div class="panel-body">
                <div class="meter" style="margin-bottom: 12px">
                  <span :style="{ width: `${detail.symptom?.completion ?? 0}%` }"></span>
                </div>
                <dl class="kv">
                  <dt>持续时间</dt><dd>{{ detail.symptom?.durationText || '未采集' }}</dd>
                  <dt>严重程度</dt><dd>{{ detail.symptom?.severity ? labelOf('severity', detail.symptom.severity) : '未采集' }}</dd>
                  <dt>体温</dt><dd>{{ detail.symptom?.temperatureC != null ? `${detail.symptom.temperatureC} ℃` : '未采集' }}</dd>
                  <dt>伴随症状</dt><dd>{{ detail.symptom?.accompanyingSymptoms || '未采集' }}</dd>
                  <dt>既往史</dt><dd>{{ detail.symptom?.pastHistory || '未采集' }}</dd>
                  <dt>过敏史</dt><dd>{{ detail.symptom?.allergyHistory || '未采集' }}</dd>
                </dl>
              </div>
            </section>

            <div v-if="consult.redFlag" class="notice danger">
              <Icon name="alert" />
              <span>红旗症状问诊，请优先判断是否需要立即转诊或急诊处理。</span>
            </div>
          </div>
        </div>

        <!-- 辅助诊断 -->
        <section class="panel" style="margin-top: 16px">
          <div class="panel-head">
            <span class="panel-title">AI 辅助诊断</span>
            <span class="panel-sub">DECISION SUPPORT</span>
            <div class="spacer"></div>
            <Badge v-if="diagnosis?.degraded" tone="warn">降级演示</Badge>
            <button class="btn btn-sm" type="button" :disabled="diagnosisLoading" @click="loadDiagnosis">
              <Icon name="refresh" />{{ diagnosisLoading ? '生成中…' : '刷新建议' }}
            </button>
          </div>
          <div v-if="diagnosisLoading && !diagnosis"><LoadingBlock :rows="3" /></div>
          <div v-else-if="!diagnosis" class="panel-body">
            <EmptyState icon="spark" title="尚未生成辅助诊断" sub="点击右上角刷新以生成 AI 建议、相似病例与知识检索结果。" />
          </div>
          <div v-else class="panel-body stack" style="gap: 16px">
            <div>
              <div class="section-title">AI 建议</div>
              <p class="text-2" style="font-size: 13px; line-height: 1.85; white-space: pre-wrap">{{ diagnosis.aiSuggestion }}</p>
            </div>

            <div>
              <div class="section-title">相似病例</div>
              <div v-if="!diagnosis.similarCases?.length" class="muted small">暂无相似病例。</div>
              <div v-else class="grid cols-3">
                <div v-for="caseItem in diagnosis.similarCases" :key="caseItem.id" class="panel flat">
                  <div class="panel-body" style="padding: 13px">
                    <div class="row between">
                      <span class="mono tiny">{{ caseItem.caseNo }}</span>
                      <span class="mono tiny" style="color: var(--mint)">相似度 {{ caseItem.similarityScore?.toFixed?.(1) ?? caseItem.similarityScore }}%</span>
                    </div>
                    <div class="small" style="margin-top: 7px; color: var(--text)">{{ caseItem.chiefComplaint }}</div>
                    <div class="tiny muted" style="margin-top: 4px">
                      {{ caseItem.patientAge }} 岁 · {{ labelOf('gender', caseItem.patientGender) }} · {{ caseItem.keySymptoms }}
                    </div>
                    <div class="badge tone-accent no-dot" style="margin-top: 9px">{{ caseItem.diagnosis }}</div>
                  </div>
                </div>
              </div>
            </div>

            <div>
              <div class="section-title">知识检索</div>
              <div v-if="!diagnosis.knowledge?.length" class="muted small">暂无匹配知识。</div>
              <div v-else class="list" style="border: 1px solid var(--line); border-radius: var(--radius)">
                <RouterLink v-for="item in diagnosis.knowledge" :key="item.id" class="list-item clickable"
                  :to="`/doctor/knowledge/${item.id}`">
                  <div class="item-main">
                    <div class="item-title">{{ item.title }} <Badge tone="success" no-dot>{{ item.categoryName }}</Badge></div>
                    <div class="item-sub">{{ item.summary }}</div>
                  </div>
                  <Icon name="arrow" style="width: 15px; color: var(--mint-dim); margin-top: 5px" />
                </RouterLink>
              </div>
            </div>
            <p class="disclaimer">{{ diagnosis.disclaimer }}</p>
          </div>
        </section>

        <!-- 病历 -->
        <div class="split" style="margin-top: 16px">
          <section class="panel">
            <div class="panel-head">
              <span class="panel-title">病历</span>
              <span class="panel-sub mono" v-if="record">v{{ record.version }}</span>
              <div class="spacer"></div>
              <Badge v-if="record" :tone="toneOf('recordStatus', record.status)">{{ labelOf('recordStatus', record.status) }}</Badge>
              <Badge v-else tone="muted">未创建</Badge>
            </div>
            <div v-if="recordLoading" class="panel-body"><LoadingBlock :rows="5" /></div>
            <div v-else class="panel-body">
              <div v-if="!canEditRecord" class="notice info" style="margin-bottom: 14px">
                <Icon name="lock" />
                <span>{{ record?.status === 'published' || consult.status === 'completed' ? '病历已发布，只能查看。' : '当前状态不可编辑病历。' }}</span>
              </div>
              <div class="stack" style="gap: 13px">
                <div class="field">
                  <label>主诉</label>
                  <textarea v-model="recordForm.chiefComplaint" class="textarea" rows="2" :disabled="!canEditRecord" maxlength="500" />
                </div>
                <div class="field">
                  <label>现病史</label>
                  <textarea v-model="recordForm.presentIllness" class="textarea" rows="4" :disabled="!canEditRecord" maxlength="5000" />
                </div>
                <div class="field">
                  <label>诊断意见</label>
                  <textarea v-model="recordForm.diagnosisOpinion" class="textarea" rows="3" :disabled="!canEditRecord" maxlength="2000" />
                </div>
                <div class="field">
                  <label>医嘱</label>
                  <textarea v-model="recordForm.medicalAdvice" class="textarea" rows="3" :disabled="!canEditRecord" maxlength="2000" />
                </div>
              </div>
              <div v-if="canEditRecord" class="form-actions" style="margin-top: 16px; flex-wrap: wrap">
                <button class="btn" type="button" :disabled="drafting" @click="generateDraft">
                  <Icon name="spark" />{{ drafting ? '生成中…' : 'AI 生成草稿' }}
                </button>
                <button class="btn" type="button" :disabled="saving" @click="save('save')">
                  保存草稿
                </button>
                <button class="btn btn-primary" type="button" :disabled="saving" @click="publishOpen = true">
                  保存并发布
                </button>
              </div>
              <p v-if="record?.publishedAt" class="disclaimer">发布于 {{ formatDateTime(record.publishedAt) }}，患者可在健康档案中查看。</p>
            </div>
          </section>

          <section class="panel">
            <div class="panel-head">
              <span class="panel-title">修改历史</span>
              <div class="spacer"></div>
              <button class="btn btn-icon btn-sm" type="button" title="刷新" @click="loadHistory">
                <Icon name="refresh" style="width: 14px; height: 14px" />
              </button>
            </div>
            <div v-if="historyLoading"><LoadingBlock :rows="3" /></div>
            <div v-else-if="!history.length" class="panel-body">
              <p class="muted small">暂无修改记录。保存或发布病历时会写入历史摘要。</p>
            </div>
            <div v-else class="panel-body">
              <div class="timeline">
                <div v-for="item in history" :key="item.id" class="timeline-item">
                  <div class="timeline-dot"></div>
                  <div>
                    <div class="timeline-content">{{ item.changeSummary }}</div>
                    <div class="timeline-time">{{ item.changedByName }} · {{ formatDateTime(item.createdAt) }}</div>
                  </div>
                </div>
              </div>
            </div>
          </section>
        </div>
      </template>
    </template>

    <ModalDialog v-model="publishOpen" title="保存并发布病历" sub="PUBLISH RECORD" size="narrow">
      <p class="text-2" style="font-size: 13px; line-height: 1.8">
        发布后，病历将对患者可见，问诊状态变为「已完成」，并无法再修改。请确认诊断意见与医嘱已核对。
      </p>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="publishOpen = false">取消</button>
        <button class="btn btn-primary" type="button" :disabled="saving" @click="save('publish')">
          {{ saving ? '发布中…' : '确认发布' }}
        </button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import { doctorApi } from '@/api'
import { toast } from '@/stores/toast'
import { labelOf, toneOf } from '@/utils/labels'
import { formatDateTime, formatTime } from '@/utils/format'

const route = useRoute()
const id = route.params.id

const loading = ref(true)
const detail = ref(null)
const patientInfo = ref(null)
const accepting = ref(false)
const chatScroll = ref(null)

const diagnosis = ref(null)
const diagnosisLoading = ref(false)

const record = ref(null)
const recordLoading = ref(false)
const recordForm = reactive({ chiefComplaint: '', presentIllness: '', diagnosisOpinion: '', medicalAdvice: '' })
const recordVersion = ref(null)
const saving = ref(false)
const drafting = ref(false)
const publishOpen = ref(false)

const history = ref([])
const historyLoading = ref(false)

const consult = computed(() => detail.value?.consultation || null)
const messages = computed(() => detail.value?.messages || [])
const canEditRecord = computed(() => consult.value?.status === 'processing' && record.value?.status !== 'published')

function senderLabel(type) {
  return { patient: '患者', ai: '澄明智能助手', doctor: '医生', system: '系统' }[type] || type
}
function senderInitial(type) {
  return { patient: '患', ai: 'AI', doctor: '医', system: '系' }[type] || '?'
}

function scrollBottom() {
  nextTick(() => {
    if (chatScroll.value) chatScroll.value.scrollTop = chatScroll.value.scrollHeight
  })
}

async function loadPatientInfo() {
  try {
    const [pendingPage, processingList] = await Promise.all([
      doctorApi.pending({ risk: 'all', page: 1, pageSize: 50 }),
      doctorApi.processing(),
    ])
    const found = (pendingPage?.items || []).find((item) => String(item.id) === String(id))
      || (processingList || []).find((item) => String(item.id) === String(id))
    patientInfo.value = found || null
  } catch {
    patientInfo.value = null
  }
}

async function load() {
  loading.value = true
  try {
    detail.value = await doctorApi.consultation(id)
    scrollBottom()
    await loadPatientInfo()
    if (['processing', 'completed', 'closed'].includes(consult.value?.status)) {
      loadRecord()
      loadHistory()
      if (['processing', 'completed'].includes(consult.value.status)) loadDiagnosis()
    }
  } catch (error) {
    toast.error(error.message)
  } finally {
    loading.value = false
  }
}

async function accept() {
  accepting.value = true
  try {
    detail.value = await doctorApi.accept(id)
    toast.success('已接诊，问诊已锁定给你')
    await loadPatientInfo()
    await loadRecord()
    await loadHistory()
    await loadDiagnosis()
    scrollBottom()
  } catch (error) {
    toast.error(error.message)
  } finally {
    accepting.value = false
  }
}

async function loadDiagnosis() {
  if (!['processing', 'completed'].includes(consult.value?.status)) return
  diagnosisLoading.value = true
  try {
    diagnosis.value = await doctorApi.diagnosis(id)
  } catch (error) {
    if (error.status !== 409) toast.error(error.message)
  } finally {
    diagnosisLoading.value = false
  }
}

function fillRecordForm(data) {
  recordForm.chiefComplaint = data?.chiefComplaint || consult.value?.chiefComplaint || ''
  recordForm.presentIllness = data?.presentIllness || ''
  recordForm.diagnosisOpinion = data?.diagnosisOpinion || ''
  recordForm.medicalAdvice = data?.medicalAdvice || ''
}

async function loadRecord() {
  if (!['processing', 'completed'].includes(consult.value?.status)) return
  recordLoading.value = true
  try {
    const data = await doctorApi.getRecord(id)
    record.value = data || null
    recordVersion.value = data?.version ?? null
    fillRecordForm(data)
  } catch (error) {
    toast.error(error.message)
  } finally {
    recordLoading.value = false
  }
}

async function loadHistory() {
  if (!['processing', 'completed'].includes(consult.value?.status)) return
  historyLoading.value = true
  try {
    history.value = (await doctorApi.recordHistory(id)) || []
  } catch {
    history.value = []
  } finally {
    historyLoading.value = false
  }
}

async function generateDraft() {
  drafting.value = true
  try {
    const draft = await doctorApi.draftRecord(id)
    fillRecordForm(draft)
    toast.success('已生成病历草稿，请核对后保存')
    if (draft.degraded) toast.warn('AI 降级，本次使用演示模板')
  } catch (error) {
    toast.error(error.message)
  } finally {
    drafting.value = false
  }
}

function validateRecord() {
  if (recordForm.chiefComplaint.trim().length < 2) return '主诉至少 2 个字符'
  if (recordForm.presentIllness.trim().length < 10) return '现病史至少 10 个字符'
  if (recordForm.diagnosisOpinion.trim().length < 5) return '诊断意见至少 5 个字符'
  if (recordForm.medicalAdvice.trim().length < 5) return '医嘱至少 5 个字符'
  return ''
}

async function save(action) {
  const message = validateRecord()
  if (message) {
    toast.warn(message)
    return
  }
  saving.value = true
  try {
    const payload = {
      chiefComplaint: recordForm.chiefComplaint.trim(),
      presentIllness: recordForm.presentIllness.trim(),
      diagnosisOpinion: recordForm.diagnosisOpinion.trim(),
      medicalAdvice: recordForm.medicalAdvice.trim(),
      action,
    }
    if (recordVersion.value != null) payload.version = recordVersion.value
    record.value = await doctorApi.saveRecord(id, payload)
    recordVersion.value = record.value?.version ?? recordVersion.value
    publishOpen.value = false
    toast.success(action === 'publish' ? '病历已发布，问诊已完成' : '病历草稿已保存')
    await loadHistory()
    if (action === 'publish') {
      detail.value = await doctorApi.consultation(id)
    }
  } catch (error) {
    toast.error(error.message)
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.doctor-view.patient {
  align-self: flex-start;
  flex-direction: row;
}
.doctor-view.patient .msg-bubble {
  background: rgba(20, 40, 46, 0.6);
  border-color: var(--line);
  border-bottom-left-radius: 2px;
  border-bottom-right-radius: 8px;
}
</style>
