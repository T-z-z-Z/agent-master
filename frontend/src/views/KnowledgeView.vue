<template>
  <div>
    <div class="page-head">
      <div>
        <h1>{{ isDoctor ? '知识检索' : '健康知识库' }}</h1>
        <p class="sub">只检索已审核发布的科普内容。知识由管理员上传、审核后进入检索集合，支持分类筛选与关键词匹配。</p>
      </div>
    </div>

    <div class="panel" style="margin-bottom: 16px">
      <div class="panel-body">
        <form class="row wrap" style="gap: 10px" @submit.prevent="search">
          <div style="flex: 1; min-width: 240px; position: relative">
            <Icon name="search" style="position: absolute; left: 12px; top: 11px; width: 16px; height: 16px; color: var(--muted)" />
            <input v-model.trim="keyword" class="input" style="padding-left: 36px"
              placeholder="搜索疾病、症状、护理或用药关键词…" />
          </div>
          <button class="btn btn-primary" type="submit" :disabled="loading">检索</button>
        </form>
        <div class="chips" style="margin-top: 14px">
          <button class="chip" :class="{ active: categoryId === '' }" type="button" @click="pickCategory('')">全部</button>
          <button v-for="category in categories" :key="category.id" class="chip"
            :class="{ active: categoryId === category.id }" type="button" @click="pickCategory(category.id)">
            {{ category.name }}
          </button>
        </div>
      </div>
    </div>

    <div v-if="loading" class="grid cols-2">
      <div v-for="i in 4" :key="i" class="skeleton skeleton-block" style="height: 150px" />
    </div>

    <div v-else-if="!results.length" class="panel">
      <EmptyState icon="book" :title="keyword ? '没有匹配的知识' : '知识库暂时为空'"
        :sub="keyword ? '换一个关键词，或清除分类筛选后再试。' : '管理员审核通过内容后会出现在这里。'" />
    </div>

    <div v-else class="grid cols-2">
      <RouterLink v-for="item in results" :key="item.id" class="panel"
        :to="`${prefix}/knowledge/${item.id}`" style="display: block">
        <div class="panel-body">
          <div class="row between" style="align-items: flex-start; gap: 10px">
            <div class="panel-title" style="font-size: 14px">{{ item.title }}</div>
            <Badge tone="success" no-dot>{{ item.categoryName || '未分类' }}</Badge>
          </div>
          <p class="text-2 small" style="margin-top: 9px; line-height: 1.75; min-height: 42px">{{ item.summary }}</p>
          <div class="row between" style="margin-top: 12px">
            <span class="tiny muted">
              {{ item.source || '演示知识库' }} · {{ formatDate(item.publishedAt || item.updatedAt) }}
            </span>
            <span class="mono tiny" v-if="item.score > 0" style="color: var(--mint)">相关度 {{ item.score.toFixed(1) }}</span>
          </div>
        </div>
      </RouterLink>
    </div>

    <p class="disclaimer">知识库内容为科普信息，不构成诊疗建议。身体不适请及时就医。</p>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import EmptyState from '@/components/EmptyState.vue'
import { knowledgeApi } from '@/api'
import { auth } from '@/stores/auth'
import { toast } from '@/stores/toast'
import { formatDate } from '@/utils/format'

const isDoctor = computed(() => auth.user?.roleType === 'doctor')
const prefix = computed(() => (isDoctor.value ? '/doctor' : '/patient'))

const keyword = ref('')
const categoryId = ref('')
const categories = ref([])
const results = ref([])
const loading = ref(true)

async function loadCategories() {
  try {
    categories.value = (await knowledgeApi.categories()) || []
  } catch {
    categories.value = []
  }
}

async function search() {
  loading.value = true
  try {
    const query = { limit: 12 }
    if (keyword.value) query.keyword = keyword.value
    if (categoryId.value !== '') query.categoryId = categoryId.value
    results.value = (await knowledgeApi.search(query)) || []
  } catch (error) {
    toast.error(error.message)
    results.value = []
  } finally {
    loading.value = false
  }
}

function pickCategory(id) {
  categoryId.value = id
  search()
}

onMounted(() => {
  loadCategories()
  search()
})
</script>
