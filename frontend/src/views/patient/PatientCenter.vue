<template>
  <div>
    <div class="page-head">
      <div>
        <h1>个人中心</h1>
        <p class="sub">管理收藏、通知、个人资料与账号安全。演示账号的注销只会脱敏本地演示数据。</p>
      </div>
      <div class="page-head-actions">
        <span class="badge no-dot tone-info">{{ auth.user?.username }}</span>
        <Badge :tone="toneOf('userStatus', auth.user?.status)">{{ labelOf('userStatus', auth.user?.status) }}</Badge>
      </div>
    </div>

    <div class="grid cols-5" style="margin-bottom: 18px">
      <StatCard label="累计问诊" :value="summary.consultations" icon="chat" />
      <StatCard label="健康指标" :value="summary.healthRecords" icon="activity" tone="info" />
      <StatCard label="检查报告" :value="summary.reports" icon="document" tone="violet" />
      <StatCard label="我的收藏" :value="summary.favorites" icon="star" tone="warn" />
      <StatCard label="未读通知" :value="summary.unreadNotifications" icon="bell" :tone="summary.unreadNotifications ? 'danger' : ''" />
    </div>

    <div class="tabs">
      <button v-for="item in tabs" :key="item.value" class="tab" :class="{ active: tab === item.value }"
        type="button" @click="switchTab(item.value)">{{ item.label }}</button>
    </div>

    <!-- 收藏 -->
    <section v-if="tab === 'favorites'" class="panel">
      <div class="panel-body tight row wrap">
        <span class="muted small" style="margin-right: 4px">类型</span>
        <button v-for="option in favoriteTypes" :key="option.value" class="chip"
          :class="{ active: favoriteFilter === option.value }" type="button" @click="filterFavorites(option.value)">
          {{ option.label }}
        </button>
        <div class="spacer"></div>
        <button class="btn btn-sm" type="button" @click="loadFavorites"><Icon name="refresh" />刷新</button>
      </div>
      <div v-if="favoritesLoading"><LoadingBlock :rows="4" /></div>
      <div v-else-if="!favorites.length">
        <EmptyState icon="star" title="暂无收藏" sub="在知识库或病历详情中收藏内容，方便以后快速查看。" />
      </div>
      <div v-else class="list">
        <div v-for="item in favorites" :key="item.id" class="list-item">
          <div class="item-main">
            <div class="item-title">
              <Badge tone="info" no-dot>{{ labelOf('favoriteType', item.targetType) }}</Badge>
              <RouterLink v-if="item.targetType === 'knowledge' && item.available"
                class="link" :to="`/patient/knowledge/${item.targetId}`">{{ item.title }}</RouterLink>
              <RouterLink v-else-if="item.targetType === 'health_consultation' && item.available"
                class="link" to="/patient/health-consult">{{ item.title }}</RouterLink>
              <RouterLink v-else-if="item.targetType === 'medical_record' && item.available"
                class="link" to="/patient/archive">{{ item.title }}</RouterLink>
              <span v-else>{{ item.title }}</span>
              <Badge v-if="!item.available" tone="muted">内容已下架</Badge>
            </div>
            <div class="item-sub">{{ item.subtitle }}</div>
          </div>
          <div class="item-side">
            <div class="tiny">{{ formatRelative(item.createdAt) }}</div>
            <button class="link-btn" type="button" style="margin-top: 4px; color: #f5a29a" @click="removeFavorite(item)">
              取消收藏
            </button>
          </div>
        </div>
      </div>
    </section>

    <!-- 通知 -->
    <section v-else-if="tab === 'notifications'" class="panel">
      <div class="panel-body tight row wrap">
        <label class="checkbox-row">
          <input v-model="unreadOnly" type="checkbox" @change="reloadNotifications" />
          只看未读
        </label>
        <div class="spacer"></div>
        <button class="btn btn-sm" type="button" :disabled="!summary.unreadNotifications" @click="markAllRead">
          <Icon name="check" />全部标为已读
        </button>
      </div>
      <div v-if="notificationsLoading"><LoadingBlock :rows="4" /></div>
      <div v-else-if="!notifications.length">
        <EmptyState icon="bell" title="暂无通知" sub="医生接诊、完成回复或审核结果会出现在这里。" />
      </div>
      <div v-else class="list">
        <div v-for="item in notifications" :key="item.id" class="list-item">
          <span v-if="!item.read" class="unread-dot" style="margin-top: 7px"></span>
          <div v-else style="width: 6px"></div>
          <div class="item-main">
            <div class="item-title">{{ item.title }}</div>
            <div class="item-sub">{{ item.content }}</div>
          </div>
          <div class="item-side">
            <div class="tiny">{{ formatRelative(item.createdAt) }}</div>
            <button v-if="!item.read" class="link-btn" type="button" style="margin-top: 4px" @click="markRead(item)">
              标为已读
            </button>
          </div>
        </div>
      </div>
      <Pager :page="notifyPage" :page-size="notifyPageSize" :total="notifyTotal" @update:page="goNotifyPage" />
    </section>

    <!-- 资料 -->
    <section v-else-if="tab === 'profile'" class="panel">
      <div class="panel-head">
        <span class="panel-title">个人资料</span>
        <span class="panel-sub">账号显示名不会被昵称覆盖</span>
      </div>
      <div v-if="profileLoading" class="panel-body"><LoadingBlock :rows="5" /></div>
      <div v-else class="panel-body">
        <div class="form-grid">
          <div class="field">
            <label>账号</label>
            <input class="input" :value="profile?.username" disabled />
          </div>
          <div class="field">
            <label>显示名</label>
            <input class="input" :value="profile?.displayName" disabled />
          </div>
          <div class="field">
            <label>昵称 <span class="req">*</span></label>
            <input v-model.trim="profileForm.nickname" class="input" maxlength="64" />
          </div>
          <div class="field">
            <label>性别</label>
            <select v-model="profileForm.gender" class="select">
              <option value="unknown">未知</option>
              <option value="female">女</option>
              <option value="male">男</option>
              <option value="other">其他</option>
            </select>
          </div>
          <div class="field">
            <label>出生日期</label>
            <input v-model="profileForm.birthDate" class="input" type="date" />
          </div>
          <div class="field">
            <label>手机号</label>
            <input v-model.trim="profileForm.phone" class="input" maxlength="11" />
          </div>
          <div class="field">
            <label>邮箱</label>
            <input v-model.trim="profileForm.email" class="input" type="email" />
          </div>
          <div class="field">
            <label>身高（cm）</label>
            <input v-model.number="profileForm.heightCm" class="input" type="number" step="0.1" />
          </div>
          <div class="field">
            <label>体重（kg）</label>
            <input v-model.number="profileForm.weightKg" class="input" type="number" step="0.1" />
          </div>
          <div class="field span-2">
            <label>过敏史</label>
            <textarea v-model.trim="profileForm.allergyHistory" class="textarea" rows="2" placeholder="例如：青霉素过敏。没有可留空。" />
          </div>
          <div class="field span-2">
            <label>既往病史</label>
            <textarea v-model.trim="profileForm.pastMedicalHistory" class="textarea" rows="2" placeholder="例如：轻度贫血（2024 年确诊）。" />
          </div>
        </div>
        <div class="form-actions" style="margin-top: 16px">
          <button class="btn btn-primary" type="button" :disabled="profileSaving" @click="saveProfile">
            {{ profileSaving ? '保存中…' : '保存资料' }}
          </button>
        </div>
      </div>
    </section>

    <!-- 安全 -->
    <section v-else-if="tab === 'security'" class="stack">
      <div class="panel">
        <div class="panel-head">
          <span class="panel-title">修改密码</span>
          <span class="panel-sub">成功后全部会话失效</span>
        </div>
        <div class="panel-body">
          <div class="form-grid" style="max-width: 640px">
            <div class="field span-2">
              <label>原密码 <span class="req">*</span></label>
              <input v-model="passwordForm.oldPassword" class="input" type="password" autocomplete="current-password" />
            </div>
            <div class="field">
              <label>新密码 <span class="req">*</span></label>
              <input v-model="passwordForm.newPassword" class="input" type="password" autocomplete="new-password" placeholder="8-64 位，含字母和数字" />
            </div>
            <div class="field">
              <label>确认新密码 <span class="req">*</span></label>
              <input v-model="passwordForm.confirmPassword" class="input" type="password" autocomplete="new-password" />
            </div>
          </div>
          <div class="form-actions" style="max-width: 640px; margin-top: 14px">
            <button class="btn btn-primary" type="button" :disabled="passwordSaving" @click="changePassword">
              {{ passwordSaving ? '提交中…' : '修改密码' }}
            </button>
          </div>
        </div>
      </div>

      <div class="panel" style="border-color: rgba(240,113,103,.35)">
        <div class="panel-head">
          <span class="panel-title" style="color: #f5a29a">注销账号</span>
          <span class="panel-sub">IRREVERSIBLE</span>
        </div>
        <div class="panel-body">
          <p class="text-2" style="font-size: 13px; line-height: 1.8">
            注销后历史数据保留并脱敏，手机号与邮箱清空，账号无法再次登录。存在待处理或处理中问诊时不能注销。
          </p>
          <button class="btn btn-danger" type="button" style="margin-top: 14px" @click="cancelOpen = true">注销当前账号</button>
        </div>
      </div>
    </section>

    <ModalDialog v-model="cancelOpen" title="注销账号" sub="ACCOUNT CANCELLATION" size="narrow">
      <div class="field" style="margin-bottom: 13px">
        <label>当前密码 <span class="req">*</span></label>
        <input v-model="cancelForm.password" class="input" type="password" autocomplete="current-password" />
      </div>
      <div class="field">
        <label>输入「注销账号」以确认 <span class="req">*</span></label>
        <input v-model.trim="cancelForm.confirmation" class="input" placeholder="注销账号" />
      </div>
      <div class="notice danger" style="margin-top: 14px">
        <Icon name="alert" />
        <span>此操作不可撤销。演示环境中请谨慎操作，注销后将无法用该账号登录。</span>
      </div>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="cancelOpen = false">取消</button>
        <button class="btn btn-danger" type="button" :disabled="canceling || cancelForm.confirmation !== '注销账号' || !cancelForm.password" @click="cancelAccount">
          {{ canceling ? '注销中…' : '确认注销' }}
        </button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import StatCard from '@/components/StatCard.vue'
