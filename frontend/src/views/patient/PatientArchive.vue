<template>
  <div>
    <div class="page-head">
      <div>
        <h1>健康档案</h1>
        <p class="sub">管理健康指标、查看趋势、阅读检查报告与医生发布的病历。所有数据来自平台业务库。</p>
      </div>
      <div class="page-head-actions">
        <button class="btn btn-primary" type="button" @click="openAdd">
          <Icon name="plus" />记录指标
        </button>
      </div>
    </div>

    <div class="tabs">
      <button v-for="item in tabs" :key="item.value" class="tab" :class="{ active: tab === item.value }"
        type="button" @click="switchTab(item.value)">
        {{ item.label }}
        <span class="mono tiny" v-if="item.count != null"> {{ item.count }}</span>
      </button>
    </div>

    <!-- 健康指标 -->
    <div v-if="tab === 'records'">
      <div class="panel" style="margin-bottom: 16px">
        <div class="panel-body tight row wrap">
          <span class="muted small" style="margin-right: 4px">指标类型</span>
          <button v-for="option in metricOptions" :key="option.value" class="chip"
            :class="{ active: metricFilter === option.value }" type="button" @click="filterMetric(option.value)">
            {{ option.label }}
          </button>
          <div class="spacer"></div>
          <button class="btn btn-sm" type="button" :disabled="recordsLoading" @click="loadRecords">
            <Icon name="refresh" />刷新
          </button>
        </div>
      </div>

      <div class="panel">
        <div v-if="recordsLoading"><LoadingBlock :rows="6" /></div>
        <div v-else-if="!records.length">
          <EmptyState icon="activity" title="暂无健康指标" sub="记录血压、血糖、体重、体温或心率，系统会标记异常值并生成趋势。">
            <button class="btn btn-primary btn-sm" type="button" @click="openAdd">记录第一条</button>
          </EmptyState>
        </div>
        <template v-else>
          <div class="table-wrap">
            <table class="table">
              <thead>
                <tr>
                  <th>指标</th><th>数值</th><th>测量时间</th><th>状态</th><th>备注</th>
                  <th style="text-align: right">操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in records" :key="item.id">
                  <td class="cell-main">{{ labelOf('metricType', item.metricType) }}</td>
                  <td class="num">{{ formatValue(item) }} <span class="tiny muted">{{ item.unit }}</span></td>
                  <td class="num small">{{ formatDateTime(item.measuredAt) }}</td>
                  <td>
                    <Badge :tone="item.abnormal ? 'danger' : 'success'">{{ item.abnormal ? '异常' : '正常' }}</Badge>
                  </td>
                  <td class="small muted">{{ item.note || '—' }}</td>
                  <td>
                    <div class="actions">
                      <button class="btn btn-sm btn-danger" type="button" @click="askDelete(item)">删除</button>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <Pager :page="recordPage" :page-size="recordPageSize" :total="recordTotal" @update:page="goRecordPage" />
        </template>
      </div>
    </div>

    <!-- 趋势 -->
    <div v-else-if="tab === 'trends'">
      <div class="panel" style="margin-bottom: 16px">
        <div class="panel-body tight row wrap">
          <span class="muted small" style="margin-right: 4px">指标</span>
          <select v-model="trendMetric" class="select select-sm" style="width: 150px" @change="loadTrends">
            <option v-for="option in metricOptions.filter((o) => o.value !== 'all')" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
          <span class="muted small" style="margin-left: 10px">范围</span>
          <select v-model.number="trendDays" class="select select-sm" style="width: 110px" @change="loadTrends">
            <option :value="7">近 7 天</option>
            <option :value="30">近 30 天</option>
            <option :value="90">近 90 天</option>
            <option :value="365">近 1 年</option>
          </select>
          <div class="spacer"></div>
          <span class="tiny muted">{{ trendPoints.length }} 个数据点</span>
        </div>
      </div>

      <div class="panel">
        <div class="panel-head">
          <span class="panel-title">{{ labelOf('metricType', trendMetric) }}趋势</span>
          <span class="panel-sub">TREND</span>
        </div>
        <div v-if="trendLoading" style="padding: 18px">
          <div class="skeleton" style="height: 220px"></div>
        </div>
        <div v-else-if="!trendPoints.length" class="panel-body">
          <EmptyState icon="activity" title="该范围内暂无数据" sub="换一个指标或扩大时间范围后再试。" />
        </div>
        <div v-else class="panel-body">
          <TrendChart :data="trendSeriesData" :series="trendSeries" :aria-label="`${labelOf('metricType', trendMetric)}趋势`" />
          <div class="table-wrap" style="margin-top: 18px">
            <table class="table">
              <thead><tr><th>时间</th><th>主数值</th><th v-if="trendMetric === 'blood_pressure'">次数值</th><th>状态</th></tr></thead>
              <tbody>
                <tr v-for="point in [...trendPoints].reverse()" :key="point.measuredAt">
                  <td class="num small">{{ formatDateTime(point.measuredAt) }}</td>
                  <td class="num">{{ point.valueNumeric }} <span class="tiny muted">{{ metricUnits[trendMetric] }}</span></td>
                  <td v-if="trendMetric === 'blood_pressure'" class="num">{{ point.valueSecondary ?? '—' }}</td>
                  <td><Badge :tone="point.abnormal ? 'danger' : 'success'">{{ point.abnormal ? '异常' : '正常' }}</Badge></td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>

    <!-- 检查报告 -->
    <div v-else-if="tab === 'reports'">
      <div v-if="reportsLoading" class="panel"><LoadingBlock :rows="4" /></div>
      <div v-else-if="!reports.length" class="panel">
        <EmptyState icon="document" title="暂无检查报告" sub="当前版本只展示演示报告元数据，不提供文件上传与下载。" />
      </div>
      <div v-else class="grid cols-2">
        <button v-for="report in reports" :key="report.id" class="panel" type="button"
          style="text-align: left; cursor: pointer" @click="openReport(report)">
          <div class="panel-body">
            <div class="row between" style="align-items: flex-start">
              <div>
                <div class="panel-title">{{ report.reportType }}</div>
                <div class="tiny muted" style="margin-top: 3px">{{ report.hospital }} · {{ report.reportDate }}</div>
              </div>
              <Badge :tone="toneOf('reportStatus', report.status)">{{ labelOf('reportStatus', report.status) }}</Badge>
            </div>
            <p class="text-2 small" style="margin-top: 12px; line-height: 1.7; min-height: 40px">
              {{ report.interpretation || '尚未生成解读结果，可在健康咨询中选择「报告解读」。' }}
            </p>
            <div class="row between" style="margin-top: 12px">
              <span class="tiny muted">{{ report.originalName || '演示报告' }} · {{ formatFileSize(report.fileSize) }}</span>
              <span class="link small">查看详情</span>
            </div>
          </div>
        </button>
      </div>
    </div>

    <!-- 病历 -->
    <div v-else-if="tab === 'medical'">
      <div v-if="medicalLoading" class="panel"><LoadingBlock :rows="4" /></div>
      <div v-else-if="!medicalRecords.length" class="panel">
        <EmptyState icon="document" title="暂无已发布病历" sub="医生完成问诊并发布病历后会显示在这里。" />
      </div>
      <div v-else class="stack">
        <button v-for="record in medicalRecords" :key="record.id" class="panel" type="button"
          style="text-align: left; cursor: pointer" @click="openMedicalRecord(record)">
          <div class="panel-body">
            <div class="row between" style="align-items: flex-start; flex-wrap: wrap; gap: 10px">
              <div>
                <div class="row" style="gap: 8px">
                  <span class="panel-title">{{ record.chiefComplaint }}</span>
                  <Badge tone="success" no-dot>已发布</Badge>
                </div>
                <div class="tiny muted" style="margin-top: 4px">
                  {{ record.doctorName }} · {{ record.departmentName }} · 发布于 {{ formatDateTime(record.publishedAt) }}
                </div>
              </div>
              <span class="link small">查看病历</span>
            </div>
            <div class="grid cols-2" style="margin-top: 14px; gap: 14px">
              <div>
                <div class="section-title">诊断意见</div>
                <p class="text-2 small">{{ record.diagnosisOpinion }}</p>
              </div>
              <div>
                <div class="section-title">医嘱</div>
                <p class="text-2 small">{{ record.medicalAdvice }}</p>
              </div>
            </div>
          </div>
        </button>
      </div>
    </div>

    <!-- 新增指标 -->
    <ModalDialog v-model="addOpen" title="记录健康指标" sub="NEW MEASUREMENT" size="narrow">
      <div class="field" style="margin-bottom: 13px">
        <label>指标类型 <span class="req">*</span></label>
        <select v-model="form.metricType" class="select" @change="onMetricChange">
          <option v-for="option in metricOptions.filter((o) => o.value !== 'all')" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
      </div>
      <div class="form-grid">
        <div class="field">
          <label>{{ form.metricType === 'blood_pressure' ? '收缩压' : '数值' }} <span class="req">*</span></label>
          <input v-model.number="form.valueNumeric" class="input" type="number" step="0.1" :placeholder="rangeHint" />
        </div>
        <div v-if="form.metricType === 'blood_pressure'" class="field">
          <label>舒张压 <span class="req">*</span></label>
          <input v-model.number="form.valueSecondary" class="input" type="number" step="0.1" placeholder="30-200" />
        </div>
        <div v-else class="field">
          <label>单位</label>
          <input class="input" :value="metricUnits[form.metricType] || '—'" disabled />
        </div>
        <div class="field">
          <label>测量时间</label>
          <input v-model="form.measuredAt" class="input" type="datetime-local" />
        </div>
        <div class="field">
          <label>备注</label>
          <input v-model.trim="form.note" class="input" maxlength="255" placeholder="选填" />
        </div>
      </div>
      <p class="hint" style="margin-top: 10px">异常值判定：血压 ≥140/90 或 &lt;90/60；血糖 &lt;3.9 或 &gt;7.8；体温 &lt;36.0 或 &gt;37.3；心率 &lt;60 或 &gt;100。</p>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="addOpen = false">取消</button>
        <button class="btn btn-primary" type="button" :disabled="saving" @click="addRecord">
          {{ saving ? '保存中…' : '保存记录' }}
        </button>
      </template>
    </ModalDialog>

    <!-- 删除确认 -->
    <ModalDialog v-model="deleteOpen" title="删除健康指标" sub="DELETE" size="narrow">
      <p class="text-2" style="font-size: 13px">
        确认删除 {{ recordToDelete ? labelOf('metricType', recordToDelete.metricType) : '' }} 记录（{{ recordToDelete ? formatValue(recordToDelete) : '' }}）？删除后不可恢复。
      </p>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="deleteOpen = false">取消</button>
        <button class="btn btn-danger" type="button" :disabled="deleting" @click="deleteRecord">
          {{ deleting ? '删除中…' : '确认删除' }}
        </button>
      </template>
    </ModalDialog>

    <!-- 报告详情 -->
    <ModalDialog v-model="reportOpen" :title="reportDetail?.reportType || '检查报告'" :sub="reportDetail?.hospital || ''">
      <div v-if="reportLoading"><LoadingBlock :rows="4" /></div>
      <div v-else-if="reportDetail" class="stack" style="gap: 14px">
        <dl class="kv">
          <dt>报告日期</dt><dd>{{ reportDetail.reportDate }}</dd>
          <dt>状态</dt><dd><Badge :tone="toneOf('reportStatus', reportDetail.status)">{{ labelOf('reportStatus', reportDetail.status) }}</Badge></dd>
          <dt>文件名</dt><dd>{{ reportDetail.originalName || '—' }}</dd>
          <dt>文件大小</dt><dd>{{ formatFileSize(reportDetail.fileSize) }}</dd>
          <dt>解读时间</dt><dd>{{ reportDetail.interpretedAt ? formatDateTime(reportDetail.interpretedAt) : '—' }}</dd>
        </dl>
        <div>
          <div class="section-title">AI 解读</div>
          <p class="text-2" style="font-size: 13px; line-height: 1.8; white-space: pre-wrap">{{ reportDetail.interpretation || '暂无解读结果' }}</p>
        </div>
        <div class="notice info"><Icon name="info" /><span>解读结果不构成诊断；当前版本不提供报告文件下载。</span></div>
      </div>
    </ModalDialog>

    <!-- 病历详情 -->
    <ModalDialog v-model="medicalOpen" :title="medicalDetail?.chiefComplaint || '病历'" sub="MEDICAL RECORD" size="wide">
      <div v-if="medicalDetail" class="stack" style="gap: 16px">
        <div class="row wrap" style="gap: 8px">
          <Badge tone="success" no-dot>已发布</Badge>
          <span class="tiny muted">{{ medicalDetail.doctorName }} · {{ medicalDetail.departmentName }} · {{ formatDateTime(medicalDetail.publishedAt) }}</span>
        </div>
        <div>
          <div class="section-title">主诉</div>
          <p class="text-2" style="font-size: 13px">{{ medicalDetail.chiefComplaint }}</p>
        </div>
        <div>
          <div class="section-title">现病史</div>
          <p class="text-2" style="font-size: 13px; line-height: 1.8; white-space: pre-wrap">{{ medicalDetail.presentIllness }}</p>
        </div>
        <div>
          <div class="section-title">诊断意见</div>
          <p class="text-2" style="font-size: 13px; line-height: 1.8; white-space: pre-wrap">{{ medicalDetail.diagnosisOpinion }}</p>
        </div>
        <div>
          <div class="section-title">医嘱</div>
          <p class="text-2" style="font-size: 13px; line-height: 1.8; white-space: pre-wrap">{{ medicalDetail.medicalAdvice }}</p>
        </div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import Pager from '@/components/Pager.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import TrendChart from '@/components/TrendChart.vue'
