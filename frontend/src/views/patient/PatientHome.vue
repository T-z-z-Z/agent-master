<template>
  <div>
    <div class="page-head">
      <div>
        <h1>{{ greeting }}，{{ auth.user?.displayName }}</h1>
        <p class="sub">这里汇总了你的问诊进展与健康资料。AI 内容仅供演示参考，不能替代执业医师诊断。</p>
      </div>
      <div class="page-head-actions">
        <RouterLink class="btn btn-ghost" to="/patient/health-consult">
          <Icon name="spark" />健康咨询
        </RouterLink>
        <RouterLink class="btn btn-primary" to="/patient/consultations">
          <Icon name="plus" />发起问诊
        </RouterLink>
      </div>
    </div>

    <div v-if="loading" class="grid cols-5" style="margin-bottom: 16px">
      <div v-for="i in 5" :key="i" class="skeleton skeleton-block" />
    </div>
    <div v-else class="grid cols-5" style="margin-bottom: 16px">
      <StatCard label="累计问诊" :value="summary.consultations" icon="chat" />
      <StatCard label="健康指标" :value="summary.healthRecords" icon="activity" tone="info" />
      <StatCard label="检查报告" :value="summary.reports" icon="document" tone="violet" />
      <StatCard label="我的收藏" :value="summary.favorites" icon="star" tone="warn" />
      <StatCard label="未读通知" :value="summary.unreadNotifications" icon="bell" :tone="summary.unreadNotifications > 0 ? 'danger' : ''" />
    </div>

    <div class="split">
      <div class="stack">
        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">最近问诊</span>
            <span class="panel-sub">{{ consultations.length }} 条</span>
            <div class="spacer"></div>
            <RouterLink class="link small" to="/patient/consultations">查看全部</RouterLink>
          </div>
          <div v-if="loading">
            <LoadingBlock :rows="4" />
          </div>
          <div v-else-if="!consultations.length">
            <EmptyState icon="chat" title="还没有问诊记录" sub="描述你的症状，AI 会帮你完成结构化追问与就医建议。">
              <RouterLink class="btn btn-primary btn-sm" to="/patient/consultations">发起第一次问诊</RouterLink>
            </EmptyState>
          </div>
          <div v-else class="list">
            <RouterLink v-for="item in consultations" :key="item.id" class="list-item clickable"
              :to="`/patient/consultations/${item.id}`">
              <div class="avatar sm">{{ item.symptomCategory?.slice(0, 1) || '诊' }}</div>
              <div class="item-main">
                <div class="item-title">
                  <span>{{ item.chiefComplaint }}</span>
                  <Badge :tone="toneOf('consultationStatus', item.status)">{{ labelOf('consultationStatus', item.status) }}</Badge>
                  <Badge v-if="item.redFlag" tone="danger">红旗</Badge>
                </div>
                <div class="item-sub">
                  {{ item.consultationNo }} · {{ item.departmentName || item.suggestedDepartmentName || '待分配科室' }}
                  <template v-if="item.riskLevel"> · {{ labelOf('risk', item.riskLevel) }}</template>
                </div>
              </div>
              <div class="item-side">
                <div>{{ formatRelative(item.createdAt) }}</div>
                <div class="mono tiny">{{ formatTime(item.createdAt) }}</div>
              </div>
            </RouterLink>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">健康提示</span>
            <div class="spacer"></div>
            <RouterLink class="link small" to="/patient/knowledge">去知识库</RouterLink>
          </div>
          <div class="panel-body">
            <div class="grid cols-2">
              <RouterLink class="stat" to="/patient/archive" style="text-decoration: none">
                <div class="stat-label"><span>记录一次血压 / 血糖</span><Icon name="activity" /></div>
                <div class="stat-value" style="font-size: 20px">健康档案</div>
                <div class="stat-foot">支持血压、血糖、体重、体温、心率趋势</div>
              </RouterLink>
              <RouterLink class="stat tone-warn" to="/patient/health-consult" style="text-decoration: none">
                <div class="stat-label"><span>不确定要不要就医？</span><Icon name="spark" /></div>
                <div class="stat-value" style="font-size: 20px">先问一问</div>
                <div class="stat-foot">疾病问答 · 用药指导 · 报告解读</div>
              </RouterLink>
            </div>
          </div>
        </section>
      </div>

      <div class="stack">
        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">我的健康资料</span>
            <div class="spacer"></div>
            <RouterLink class="link small" to="/patient/archive">管理</RouterLink>
          </div>
          <div v-if="profile" class="panel-body">
            <dl class="kv">
              <dt>昵称</dt><dd>{{ profile.nickname || profile.displayName }}</dd>
              <dt>性别 / 年龄</dt><dd>{{ labelOf('gender', profile.gender) }} · {{ profile.age ?? '—' }} 岁</dd>
              <dt>身高 / 体重</dt><dd>{{ profile.heightCm ?? '—' }} cm / {{ profile.weightKg ?? '—' }} kg</dd>
              <dt>过敏史</dt><dd>{{ profile.allergyHistory || '未填写' }}</dd>
              <dt>既往病史</dt><dd>{{ profile.pastMedicalHistory || '未填写' }}</dd>
            </dl>
            <div class="disclaimer" style="margin-top: 14px">
              提交问诊时，以上健康信息会作为 AI 追问与医生复核的参考上下文。
            </div>
          </div>
          <LoadingBlock v-else :rows="3" />
        </section>

        <section class="panel">
          <div class="panel-head">
            <span class="panel-title">最新通知</span>
            <div class="spacer"></div>
            <RouterLink class="link small" to="/patient/center">全部</RouterLink>
          </div>
          <div v-if="!notifications.length" class="panel-body">
            <p class="muted small">暂无通知，医生接诊与完成回复后会在这里提醒你。</p>
          </div>
          <div v-else class="list">
            <RouterLink v-for="item in notifications" :key="item.id" class="list-item clickable" to="/patient/center">
              <span v-if="!item.read" class="unread-dot" style="margin-top: 7px"></span>
              <div v-else style="width: 6px"></div>
              <div class="item-main">
                <div class="item-title">{{ item.title }}</div>
                <div class="item-sub">{{ item.content }}</div>
              </div>
              <div class="item-side">{{ formatRelative(item.createdAt) }}</div>
            </RouterLink>
          </div>
        </section>

        <div class="notice info">
          <Icon name="shield" />
          <span>问诊提交后，接诊医生可查看本单对话与本次问诊相关的健康基础信息；医生不能查看你的完整历史档案。</span>
        </div>
      </div>
    </div>

    <p class="disclaimer">本平台为教学演示系统，AI 生成内容仅供参考，不能替代执业医师的诊断与治疗。</p>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import StatCard from '@/components/StatCard.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'
import { auth } from '@/stores/auth'
import { patientApi } from '@/api'
import { toast } from '@/stores/toast'
import { labelOf, toneOf } from '@/utils/labels'
import { formatRelative, formatTime } from '@/utils/format'

const loading = ref(true)
const summary = ref({ consultations: 0, healthRecords: 0, reports: 0, favorites: 0, unreadNotifications: 0 })
const consultations = ref([])
const notifications = ref([])
const profile = ref(null)

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '早上好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

async function load() {
  loading.value = true
  try {
    const [summaryData, consultPage, notifyPage, profileData] = await Promise.all([
      patientApi.summary(),
      patientApi.listConsultations({ page: 1, pageSize: 5 }),
      patientApi.listNotifications({ page: 1, pageSize: 4 }),
      patientApi.getProfile(),
    ])
    summary.value = summaryData || summary.value
    consultations.value = consultPage?.items || []
    notifications.value = notifyPage?.items || []
    profile.value = profileData
  } catch (error) {
    toast.error(error.message)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>
