<template>
  <div>
    <div class="page-head">
      <div>
        <h1>用户管理</h1>
        <p class="sub">管理患者、医生与管理员账号。医生必须绑定科室；禁用账号会立即撤销其全部会话。</p>
      </div>
      <div class="page-head-actions">
        <button class="btn btn-primary" type="button" @click="openCreate">
          <Icon name="plus" />创建医生 / 管理员
        </button>
      </div>
    </div>

    <div class="panel" style="margin-bottom: 16px">
      <div class="panel-body tight row wrap">
        <select v-model="filters.role" class="select select-sm" style="width: 130px" @change="resetAndLoad">
          <option value="all">全部角色</option>
          <option value="patient">患者</option>
          <option value="doctor">医生</option>
          <option value="admin">管理员</option>
        </select>
        <select v-model="filters.status" class="select select-sm" style="width: 130px" @change="resetAndLoad">
          <option value="">未注销（默认）</option>
          <option value="active">正常</option>
          <option value="disabled">已禁用</option>
          <option value="deleted">已注销</option>
        </select>
        <input v-model.trim="filters.keyword" class="input input-sm" style="width: 230px"
          placeholder="账号 / 显示名 / 手机号" @keydown.enter="resetAndLoad" />
        <button class="btn btn-sm" type="button" @click="resetAndLoad"><Icon name="search" />查询</button>
        <div class="spacer"></div>
        <span class="tiny muted mono">共 {{ total }} 个账号</span>
      </div>
    </div>

    <div class="panel">
      <div v-if="loading"><LoadingBlock :rows="8" /></div>
      <div v-else-if="!items.length">
        <EmptyState icon="users" title="没有匹配的用户" sub="调整角色、状态或关键词后再试。" />
      </div>
      <template v-else>
        <div class="table-wrap">
          <table class="table">
            <thead>
              <tr>
                <th>用户</th><th>角色</th><th>状态</th><th>科室 / 职称</th><th>联系方式</th>
                <th>业务统计</th><th>最近登录</th><th style="text-align: right">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="user in items" :key="user.id">
                <td>
                  <div class="row" style="gap: 9px">
                    <div class="avatar sm">{{ initials(user.displayName) }}</div>
                    <div>
                      <div class="cell-main">{{ user.displayName }}</div>
                      <div class="cell-sub mono">{{ user.username }}</div>
                    </div>
                  </div>
                </td>
                <td><Badge :tone="toneOf('role', user.roleType)">{{ labelOf('role', user.roleType) }}</Badge></td>
                <td><Badge :tone="toneOf('userStatus', user.status)">{{ labelOf('userStatus', user.status) }}</Badge></td>
                <td class="small text-2">
                  {{ user.departmentName || '—' }}
                  <div class="tiny muted" v-if="user.title">{{ user.title }}</div>
                </td>
                <td class="small text-2">
                  {{ user.phone || '—' }}
                  <div class="tiny muted">{{ user.email || '—' }}</div>
                </td>
                <td class="small">
                  <span v-if="user.roleType === 'patient'">问诊 {{ user.consultationCount ?? 0 }}</span>
                  <span v-else-if="user.roleType === 'doctor'">病历 {{ user.medicalRecordCount ?? 0 }}</span>
                  <span v-else class="muted">—</span>
                </td>
                <td class="num small">{{ user.lastLoginAt ? formatDateTime(user.lastLoginAt) : '—' }}</td>
                <td>
                  <div class="actions">
                    <button class="btn btn-sm" type="button" @click="openDetail(user)">详情</button>
                    <button v-if="user.roleType === 'doctor'" class="btn btn-sm" type="button" @click="openDepartment(user)">科室</button>
                    <button v-if="user.status !== 'deleted'" class="btn btn-sm" type="button" @click="openReset(user)">重置密码</button>
                    <button v-if="user.status !== 'deleted'" class="btn btn-sm"
                      :class="user.status === 'active' ? 'btn-danger' : ''" type="button" @click="openStatus(user)">
                      {{ user.status === 'active' ? '禁用' : '启用' }}
                    </button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <Pager :page="page" :page-size="pageSize" :total="total" @update:page="goPage" />
      </template>
    </div>

    <!-- 详情 -->
    <ModalDialog v-model="detailOpen" :title="detail?.displayName || '用户详情'" :sub="detail?.username" size="wide">
      <div v-if="detailLoading"><LoadingBlock :rows="5" /></div>
      <div v-else-if="detail" class="stack" style="gap: 16px">
        <div class="row wrap" style="gap: 8px">
          <Badge :tone="toneOf('role', detail.roleType)">{{ labelOf('role', detail.roleType) }}</Badge>
          <Badge :tone="toneOf('userStatus', detail.status)">{{ labelOf('userStatus', detail.status) }}</Badge>
          <Badge v-if="detail.workStatus" :tone="toneOf('workStatus', detail.workStatus)">{{ labelOf('workStatus', detail.workStatus) }}</Badge>
        </div>
        <dl class="kv wide">
          <dt>用户 ID</dt><dd class="mono">{{ detail.id }}</dd>
          <dt>账号</dt><dd class="mono">{{ detail.username }}</dd>
          <dt>显示名</dt><dd>{{ detail.displayName }}</dd>
          <dt>手机号</dt><dd>{{ detail.phone || '—' }}</dd>
          <dt>邮箱</dt><dd>{{ detail.email || '—' }}</dd>
          <dt>科室</dt><dd>{{ detail.departmentName || '—' }}</dd>
          <dt>职称</dt><dd>{{ detail.title || '—' }}</dd>
          <dt>最近登录</dt><dd>{{ formatDateTime(detail.lastLoginAt) }}</dd>
          <dt>创建时间</dt><dd>{{ formatDateTime(detail.createdAt) }}</dd>
          <dt>患者问诊数</dt><dd>{{ detail.consultationCount ?? 0 }}</dd>
          <dt>发布病历数</dt><dd>{{ detail.medicalRecordCount ?? 0 }}</dd>
        </dl>
        <div class="notice info">
          <Icon name="shield" />
          <span>管理员仅可见账号资料与统计信息，不提供查看完整问诊对话的入口。</span>
        </div>
      </div>
    </ModalDialog>

    <!-- 创建 -->
    <ModalDialog v-model="createOpen" title="创建医生 / 管理员" sub="NEW STAFF ACCOUNT">
      <div class="form-grid">
        <div class="field">
          <label>角色 <span class="req">*</span></label>
          <select v-model="createForm.role" class="select">
            <option value="doctor">医生</option>
            <option value="admin">内容管理员</option>
          </select>
        </div>
        <div class="field">
          <label>账号 <span class="req">*</span></label>
          <input v-model.trim="createForm.username" class="input" placeholder="3-64 位" />
        </div>
        <div class="field">
          <label>初始密码 <span class="req">*</span></label>
          <input v-model="createForm.password" class="input" placeholder="8-64 位，含字母和数字" />
        </div>
        <div class="field">
          <label>姓名 <span class="req">*</span></label>
          <input v-model.trim="createForm.realName" class="input" />
        </div>
        <template v-if="createForm.role === 'doctor'">
          <div class="field">
            <label>科室 <span class="req">*</span></label>
            <select v-model.number="createForm.departmentId" class="select">
              <option :value="0" disabled>请选择科室</option>
              <option v-for="dept in departments" :key="dept.id" :value="dept.id">{{ dept.name }}</option>
            </select>
          </div>
          <div class="field">
            <label>职称 <span class="req">*</span></label>
            <input v-model.trim="createForm.title" class="input" placeholder="例如：住院医师" />
          </div>
        </template>
        <div class="field">
          <label>手机号</label>
          <input v-model.trim="createForm.phone" class="input" maxlength="11" />
        </div>
        <div class="field">
          <label>邮箱</label>
          <input v-model.trim="createForm.email" class="input" type="email" />
        </div>
        <div class="field span-2">
          <label>简介</label>
          <textarea v-model.trim="createForm.introduction" class="textarea" rows="2" maxlength="500" />
        </div>
      </div>
      <p class="hint" style="margin-top: 10px">科室列表由现有医生账号推导；创建医生前请确认至少存在一个已绑定科室的医生。</p>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="createOpen = false">取消</button>
        <button class="btn btn-primary" type="button" :disabled="creating" @click="createStaff">
          {{ creating ? '创建中…' : '创建账号' }}
        </button>
      </template>
    </ModalDialog>

    <!-- 状态 -->
    <ModalDialog v-model="statusOpen" title="变更账号状态" sub="STATUS" size="narrow">
      <p class="text-2" style="font-size: 13px; line-height: 1.8">
        确认将 <strong>{{ statusTarget?.displayName }}</strong>（{{ statusTarget?.username }}）
        {{ statusTarget?.status === 'active' ? '禁用' : '启用' }}？
      </p>
      <div v-if="statusTarget?.status === 'active'" class="notice" style="margin-top: 14px">
        <Icon name="alert" />
        <span>禁用后该账号全部会话立即失效；患者的草稿/进行中/待处理问诊会自动关闭；医生仍有处理中问诊时不能禁用。</span>
      </div>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="statusOpen = false">取消</button>
        <button class="btn" :class="statusTarget?.status === 'active' ? 'btn-danger' : 'btn-primary'"
          type="button" :disabled="statusSaving" @click="changeStatus">
          {{ statusSaving ? '处理中…' : '确认' }}
        </button>
      </template>
    </ModalDialog>

    <!-- 重置密码 -->
    <ModalDialog v-model="resetOpen" title="重置密码" sub="RESET PASSWORD" size="narrow">
      <div v-if="!resetResult">
        <p class="text-2" style="font-size: 13px; line-height: 1.8">
          将为 <strong>{{ resetTarget?.displayName }}</strong> 生成 10 位临时密码，并撤销该账号全部会话。请通过安全渠道转交。
        </p>
      </div>
      <div v-else>
        <p class="text-2 small">临时密码（仅显示一次）：</p>
        <div class="row" style="margin-top: 10px">
          <input class="input mono" :value="resetResult.temporaryPassword" readonly />
          <button class="btn" type="button" @click="copyText(resetResult.temporaryPassword)">
            <Icon name="copy" />复制
          </button>
        </div>
        <p class="hint" style="margin-top: 10px">账号：{{ resetResult.username }}。不要将临时密码写入文档或提交到仓库。</p>
      </div>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="resetOpen = false">{{ resetResult ? '关闭' : '取消' }}</button>
        <button v-if="!resetResult" class="btn btn-primary" type="button" :disabled="resetting" @click="resetPassword">
          {{ resetting ? '生成中…' : '确认重置' }}
        </button>
      </template>
    </ModalDialog>

    <!-- 科室 -->
    <ModalDialog v-model="departmentOpen" title="调整医生科室" sub="DEPARTMENT" size="narrow">
      <p class="text-2 small" style="margin-bottom: 12px">
        当前科室：{{ departmentTarget?.departmentName || '未绑定' }}
      </p>
      <select v-model.number="departmentValue" class="select">
        <option :value="0" disabled>请选择科室</option>
        <option v-for="dept in departments" :key="dept.id" :value="dept.id">{{ dept.name }}</option>
      </select>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="departmentOpen = false">取消</button>
        <button class="btn btn-primary" type="button" :disabled="departmentSaving || !departmentValue" @click="changeDepartment">
          {{ departmentSaving ? '保存中…' : '保存' }}
        </button>
      </template>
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
import { formatDateTime, initials } from '@/utils/format'