import { patientApi } from '@/api'
import { toast } from '@/stores/toast'
import { labelOf, toneOf, metricUnits } from '@/utils/labels'
import { formatDateTime, formatFileSize, todayInput } from '@/utils/format'

const metricOptions = [
  { value: 'all', label: '全部' },
  { value: 'blood_pressure', label: '血压' },
  { value: 'blood_glucose', label: '血糖' },
  { value: 'weight', label: '体重' },
  { value: 'temperature', label: '体温' },
  { value: 'heart_rate', label: '心率' },
  { value: 'other', label: '其他' },
]

const tabs = computed(() => [
  { value: 'records', label: '健康指标', count: recordTotal.value },
  { value: 'trends', label: '趋势' },
  { value: 'reports', label: '检查报告', count: reports.value.length },
  { value: 'medical', label: '病历', count: medicalRecords.value.length },
])

const tab = ref('records')

// ---------- 指标 ----------
const records = ref([])
const recordPage = ref(1)
const recordPageSize = 20
const recordTotal = ref(0)
const metricFilter = ref('all')
const recordsLoading = ref(true)

const addOpen = ref(false)
const saving = ref(false)
const form = reactive({
  metricType: 'blood_pressure',
  valueNumeric: '',
  valueSecondary: '',
  measuredAt: todayInput(),
  note: '',
})