import Pager from '@/components/Pager.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import { authApi, patientApi } from '@/api'
import { auth, clearSession } from '@/stores/auth'
import { toast } from '@/stores/toast'
import { labelOf, toneOf } from '@/utils/labels'
import { formatRelative } from '@/utils/format'

const router = useRouter()

const tabs = [
  { value: 'favorites', label: '我的收藏' },
  { value: 'notifications', label: '消息通知' },
  { value: 'profile', label: '个人资料' },
  { value: 'security', label: '账号安全' },
]
const tab = ref('favorites')

const summary = ref({ consultations: 0, healthRecords: 0, reports: 0, favorites: 0, unreadNotifications: 0 })

// 收藏
const favoriteTypes = [
  { value: 'all', label: '全部' },
  { value: 'knowledge', label: '知识' },
  { value: 'health_consultation', label: '健康咨询' },
  { value: 'medical_record', label: '病历' },
]
const favorites = ref([])
const favoriteFilter = ref('all')
const favoritesLoading = ref(true)

async function loadSummary() {
  try {
    summary.value = await patientApi.summary()
  } catch {
    // 汇总失败不阻塞其他模块
  }
}

async function loadFavorites() {
  favoritesLoading.value = true
  try {
    favorites.value = (await patientApi.listFavorites({ targetType: favoriteFilter.value })) || []
  } catch (error) {
    toast.error(error.message)
  } finally {
    favoritesLoading.value = false
  }
}

