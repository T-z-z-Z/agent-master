<template>
  <div>
    <div class="page-head">
      <div>
        <h1>知识库管理</h1>
        <p class="sub">创建、审核、上下架与删除科普内容。只有「已发布」内容会进入患者与医生的检索集合。</p>
      </div>
      <div class="page-head-actions">
        <button class="btn" type="button" @click="openCategories">
          <Icon name="filter" />分类管理
        </button>
        <button class="btn btn-primary" type="button" @click="openCreate">
          <Icon name="plus" />新增知识
        </button>
      </div>
    </div>

    <div class="panel" style="margin-bottom: 16px">
      <div class="panel-body tight row wrap">
        <input v-model.trim="filters.keyword" class="input input-sm" style="width: 240px"
          placeholder="标题 / 摘要关键词" @keydown.enter="resetAndLoad" />
        <select v-model="filters.status" class="select select-sm" style="width: 140px" @change="resetAndLoad">
          <option value="">全部（未删除）</option>
          <option value="pending">待审核</option>
          <option value="published">已发布</option>
          <option value="rejected">已驳回</option>
          <option value="offline">已下架</option>
          <option value="deleted">已删除</option>
        </select>
        <select v-model="filters.categoryId" class="select select-sm" style="width: 150px" @change="resetAndLoad">
          <option value="">全部分类</option>
          <option v-for="category in categories" :key="category.id" :value="category.id">{{ category.name }}</option>
        </select>
        <button class="btn btn-sm" type="button" @click="resetAndLoad"><Icon name="search" />查询</button>
        <div class="spacer"></div>
        <span class="tiny muted mono">共 {{ total }} 条</span>
      </div>
    </div>

    <div class="panel">
      <div v-if="loading"><LoadingBlock :rows="8" /></div>
      <div v-else-if="!items.length">
        <EmptyState icon="book" title="没有匹配的知识" sub="调整筛选条件，或新增一条知识内容。" />
      </div>
      <template v-else>
        <div class="table-wrap">
          <table class="table">
            <thead>
              <tr>
                <th>标题 / 摘要</th><th>分类</th><th>状态</th><th>来源</th><th>更新时间</th>
                <th style="text-align: right">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in items" :key="item.id">
                <td style="max-width: 380px">
                  <div class="cell-main">{{ item.title }}</div>
                  <div class="cell-sub">{{ item.summary }}</div>
                </td>
                <td class="small text-2">{{ item.categoryName || '—' }}</td>
                <td><Badge :tone="toneOf('knowledgeStatus', item.status)">{{ labelOf('knowledgeStatus', item.status) }}</Badge></td>
                <td class="small muted">{{ item.source || '—' }}</td>
                <td class="num small">{{ formatDateTime(item.updatedAt) }}</td>
                <td>
                  <div class="actions">
                    <button class="btn btn-sm" type="button" @click="openDetail(item)">查看</button>
                    <button v-if="item.status !== 'deleted'" class="btn btn-sm" type="button" @click="openEdit(item)">编辑</button>
                    <button v-if="item.status === 'published'" class="btn btn-sm btn-danger" type="button"
                      @click="askConfirm({ title: '下架知识', message: `确认下架《${item.title}》？下架后立即从患者与医生检索中移除。`, action: () => review(item, 'offline') })">
                      下架
                    </button>
                    <button v-if="item.status !== 'deleted'" class="btn btn-sm btn-danger" type="button"
                      @click="askConfirm({ title: '删除知识', message: `确认删除《${item.title}》？删除为软删除，已收藏内容会显示为不可用。`, action: () => removeKnowledge(item) })">
                      删除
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

    <!-- 详情 / 审核 -->
    <ModalDialog v-model="detailOpen" :title="detail?.title || '知识详情'" :sub="detail ? `#${detail.id} · ${labelOf('knowledgeStatus', detail.status)}` : ''" size="wide">
      <div v-if="detailLoading"><LoadingBlock :rows="5" /></div>
      <div v-else-if="detail" class="stack" style="gap: 16px">
        <div class="row wrap" style="gap: 8px">
          <Badge :tone="toneOf('knowledgeStatus', detail.status)">{{ labelOf('knowledgeStatus', detail.status) }}</Badge>
          <Badge tone="info" no-dot>{{ detail.categoryName || '未分类' }}</Badge>
          <span class="tiny muted mono">{{ detail.source || '演示知识库' }}</span>
        </div>
        <div>
          <div class="section-title">摘要</div>
          <p class="text-2 small">{{ detail.summary }}</p>
        </div>
        <div>
          <div class="section-title">正文</div>
          <p class="text-2" style="font-size: 13px; line-height: 1.9; white-space: pre-wrap">{{ detail.content }}</p>
        </div>
        <div v-if="detail.keywords?.length" class="chips">
          <span v-for="word in detail.keywords" :key="word" class="chip" style="cursor: default">{{ word }}</span>
        </div>
        <dl class="kv">
          <dt>上传人</dt><dd>{{ detail.uploaderName || '—' }}</dd>
          <dt>发布时间</dt><dd>{{ detail.publishedAt ? formatDateTime(detail.publishedAt) : '—' }}</dd>
          <dt>更新时间</dt><dd>{{ formatDateTime(detail.updatedAt) }}</dd>
          <template v-if="detail.rejectReason"><dt>驳回原因</dt><dd style="color: #f5a29a">{{ detail.rejectReason }}</dd></template>
        </dl>

        <div v-if="detail.status !== 'deleted'" class="panel flat">
          <div class="panel-head"><span class="panel-title">审核操作</span></div>
          <div class="panel-body">
            <div class="row wrap" style="gap: 8px">
              <button v-if="detail.status === 'pending'" class="btn btn-primary btn-sm" type="button" @click="review(detail, 'approve')">
                审核通过
              </button>
              <button v-if="detail.status === 'pending'" class="btn btn-danger btn-sm" type="button" @click="rejectOpen = true">
                驳回
              </button>
              <button v-if="detail.status === 'published'" class="btn btn-danger btn-sm" type="button"
                @click="askConfirm({ title: '下架知识', message: '确认下架该内容？', action: () => review(detail, 'offline') })">
                下架
              </button>
              <button v-if="['rejected', 'offline'].includes(detail.status)" class="btn btn-primary btn-sm" type="button" @click="review(detail, 'resubmit')">
                重新提交审核
              </button>
              <span v-if="detail.status === 'published'" class="tiny muted" style="align-self: center">已发布内容修改后将重新进入待审核。</span>
            </div>
            <div v-if="rejectOpen" style="margin-top: 14px">
              <div class="field">
                <label>驳回原因 <span class="req">*</span></label>
                <textarea v-model.trim="rejectReason" class="textarea" rows="2" maxlength="500" placeholder="请说明驳回原因" />
              </div>
              <div class="form-actions" style="margin-top: 10px">
                <button class="btn btn-sm" type="button" @click="rejectOpen = false">取消</button>
                <button class="btn btn-danger btn-sm" type="button" :disabled="!rejectReason" @click="review(detail, 'reject', rejectReason)">
                  确认驳回
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </ModalDialog>

    <!-- 创建 / 编辑 -->
    <ModalDialog v-model="editOpen" :title="editingId ? '编辑知识' : '新增知识'" :sub="editingId ? '更新后需重新审核' : 'NEW KNOWLEDGE'" size="wide">
      <div class="form-grid">
        <div class="field span-2">
          <label>标题 <span class="req">*</span></label>
          <input v-model.trim="editForm.title" class="input" maxlength="255" placeholder="4-255 个字符" />
        </div>
        <div class="field">
          <label>分类 <span class="req">*</span></label>
          <select v-model.number="editForm.categoryId" class="select">
            <option :value="0" disabled>请选择分类</option>
            <option v-for="category in categories" :key="category.id" :value="category.id">{{ category.name }}</option>
          </select>
        </div>
        <div class="field">
          <label>来源</label>
          <input v-model.trim="editForm.source" class="input" placeholder="例如：演示知识库" />
        </div>
        <div class="field span-2">
          <label>摘要</label>
          <input v-model.trim="editForm.summary" class="input" placeholder="留空时自动截取正文前 120 字符" />
        </div>
        <div class="field span-2">
          <label>正文 <span class="req">*</span></label>
          <textarea v-model="editForm.content" class="textarea" rows="9" placeholder="至少 20 个字符" />
        </div>
        <div class="field span-2">
          <label>关键词（逗号分隔）</label>
          <input v-model.trim="editForm.keywords" class="input" placeholder="咳嗽, 发热, 护理" />
        </div>
      </div>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="editOpen = false">取消</button>
        <button class="btn btn-primary" type="button" :disabled="savingKnowledge" @click="saveKnowledge">
          {{ savingKnowledge ? '保存中…' : '保存' }}
        </button>
      </template>
    </ModalDialog>

    <!-- 分类管理 -->
    <ModalDialog v-model="categoryOpen" title="知识分类" sub="CATEGORIES">
      <div class="stack" style="gap: 10px">
        <div v-for="category in categories" :key="category.id" class="row" style="gap: 8px">
          <input v-model.trim="category._name" class="input input-sm" style="flex: 1" />
          <input v-model.number="category._sortOrder" class="input input-sm" type="number" style="width: 86px" />
          <button class="btn btn-sm" type="button" @click="saveCategory(category)">保存</button>
          <button class="btn btn-sm btn-danger" type="button"
            @click="askConfirm({ title: '删除分类', message: `确认删除分类「${category.name}」？分类下仍有内容时会被拒绝。`, action: () => removeCategory(category) })">
            删除
          </button>
        </div>
        <div class="divider"></div>
        <div class="row" style="gap: 8px">
          <input v-model.trim="newCategory.name" class="input input-sm" style="flex: 1" placeholder="新分类名称" />
          <input v-model.number="newCategory.sortOrder" class="input input-sm" type="number" style="width: 86px" placeholder="排序" />
          <button class="btn btn-primary btn-sm" type="button" :disabled="!newCategory.name" @click="addCategory">新增</button>
        </div>
      </div>
    </ModalDialog>

    <!-- 通用确认 -->
    <ModalDialog v-model="confirmState.open" :title="confirmState.title" sub="CONFIRM" size="narrow">
      <p class="text-2" style="font-size: 13px; line-height: 1.8">{{ confirmState.message }}</p>
      <template #foot>
        <button class="btn btn-ghost" type="button" @click="confirmState.open = false">取消</button>
        <button class="btn btn-danger" type="button" :disabled="confirmState.loading" @click="runConfirm">
          {{ confirmState.loading ? '处理中…' : '确认' }}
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
import { formatDateTime } from '@/utils/format'