const deleteOpen = ref(false)
const deleting = ref(false)
const recordToDelete = ref(null)

const rangeHint = computed(() => {
  const hints = {
    blood_pressure: '50-300',
    blood_glucose: '1-40',
    weight: '2-400',
    temperature: '30-45',
    heart_rate: '20-250',
    other: '≥0',
  }
  return hints[form.metricType] || ''
})

function formatValue(item) {
  if (item.metricType === 'blood_pressure') return `${item.valueNumeric}/${item.valueSecondary ?? '—'}`
  return String(item.valueNumeric)
}

async function loadRecords() {
  recordsLoading.value = true
  try {
    const data = await patientApi.listHealthRecords({
      metricType: metricFilter.value,
      page: recordPage.value,
      pageSize: recordPageSize,
    })
    records.value = data?.items || []
    recordTotal.value = data?.total || 0
  } catch (error) {
    toast.error(error.message)
  } finally {
    recordsLoading.value = false
  }
}

function filterMetric(value) {
  metricFilter.value = value
  recordPage.value = 1
  loadRecords()
}

function goRecordPage(next) {
  recordPage.value = next
  loadRecords()
}

function openAdd() {
  Object.assign(form, {
    metricType: 'blood_pressure',
    valueNumeric: '',
    valueSecondary: '',
    measuredAt: todayInput(),
    note: '',
  })
  addOpen.value = true
}