function filterFavorites(value) {
  favoriteFilter.value = value
  loadFavorites()
}

async function removeFavorite(item) {
  try {
    await patientApi.removeFavorite(item.id)
    toast.success('已取消收藏')
    await loadFavorites()
    await loadSummary()
  } catch (error) {
    toast.error(error.message)
  }
}

// 通知
const notifications = ref([])
const unreadOnly = ref(false)
const notifyPage = ref(1)
const notifyPageSize = 10
const notifyTotal = ref(0)
const notificationsLoading = ref(true)

async function loadNotifications() {
  notificationsLoading.value = true
  try {
    const data = await patientApi.listNotifications({
      unreadOnly: unreadOnly.value,
      page: notifyPage.value,
      pageSize: notifyPageSize,
    })
    notifications.value = data?.items || []
    notifyTotal.value = data?.total || 0
  } catch (error) {
    toast.error(error.message)
  } finally {
    notificationsLoading.value = false
  }
}

function reloadNotifications() {
  notifyPage.value = 1
  loadNotifications()
}

function goNotifyPage(next) {
  notifyPage.value = next
  loadNotifications()
}

async function markRead(item) {
  try {
    await patientApi.markNotificationRead(item.id)
    item.read = true
    await loadSummary()
  } catch (error) {
    toast.error(error.message)
  }
}

