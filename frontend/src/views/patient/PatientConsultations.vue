<template>
  <div>
    <div class="page-head">
      <div>
        <h1>智能问诊</h1>
        <p class="sub">描述症状后，AI 会进行多轮追问并在满足条件时生成结构化分析；确认后可提交医生复核。</p>
      </div>
      <div class="page-head-actions">
        <button class="btn btn-primary" type="button" @click="openCreate">
          <Icon name="plus" />发起问诊
        </button>
      </div>
    </div>

    <div class="panel" style="margin-bottom: 16px">
      <div class="panel-body tight row wrap">
        <span class="muted small" style="margin-right: 4px">状态筛选</span>
        <button v-for="option in statusOptions" :key="option.value" class="chip"
          :class="{ active: status === option.value }" type="button" @click="changeStatus(option.value)">
          {{ option.label }}
        </button>
        <div class="spacer"></div>
        <button class="btn btn-sm" type="button" :disabled="loading" @click="load">
          <Icon name="refresh" />刷新
        </button>
      </div>
    </div>

    <div class="panel">
      <div v-if="loading">
        <LoadingBlock :rows="6" />
      </div>
      <div v-else-if="!items.length">
        <EmptyState icon="chat" title="没有符合条件的问诊" sub="换一个状态筛选，或发起一次新的问诊。">
          <button class="btn btn-primary btn-sm" type="button" @click="openCreate">发起问诊</button>
        </EmptyState>
      </div>
      <template v-else>
        <div class="table-wrap">
          <table class="table">
            <thead>
              <tr>
                <th>主诉 / 单号</th>
                <th>状态</th>
                <th>风险</th>
                <th>科室</th>
                <th>创建时间</th>
                <th style="text-align: right">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in items" :key="item.id">
                <td>
                  <div class="cell-main">{{ item.chiefComplaint }}</div>
                  <div class="cell-sub mono">{{ item.consultationNo }}</div>
                </td>
                <td>
                  <Badge :tone="toneOf('consultationStatus', item.status)">
                    {{ labelOf('consultationStatus', item.status) }}
                  </Badge>
                  <Badge v-if="item.redFlag" tone="danger" style="margin-left: 4px">红旗</Badge>
                </td>
                <td><Badge :tone="toneOf('risk', item.riskLevel)">{{ labelOf('risk', item.riskLevel) }}</Badge></td>
                <td class="text-2 small">{{ item.departmentName || item.suggestedDepartmentName || '—' }}</td>
                <td class="num small">{{ formatDateTime(item.createdAt) }}</td>
                <td>
                  <div class="actions">
                    <RouterLink class="btn btn-sm" :to="`/patient/consultations/${item.id}`">
                      查看
                    </RouterLink>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <Pager :page="page" :page-size="pageSize" :total="total" @update:page="goPage" />
      </template>
    </div>

    <ModalDialog v-model="createOpen" title="发起新问诊" sub="NEW CONSULTATION" size="narrow">
      <form @submit.prevent="createConsultation">
        <div class="field">
          <label for="chiefComplaint">主诉 <span class="req">*</span></label>
          <textarea id="chiefComplaint" v-model.trim="chiefComplaint" class="textarea"
            placeholder="例如：咳嗽三天，伴咽痛，夜间加重" maxlength="255" required />
          <div class="hint">2-255 个字符。创建后 AI 会发送首条问候，你可以继续补充症状。</div>
        </div>
        <div class="notice info" style="margin-top: 14px">
          <Icon name="shield" />
          <span>提交医生复核即视为授权接诊医生查看本单对话及本次问诊相关的健康基础信息。</span>
        </div>
      </form>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="createOpen = false">取消</button>
        <button class="btn btn-primary" type="button" :disabled="creating || chiefComplaint.length < 2" @click="createConsultation">
          {{ creating ? '创建中…' : '创建问诊' }}
        </button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import Pager from '@/components/Pager.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import { patientApi } from '@/api'
import { toast } from '@/stores/toast'
import { labelOf, toneOf } from '@/utils/labels'
import { formatDateTime } from '@/utils/format'

const router = useRouter()

const statusOptions = [
  { value: 'all', label: '全部' },
  { value: 'draft', label: '草稿' },
  { value: 'in_progress', label: '进行中' },
  { value: 'pending', label: '待处理' },
  { value: 'processing', label: '处理中' },
  { value: 'completed', label: '已完成' },
  { value: 'closed', label: '已关闭' },
]

const status = ref('all')
const items = ref([])
const page = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(true)

const createOpen = ref(false)
const chiefComplaint = ref('')
const creating = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await patientApi.listConsultations({
      status: status.value,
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

function changeStatus(value) {
  status.value = value
  page.value = 1
  load()
}

function goPage(next) {
  page.value = next
  load()
}

function openCreate() {
  chiefComplaint.value = ''
  createOpen.value = true
}

async function createConsultation() {
  if (chiefComplaint.value.length < 2) {
    toast.warn('主诉至少 2 个字符')
    return
  }
  creating.value = true
  try {
    const detail = await patientApi.createConsultation({ chiefComplaint: chiefComplaint.value })
    createOpen.value = false
    toast.success('问诊已创建，可以开始描述症状')
    router.push(`/patient/consultations/${detail.consultation.id}`)
  } catch (error) {
    toast.error(error.message)
  } finally {
    creating.value = false
  }
}

onMounted(load)
</script>
