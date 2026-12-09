<template>
  <div>
    <div class="page-head">
      <div>
        <h1>个人设置</h1>
        <p class="sub">维护医生资料与接诊状态。科室由管理员维护，此处只读。</p>
      </div>
      <div class="page-head-actions" v-if="profile">
        <Badge :tone="toneOf('workStatus', profile.workStatus)">{{ labelOf('workStatus', profile.workStatus) }}</Badge>
      </div>
    </div>

    <div v-if="loading" class="panel"><LoadingBlock :rows="6" /></div>

    <div v-else class="split">
      <div class="stack">
        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">医生资料</span>
            <span class="panel-sub">{{ profile?.username }}</span>
          </div>
          <div class="panel-body">
            <div class="form-grid">
              <div class="field">
                <label>姓名 <span class="req">*</span></label>
                <input v-model.trim="form.realName" class="input" maxlength="64" />
              </div>
              <div class="field">
                <label>职称 <span class="req">*</span></label>
                <input v-model.trim="form.title" class="input" maxlength="64" />
              </div>
              <div class="field">
                <label>所属科室</label>
                <input class="input" :value="profile?.departmentName || '未绑定'" disabled />
              </div>
              <div class="field">
                <label>手机号</label>
                <input v-model.trim="form.phone" class="input" maxlength="11" />
              </div>
              <div class="field">
                <label>邮箱</label>
                <input v-model.trim="form.email" class="input" type="email" />
              </div>
              <div class="field span-2">
                <label>个人简介</label>
                <textarea v-model.trim="form.introduction" class="textarea" rows="3" maxlength="500"
                  placeholder="例如：呼吸内科常见病诊治" />
              </div>
            </div>
            <div class="form-actions" style="margin-top: 16px">
              <button class="btn btn-primary" type="button" :disabled="saving" @click="saveProfile">
                {{ saving ? '保存中…' : '保存资料' }}
              </button>
            </div>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">修改密码</span>
            <span class="panel-sub">成功后全部会话失效</span>
          </div>
          <div class="panel-body">
            <div class="form-grid">
              <div class="field span-2">
                <label>原密码 <span class="req">*</span></label>
                <input v-model="passwordForm.oldPassword" class="input" type="password" autocomplete="current-password" />
              </div>
              <div class="field">
                <label>新密码 <span class="req">*</span></label>
                <input v-model="passwordForm.newPassword" class="input" type="password" autocomplete="new-password" />
              </div>
              <div class="field">
                <label>确认新密码 <span class="req">*</span></label>
                <input v-model="passwordForm.confirmPassword" class="input" type="password" autocomplete="new-password" />
              </div>
            </div>
            <div class="form-actions" style="margin-top: 14px">
              <button class="btn btn-primary" type="button" :disabled="passwordSaving" @click="changePassword">
                {{ passwordSaving ? '提交中…' : '修改密码' }}
              </button>
            </div>
          </div>
        </section>
      </div>

      <div class="stack">
        <section class="panel">
          <div class="panel-head"><span class="panel-title">接诊状态</span></div>
          <div class="panel-body">
            <p class="text-2 small" style="line-height: 1.8">
              在线状态可接诊本科室待处理问诊；切换为离线后不会接收新问诊，已接诊问诊不受影响。
            </p>
            <div class="row between" style="margin-top: 14px">
              <Badge :tone="toneOf('workStatus', profile?.workStatus)">
                {{ labelOf('workStatus', profile?.workStatus) }}
              </Badge>
              <button class="btn" type="button" :disabled="statusSaving" @click="toggleStatus">
                {{ statusSaving ? '切换中…' : profile?.workStatus === 'online' ? '切换为离线' : '切换为在线' }}
              </button>
            </div>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">科室</span>
            <span class="panel-sub">{{ departments.length }} 个启用科室</span>
          </div>
          <div class="list">
            <div v-for="dept in departments" :key="dept.id" class="list-item">
              <div class="item-main">
                <div class="item-title">{{ dept.name }}</div>
                <div class="item-sub mono">{{ dept.code }}</div>
              </div>
              <Badge v-if="dept.id === profile?.departmentId" tone="accent" no-dot>当前</Badge>
            </div>
          </div>
        </section>

        <div class="notice info">
          <Icon name="shield" />
          <span>医生只能查看本人接诊问诊的完整对话，不能查看非本人接诊患者的完整健康档案。</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import { authApi, doctorApi } from '@/api'
import { clearSession } from '@/stores/auth'
import { toast } from '@/stores/toast'
import { labelOf, toneOf } from '@/utils/labels'

const router = useRouter()
const loading = ref(true)
const profile = ref(null)
const departments = ref([])
const saving = ref(false)
const statusSaving = ref(false)
const passwordSaving = ref(false)

const form = reactive({ realName: '', title: '', introduction: '', phone: '', email: '' })
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

async function load() {
  loading.value = true
  try {
    const [profileData, departmentData] = await Promise.all([
      doctorApi.getProfile(),
      doctorApi.departments(),
    ])
    profile.value = profileData
    departments.value = departmentData || []
    Object.assign(form, {
      realName: profileData.realName || '',
      title: profileData.title || '',
      introduction: profileData.introduction || '',
      phone: profileData.phone || '',
      email: profileData.email || '',
    })
  } catch (error) {
    toast.error(error.message)
  } finally {
    loading.value = false
  }
}

async function saveProfile() {
  if (form.realName.length < 2 || form.title.length < 2) {
    toast.warn('姓名与职称至少 2 个字符')
    return
  }
  saving.value = true
  try {
    profile.value = await doctorApi.updateProfile({
      realName: form.realName,
      title: form.title,
      introduction: form.introduction,
      phone: form.phone || undefined,
      email: form.email || undefined,
    })
    toast.success('医生资料已保存')
  } catch (error) {
    toast.error(error.message)
  } finally {
    saving.value = false
  }
}

async function toggleStatus() {
  statusSaving.value = true
  const next = profile.value?.workStatus === 'online' ? 'offline' : 'online'
  try {
    profile.value = await doctorApi.updateWorkStatus({ status: next })
    toast.success(next === 'online' ? '已切换为接诊中' : '已切换为离线')
  } catch (error) {
    toast.error(error.message)
  } finally {
    statusSaving.value = false
  }
}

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

onMounted(load)
</script>