function onMetricChange() {
  if (form.metricType !== 'blood_pressure') form.valueSecondary = ''
}

async function addRecord() {
  if (form.valueNumeric === '' || form.valueNumeric === null) {
    toast.warn('请输入测量数值')
    return
  }
  if (form.metricType === 'blood_pressure' && (form.valueSecondary === '' || form.valueSecondary === null)) {
    toast.warn('血压记录需要填写舒张压')
    return
  }
  saving.value = true
  try {
    const payload = {
      metricType: form.metricType,
      valueNumeric: Number(form.valueNumeric),
      unit: metricUnits[form.metricType] || undefined,
      measuredAt: form.measuredAt || undefined,
      note: form.note || undefined,
    }
    if (form.metricType === 'blood_pressure') payload.valueSecondary = Number(form.valueSecondary)
    await patientApi.addHealthRecord(payload)
    addOpen.value = false
    toast.success('健康指标已保存')
    recordPage.value = 1
    await loadRecords()
    if (tab.value === 'trends') await loadTrends()
  } catch (error) {
    toast.error(error.message)
  } finally {
    saving.value = false
  }
}

function askDelete(item) {
  recordToDelete.value = item
  deleteOpen.value = true
}

async function deleteRecord() {
  if (!recordToDelete.value) return
  deleting.value = true
  try {
    await patientApi.deleteHealthRecord(recordToDelete.value.id)
    deleteOpen.value = false
    toast.success('记录已删除')
    await loadRecords()
    if (tab.value === 'trends') await loadTrends()
  } catch (error) {
    toast.error(error.message)
  } finally {
    deleting.value = false
  }
}