const filters = reactive({ role: 'all', status: '', keyword: '' })
const items = ref([])
const page = ref(1)
const pageSize = 20
const total = ref(0)
const loading = ref(true)
const departments = ref([])

async function loadDepartments() {
  try {
    const data = await adminApi.users({ role: 'doctor', page: 1, pageSize: 100 })
    const map = new Map()
    ;(data?.items || []).forEach((user) => {
      if (user.departmentId && !map.has(user.departmentId)) map.set(user.departmentId, user.departmentName)
    })
    departments.value = [...map.entries()].map(([id, name]) => ({ id, name }))
  } catch {
    departments.value = []
  }
}

async function load() {
  loading.value = true
  try {
    const data = await adminApi.users({
      role: filters.role,
      status: filters.status || undefined,
      keyword: filters.keyword || undefined,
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

function goPage(next) {
  page.value = next
  load()
}

// 详情
const detailOpen = ref(false)
const detailLoading = ref(false)
const detail = ref(null)

async function openDetail(user) {
  detail.value = user
  detailOpen.value = true
  detailLoading.value = true
  try {
    detail.value = await adminApi.user(user.id)
  } catch (error) {
    toast.error(error.message)
  } finally {
    detailLoading.value = false
  }
}

// 创建
const createOpen = ref(false)
const creating = ref(false)
const createForm = reactive({
  role: 'doctor', username: '', password: '', realName: '',
  departmentId: 0, title: '', introduction: '', phone: '', email: '',
})

function openCreate() {
  Object.assign(createForm, {
    role: 'doctor', username: '', password: '', realName: '',
    departmentId: departments.value[0]?.id || 0, title: '', introduction: '', phone: '', email: '',
  })
  createOpen.value = true
}

async function createStaff() {
  if (createForm.username.length < 3 || createForm.password.length < 8 || createForm.realName.length < 2) {
    toast.warn('请检查账号、密码与姓名格式')
    return
  }
  if (createForm.role === 'doctor' && (!createForm.departmentId || createForm.title.length < 2)) {
    toast.warn('医生账号必须选择科室并填写职称')
    return
  }
  creating.value = true
  try {
    const payload = {
      role: createForm.role,
      username: createForm.username,
      password: createForm.password,
      realName: createForm.realName,
      introduction: createForm.introduction || undefined,
      phone: createForm.phone || undefined,
      email: createForm.email || undefined,
    }
    if (createForm.role === 'doctor') {
      payload.departmentId = createForm.departmentId
      payload.title = createForm.title
    }
    await adminApi.createStaff(payload)
    createOpen.value = false
    toast.success('账号已创建')
    await load()
    await loadDepartments()
  } catch (error) {
    toast.error(error.message)
  } finally {
    creating.value = false
  }
}

// 状态
const statusOpen = ref(false)
const statusTarget = ref(null)
const statusSaving = ref(false)

function openStatus(user) {
  statusTarget.value = user
  statusOpen.value = true
}

async function changeStatus() {
  if (!statusTarget.value) return
  const next = statusTarget.value.status === 'active' ? 'disabled' : 'active'
  statusSaving.value = true
  try {
    await adminApi.updateUserStatus(statusTarget.value.id, { status: next })
    statusOpen.value = false
    toast.success(next === 'active' ? '账号已启用' : '账号已禁用')
    await load()
    if (detail.value?.id === statusTarget.value.id) await openDetail(statusTarget.value)
  } catch (error) {
    toast.error(error.message)
  } finally {
    statusSaving.value = false
  }
}

// 重置密码
const resetOpen = ref(false)
const resetTarget = ref(null)
const resetting = ref(false)
const resetResult = ref(null)

function openReset(user) {
  resetTarget.value = user
  resetResult.value = null
  resetOpen.value = true
}

async function resetPassword() {
  if (!resetTarget.value) return
  resetting.value = true
  try {
    resetResult.value = await adminApi.resetUserPassword(resetTarget.value.id)
    toast.success('临时密码已生成')
  } catch (error) {
    toast.error(error.message)
  } finally {
    resetting.value = false
  }
}

async function copyText(text) {
  try {
    await navigator.clipboard.writeText(text)
    toast.success('已复制到剪贴板')
  } catch {
    toast.warn('复制失败，请手动选择文本')
  }
}

// 科室
const departmentOpen = ref(false)
const departmentTarget = ref(null)
const departmentValue = ref(0)
const departmentSaving = ref(false)

function openDepartment(user) {
  departmentTarget.value = user
  departmentValue.value = user.departmentId || 0
  departmentOpen.value = true
}

async function changeDepartment() {
  if (!departmentTarget.value || !departmentValue.value) return
  departmentSaving.value = true
  try {
    await adminApi.updateUserDepartment(departmentTarget.value.id, { departmentId: departmentValue.value })
    departmentOpen.value = false
    toast.success('科室已调整')
    await load()
  } catch (error) {
    toast.error(error.message)
  } finally {
    departmentSaving.value = false
  }
}

onMounted(async () => {
  await loadDepartments()
  await load()
})
</script>