const filters = reactive({ keyword: '', status: '', categoryId: '' })
const items = ref([])
const page = ref(1)
const pageSize = 20
const total = ref(0)
const loading = ref(true)
const categories = ref([])

async function loadCategories() {
  try {
    const data = (await adminApi.knowledgeCategories()) || []
    categories.value = data.map((category) => ({
      ...category,
      _name: category.name,
      _sortOrder: category.sortOrder ?? 0,
    }))
  } catch (error) {
    toast.error(error.message)
  }
}

async function load() {
  loading.value = true
  try {
    const data = await adminApi.knowledgeList({
      keyword: filters.keyword || undefined,
      status: filters.status || undefined,
      categoryId: filters.categoryId || undefined,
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

// 详情 / 审核
const detailOpen = ref(false)
const detailLoading = ref(false)
const detail = ref(null)
const rejectOpen = ref(false)
const rejectReason = ref('')

async function openDetail(item) {
  detail.value = item
  rejectOpen.value = false
  rejectReason.value = ''
  detailOpen.value = true
  detailLoading.value = true
  try {
    detail.value = await adminApi.knowledgeDetail(item.id)
  } catch (error) {
    toast.error(error.message)
  } finally {
    detailLoading.value = false
  }
}

async function review(item, action, reason) {
  try {
    const result = await adminApi.reviewKnowledge(item.id, { action, reason: reason || undefined })
    toast.success(`已${action === 'approve' ? '通过' : action === 'reject' ? '驳回' : action === 'offline' ? '下架' : '重新提交'}`)
    if (detailOpen.value && detail.value?.id === item.id) detail.value = result
    rejectOpen.value = false
    rejectReason.value = ''
    confirmState.open = false
    await load()
  } catch (error) {
    toast.error(error.message)
  }
}

// 创建 / 编辑
const editOpen = ref(false)
const editingId = ref(null)
const savingKnowledge = ref(false)
const editForm = reactive({ title: '', categoryId: 0, summary: '', content: '', keywords: '', source: '' })

function openCreate() {
  editingId.value = null
  Object.assign(editForm, {
    title: '', categoryId: categories.value[0]?.id || 0, summary: '', content: '', keywords: '', source: '演示知识库',
  })
  editOpen.value = true
}

async function openEdit(item) {
  try {
    const data = await adminApi.knowledgeDetail(item.id)
    editingId.value = data.id
    Object.assign(editForm, {
      title: data.title,
      categoryId: data.categoryId,
      summary: data.summary || '',
      content: data.content || '',
      keywords: (data.keywords || []).join(', '),
      source: data.source || '',
    })
    editOpen.value = true
  } catch (error) {
    toast.error(error.message)
  }
}

async function saveKnowledge() {
  if (editForm.title.length < 4) {
    toast.warn('标题至少 4 个字符')
    return
  }
  if (!editForm.categoryId) {
    toast.warn('请选择分类')
    return
  }
  if (editForm.content.length < 20) {
    toast.warn('正文至少 20 个字符')
    return
  }
  savingKnowledge.value = true
  try {
    const payload = {
      title: editForm.title,
      categoryId: editForm.categoryId,
      summary: editForm.summary || undefined,
      content: editForm.content,
      keywords: editForm.keywords ? editForm.keywords.split(/[,，]/).map((word) => word.trim()).filter(Boolean) : [],
      source: editForm.source || undefined,
    }
    if (editingId.value) await adminApi.updateKnowledge(editingId.value, payload)
    else await adminApi.createKnowledge(payload)
    editOpen.value = false
    toast.success(editingId.value ? '知识已更新，重新进入待审核' : '知识已创建，等待审核')
    await load()
  } catch (error) {
    toast.error(error.message)
  } finally {
    savingKnowledge.value = false
  }
}

async function removeKnowledge(item) {
  try {
    await adminApi.deleteKnowledge(item.id)
    toast.success('知识已删除')
    confirmState.open = false
    detailOpen.value = false
    await load()
  } catch (error) {
    toast.error(error.message)
  }
}

// 分类
const categoryOpen = ref(false)
const newCategory = reactive({ name: '', sortOrder: 0 })

function openCategories() {
  categoryOpen.value = true
}

async function addCategory() {
  try {
    await adminApi.createCategory({ name: newCategory.name, sortOrder: newCategory.sortOrder || 0 })
    newCategory.name = ''
    newCategory.sortOrder = 0
    toast.success('分类已新增')
    await loadCategories()
  } catch (error) {
    toast.error(error.message)
  }
}

async function saveCategory(category) {
  try {
    await adminApi.updateCategory(category.id, { name: category._name, sortOrder: category._sortOrder || 0 })
    toast.success('分类已更新')
    await loadCategories()
    await load()
  } catch (error) {
    toast.error(error.message)
  }
}

async function removeCategory(category) {
  try {
    await adminApi.deleteCategory(category.id)
    toast.success('分类已删除')
    confirmState.open = false
    await loadCategories()
  } catch (error) {
    toast.error(error.message)
  }
}

// 确认弹窗
const confirmState = reactive({ open: false, title: '', message: '', loading: false, action: null })

function askConfirm({ title, message, action }) {
  Object.assign(confirmState, { open: true, title, message, action, loading: false })
}

async function runConfirm() {
  if (!confirmState.action) return
  confirmState.loading = true
  try {
    await confirmState.action()
  } finally {
    confirmState.loading = false
  }
}

onMounted(async () => {
  await loadCategories()
  await load()
})
</script>
