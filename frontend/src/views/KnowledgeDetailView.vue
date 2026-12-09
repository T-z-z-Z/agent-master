<template>
  <div>
    <div class="page-head">
      <div>
        <RouterLink class="link small" :to="`${prefix}/knowledge`">← 返回知识库</RouterLink>
        <h1 style="margin-top: 7px">{{ detail?.title || '知识详情' }}</h1>
        <p class="sub" v-if="detail">
          {{ detail.categoryName || '未分类' }} · {{ detail.source || '演示知识库' }} ·
          发布于 {{ formatDate(detail.publishedAt || detail.updatedAt) }}
        </p>
      </div>
      <div class="page-head-actions" v-if="detail">
        <Badge tone="success">已发布</Badge>
        <button v-if="!isAdmin" class="btn" type="button" :disabled="favoriteLoading" @click="favorite">
          <Icon name="star" />{{ favoriteLoading ? '收藏中…' : '收藏' }}
        </button>
      </div>
    </div>

    <div v-if="loading" class="panel"><LoadingBlock :rows="8" /></div>

    <div v-else-if="errorMessage" class="panel">
      <EmptyState icon="alert" title="内容不可用" :sub="errorMessage">
        <RouterLink class="btn btn-sm" :to="`${prefix}/knowledge`">返回知识库</RouterLink>
      </EmptyState>
    </div>

    <div v-else-if="detail" class="split">
      <article class="panel">
        <div class="panel-head">
          <span class="panel-title">科普正文</span>
          <div class="spacer"></div>
          <span class="panel-sub mono">#{{ detail.id }}</span>
        </div>
        <div class="panel-body">
          <p style="font-size: 14px; line-height: 2; white-space: pre-wrap; color: var(--text-2)">{{ detail.content }}</p>
          <div class="disclaimer">{{ detail.disclaimer || '科普内容，不构成诊疗建议。' }}</div>
        </div>
      </article>

      <div class="stack">
        <section class="panel">
          <div class="panel-head"><span class="panel-title">内容信息</span></div>
          <div class="panel-body">
            <dl class="kv">
              <dt>分类</dt><dd>{{ detail.categoryName || '未分类' }}</dd>
              <dt>来源</dt><dd>{{ detail.source || '演示知识库' }}</dd>
              <dt>上传人</dt><dd>{{ detail.uploaderName || '—' }}</dd>
              <dt>发布时间</dt><dd>{{ formatDateTime(detail.publishedAt) }}</dd>
              <dt>最近更新</dt><dd>{{ formatDateTime(detail.updatedAt) }}</dd>
            </dl>
          </div>
        </section>

        <section v-if="detail.keywords?.length" class="panel">
          <div class="panel-head"><span class="panel-title">关键词</span></div>
          <div class="panel-body">
            <div class="chips">
              <span v-for="word in detail.keywords" :key="word" class="chip" style="cursor: default">{{ word }}</span>
            </div>
          </div>
        </section>

        <div class="notice">
          <Icon name="info" />
          <span>本内容为教学演示用科普材料，不构成诊断或治疗建议。如有不适，请前往正规医疗机构就诊。</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'
import { knowledgeApi, patientApi } from '@/api'
import { auth } from '@/stores/auth'
import { toast } from '@/stores/toast'
import { formatDate, formatDateTime } from '@/utils/format'

const route = useRoute()
const id = route.params.id
const loading = ref(true)
const errorMessage = ref('')
const detail = ref(null)
const favoriteLoading = ref(false)

const isDoctor = computed(() => auth.user?.roleType === 'doctor')
const isAdmin = computed(() => auth.user?.roleType === 'admin')
const prefix = computed(() => (isDoctor.value ? '/doctor' : '/patient'))

async function load() {
  loading.value = true
  try {
    detail.value = await knowledgeApi.detail(id)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

async function favorite() {
  favoriteLoading.value = true
  try {
    await patientApi.addFavorite({ targetType: 'knowledge', targetId: Number(id) })
    toast.success('已加入收藏')
  } catch (error) {
    if (error.status === 409) toast.info(error.message || '该内容已收藏或暂不可收藏')
    else toast.error(error.message)
  } finally {
    favoriteLoading.value = false
  }
}

onMounted(load)
</script>