async function markAllRead() {
  try {
    await patientApi.markAllNotificationsRead()
    toast.success('全部通知已标记为已读')
    await loadNotifications()
    await loadSummary()
  } catch (error) {
    toast.error(error.message)
  }
}

// 资料
const profile = ref(null)
const profileLoading = ref(true)
const profileSaving = ref(false)
const profileForm = reactive({
  nickname: '',
  gender: 'unknown',
  birthDate: '',
  heightCm: '',
  weightKg: '',
  allergyHistory: '',
  pastMedicalHistory: '',
  phone: '',
  email: '',
})

async function loadProfile() {
  profileLoading.value = true
  try {
    profile.value = await patientApi.getProfile()
    Object.assign(profileForm, {
      nickname: profile.value.nickname || '',
      gender: profile.value.gender || 'unknown',
      birthDate: profile.value.birthDate || '',
      heightCm: profile.value.heightCm ?? '',
      weightKg: profile.value.weightKg ?? '',
      allergyHistory: profile.value.allergyHistory || '',
      pastMedicalHistory: profile.value.pastMedicalHistory || '',
      phone: profile.value.phone || '',
      email: profile.value.email || '',
    })
  } catch (error) {
    toast.error(error.message)
  } finally {
    profileLoading.value = false
  }
}

async function saveProfile() {
  if (profileForm.nickname.length < 2) {
    toast.warn('昵称至少 2 个字符')
    return
  }
  profileSaving.value = true
  try {
    const payload = { ...profileForm }
    if (payload.heightCm === '') delete payload.heightCm
    else payload.heightCm = Number(payload.heightCm)
    if (payload.weightKg === '') delete payload.weightKg
    else payload.weightKg = Number(payload.weightKg)
    if (!payload.birthDate) delete payload.birthDate
    if (!payload.phone) delete payload.phone
    if (!payload.email) delete payload.email
    profile.value = await patientApi.updateProfile(payload)
    toast.success('个人资料已保存')
  } catch (error) {
    toast.error(error.message)
  } finally {
    profileSaving.value = false
  }
}

// 安全
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const passwordSaving = ref(false)

async function changePassword() {
  if (!passwordForm.oldPassword || !passwordForm.newPassword) {
    toast.warn('请填写原密码与新密码')
    return
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    toast.warn('两次输入的新密码不一致')
    return
  }
  passwordSaving.value = true
  try {
    await authApi.changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
    })
    toast.success('密码已修改，请重新登录')
    clearSession()
    router.replace('/login')
  } catch (error) {
    toast.error(error.message)
  } finally {
    passwordSaving.value = false
  }
}

const cancelOpen = ref(false)
const canceling = ref(false)
const cancelForm = reactive({ password: '', confirmation: '' })

async function cancelAccount() {
  canceling.value = true
  try {
    await patientApi.cancelAccount({ password: cancelForm.password, confirmation: cancelForm.confirmation })
    toast.success('账号已注销')
    clearSession()
    router.replace('/login')
  } catch (error) {
    toast.error(error.message)
  } finally {
    canceling.value = false
  }
}

function switchTab(value) {
  tab.value = value
  if (value === 'favorites') loadFavorites()
  if (value === 'notifications') loadNotifications()
  if (value === 'profile') loadProfile()
}

onMounted(() => {
  loadSummary()
  loadFavorites()
  loadNotifications()
})
</script>