// ---------- 趋势 ----------
const trendMetric = ref('blood_pressure')
const trendDays = ref(30)
const trendPoints = ref([])
const trendLoading = ref(false)

const trendSeries = computed(() => {
  if (trendMetric.value === 'blood_pressure') {
    return [
      { key: 'value', label: '收缩压', color: '#6fe3c4' },
      { key: 'secondary', label: '舒张压', color: '#78a9ff' },
    ]
  }
  return [{ key: 'value', label: labelOf('metricType', trendMetric.value), color: '#6fe3c4' }]
})

const trendSeriesData = computed(() =>
  trendPoints.value.map((point) => ({
    date: formatDateTime(point.measuredAt).slice(5, 10),
    value: Number(point.valueNumeric) || 0,
    secondary: Number(point.valueSecondary) || 0,
  })),
)

async function loadTrends() {
  trendLoading.value = true
  try {
    trendPoints.value = (await patientApi.healthTrends({ metricType: trendMetric.value, days: trendDays.value })) || []
  } catch (error) {
    toast.error(error.message)
    trendPoints.value = []
  } finally {
    trendLoading.value = false
  }
}

// ---------- 报告 ----------
const reports = ref([])
const reportsLoading = ref(true)
const reportOpen = ref(false)
const reportLoading = ref(false)
const reportDetail = ref(null)

async function loadReports() {
  reportsLoading.value = true
  try {
    reports.value = (await patientApi.listReports()) || []
  } catch (error) {
    toast.error(error.message)
  } finally {
    reportsLoading.value = false
  }
}

async function openReport(report) {
  reportDetail.value = report
  reportOpen.value = true
  reportLoading.value = true
  try {
    reportDetail.value = await patientApi.getReport(report.id)
  } catch (error) {
    toast.error(error.message)
  } finally {
    reportLoading.value = false
  }
}

// ---------- 病历 ----------
const medicalRecords = ref([])
const medicalLoading = ref(true)
const medicalOpen = ref(false)
const medicalDetail = ref(null)

async function loadMedicalRecords() {
  medicalLoading.value = true
  try {
    medicalRecords.value = (await patientApi.listMedicalRecords()) || []
  } catch (error) {
    toast.error(error.message)
  } finally {
    medicalLoading.value = false
  }
}

async function openMedicalRecord(record) {
  medicalDetail.value = record
  medicalOpen.value = true
  try {
    medicalDetail.value = await patientApi.getMedicalRecord(record.id)
  } catch (error) {
    toast.error(error.message)
  }
}

function switchTab(value) {
  tab.value = value
  if (value === 'records') loadRecords()
  if (value === 'trends') loadTrends()
  if (value === 'reports') loadReports()
  if (value === 'medical') loadMedicalRecords()
}

onMounted(() => {
  loadRecords()
  loadReports()
  loadMedicalRecords()
})
</script>
