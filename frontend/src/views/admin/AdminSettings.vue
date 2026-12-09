<template>
  <div>
    <div class="page-head">
      <div>
        <h1>系统设置</h1>
        <p class="sub">配置问诊阈值、角色权限、模型参数与演示模式。保存后对后续请求立即生效。</p>
      </div>
      <div class="page-head-actions">
        <button class="btn" type="button" :disabled="loading" @click="loadAll">
          <Icon name="refresh" />刷新
        </button>
      </div>
    </div>

    <div class="tabs">
      <button v-for="item in tabs" :key="item.value" class="tab" :class="{ active: tab === item.value }"
        type="button" @click="tab = item.value">{{ item.label }}</button>
    </div>

    <div v-if="loading" class="panel"><LoadingBlock :rows="8" /></div>

    <!-- 参数配置 -->
    <template v-else-if="tab === 'configs'">
      <div v-for="group in configGroups" :key="group.name" class="panel" style="margin-bottom: 16px">
        <div class="panel-head">
          <span class="panel-title">{{ group.name }}</span>
          <span class="panel-sub mono">{{ group.items.length }} 项</span>
        </div>
        <div class="table-wrap">
          <table class="table">
            <thead><tr><th style="width: 260px">配置键</th><th>说明</th><th style="width: 220px">值</th><th style="width: 90px"></th></tr></thead>
            <tbody>
              <tr v-for="item in group.items" :key="item.key">
                <td class="mono small">{{ item.key }}</td>
                <td class="small text-2">{{ item.description || '—' }}</td>
                <td>
                  <select v-if="item.valueType === 'boolean'" v-model="configDrafts[item.key]" class="select select-sm">
                    <option value="true">true</option>
                    <option value="false">false</option>
                  </select>
                  <input v-else v-model="configDrafts[item.key]" class="input input-sm"
                    :type="['int', 'decimal'].includes(item.valueType) ? 'number' : 'text'" />
                </td>
                <td>
                  <button class="btn btn-sm" type="button" :disabled="savingConfig === item.key" @click="saveConfig(item)">
                    {{ savingConfig === item.key ? '保存中' : '保存' }}
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </template>

    <!-- 角色权限 -->
    <div v-else-if="tab === 'roles'" class="split">
      <section class="panel">
        <div class="panel-head"><span class="panel-title">角色</span></div>
        <div class="list">
          <button v-for="role in roles" :key="role.code" class="list-item clickable" type="button"
            style="background: none; width: 100%; text-align: left"
            :style="selectedRole === role.code ? 'background: rgba(111,227,196,.06)' : ''"
            @click="selectRole(role.code)">
            <div class="item-main">
              <div class="item-title">
                <span>{{ role.name }}</span>
                <span class="mono tiny muted">{{ role.code }}</span>
              </div>
              <div class="item-sub">已授予 {{ role.permissions?.length || 0 }} 项权限</div>
            </div>
            <Icon v-if="selectedRole === role.code" name="check" style="width: 16px; color: var(--mint); margin-top: 5px" />
          </button>
        </div>
      </section>

      <section class="panel">
        <div class="panel-head">
          <span class="panel-title">权限点</span>
          <span class="panel-sub">{{ rolePerms.length }} 项已选</span>
          <div class="spacer"></div>
          <button class="btn btn-primary btn-sm" type="button" :disabled="savingRole || !selectedRole" @click="saveRole">
            {{ savingRole ? '保存中…' : '保存权限' }}
          </button>
        </div>
        <div class="panel-body">
          <div v-for="group in permissionGroups" :key="group.resource" style="margin-bottom: 16px">
            <div class="section-title">{{ group.resource }}</div>
            <div class="grid cols-2" style="gap: 8px">
              <label v-for="permission in group.items" :key="permission.code" class="checkbox-row"
                style="padding: 6px 8px; border: 1px solid var(--line); border-radius: var(--radius-sm)">
                <input type="checkbox" :value="permission.code" v-model="rolePerms" />
                <span>
                  {{ permission.name }}
                  <span class="mono tiny muted">{{ permission.code }}</span>
                </span>
              </label>
            </div>
          </div>
          <div class="notice">
            <Icon name="shield" />
            <span>患者、医生与超级管理员存在基础权限保护，移除时会返回 409。</span>
          </div>
        </div>
      </section>
    </div>

    <!-- 模型参数 -->
    <template v-else-if="tab === 'models'">
      <div v-for="model in models" :key="model.id" class="panel" style="margin-bottom: 16px">
        <div class="panel-head">
          <span class="panel-title">{{ model.modelName }}</span>
          <span class="panel-sub mono">{{ model.provider }}</span>
          <div class="spacer"></div>
          <Badge v-if="model.defaultModel" tone="accent">默认模型</Badge>
          <Badge :tone="model.status === 'active' ? 'success' : 'muted'">{{ model.status }}</Badge>
        </div>
        <div class="panel-body">
          <div class="form-grid">
            <div class="field">
              <label>超时时间（ms）</label>
              <input v-model.number="modelDrafts[model.id].timeoutMs" class="input" type="number" />
            </div>
            <div class="field">
              <label>温度（0-2）</label>
              <input v-model.number="modelDrafts[model.id].temperature" class="input" type="number" step="0.1" />
            </div>
            <div class="field">
              <label>最大输出 Token</label>
              <input v-model.number="modelDrafts[model.id].maxTokens" class="input" type="number" />
            </div>
            <div class="field">
              <label>失败率阈值（%）</label>
              <input v-model.number="modelDrafts[model.id].failRateThreshold" class="input" type="number" step="0.1" />
            </div>
            <div class="field">
              <label>耗时阈值（ms）</label>
              <input v-model.number="modelDrafts[model.id].latencyThresholdMs" class="input" type="number" />
            </div>
          </div>
          <div class="form-actions" style="margin-top: 14px">
            <button class="btn btn-primary" type="button" :disabled="savingModel === model.id" @click="saveModel(model)">
              {{ savingModel === model.id ? '保存中…' : '保存模型参数' }}
            </button>
          </div>
        </div>
      </div>
    </template>

    <!-- 演示模式 -->
    <template v-else-if="tab === 'demo'">
      <div class="split">
        <section class="panel">
          <div class="panel-head"><span class="panel-title">演示模式</span></div>
          <div class="panel-body">
            <p class="text-2 small" style="line-height: 1.8">
              开启后，AI 相关调用统一走预置演示回复并标记降级，适合现场网络不稳定或模型额度不足时展示完整流程。
              该开关写入系统配置 <span class="mono">demo.mode</span>，看板与演示数据状态会读取该值。
            </p>
            <div class="row between" style="margin-top: 18px">
              <Badge :tone="demoEnabled ? 'warn' : 'success'">{{ demoEnabled ? '演示模式已开启' : '演示模式已关闭' }}</Badge>
              <button class="btn" :class="demoEnabled ? '' : 'btn-primary'" type="button" :disabled="demoSaving" @click="toggleDemo">
                {{ demoSaving ? '切换中…' : demoEnabled ? '关闭演示模式' : '开启演示模式' }}
              </button>
            </div>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head"><span class="panel-title">演示数据状态</span></div>
          <div class="panel-body">
            <dl class="kv">
              <dt>种子批次</dt><dd class="mono">{{ demoStatus?.seedKey || '—' }}</dd>
              <dt>种子版本</dt><dd>{{ demoStatus?.seedVersion ?? '—' }}</dd>
              <dt>状态</dt><dd>{{ demoStatus?.status || '—' }}</dd>
              <dt>完成时间</dt><dd>{{ demoStatus?.seededAt ? formatDateTime(demoStatus.seededAt) : '—' }}</dd>
              <dt>用户数</dt><dd>{{ demoStatus?.counts?.users ?? '—' }}</dd>
              <dt>问诊数</dt><dd>{{ demoStatus?.counts?.consultations ?? '—' }}</dd>
              <dt>知识数</dt><dd>{{ demoStatus?.counts?.knowledge ?? '—' }}</dd>
            </dl>
          </div>
        </section>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import Icon from '@/components/Icon.vue'
import Badge from '@/components/Badge.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import { adminApi, systemApi } from '@/api'
import { toast } from '@/stores/toast'
import { formatDateTime } from '@/utils/format'

const tabs = [
  { value: 'configs', label: '参数配置' },
  { value: 'roles', label: '角色权限' },
  { value: 'models', label: '模型参数' },
  { value: 'demo', label: '演示模式' },
]
const tab = ref('configs')
const loading = ref(true)

const configs = ref([])
const configDrafts = reactive({})
const savingConfig = ref('')

const roles = ref([])
const permissions = ref([])
const selectedRole = ref('')
const rolePerms = ref([])
const savingRole = ref(false)

const models = ref([])
const modelDrafts = reactive({})
const savingModel = ref(0)

const demoStatus = ref(null)
const demoSaving = ref(false)

const configGroups = computed(() => {
  const map = new Map()
  configs.value.forEach((item) => {
    const name = item.group || '其他'
    if (!map.has(name)) map.set(name, [])
    map.get(name).push(item)
  })
  return [...map.entries()].map(([name, items]) => ({ name, items }))
})

const permissionGroups = computed(() => {
  const map = new Map()
  permissions.value.forEach((item) => {
    if (!map.has(item.resource)) map.set(item.resource, [])
    map.get(item.resource).push(item)
  })
  return [...map.entries()].map(([resource, items]) => ({ resource, items }))
})

const demoEnabled = computed(() => configDrafts['demo.mode'] === 'true' || configDrafts['demo.mode'] === true)

async function loadAll() {
  loading.value = true
  const results = await Promise.allSettled([
    adminApi.configs(),
    adminApi.roles(),
    adminApi.permissions(),
    adminApi.models(),
    systemApi.demoStatus(),
  ])
  const [configRes, roleRes, permissionRes, modelRes, demoRes] = results

  if (configRes.status === 'fulfilled') {
    configs.value = configRes.value || []
    configs.value.forEach((item) => { configDrafts[item.key] = item.value })
  }
  if (roleRes.status === 'fulfilled') {
    roles.value = roleRes.value || []
    if (!selectedRole.value && roles.value.length) selectRole(roles.value[0].code)
  }
  if (permissionRes.status === 'fulfilled') permissions.value = permissionRes.value || []
  if (modelRes.status === 'fulfilled') {
    models.value = modelRes.value || []
    models.value.forEach((model) => {
      modelDrafts[model.id] = {
        timeoutMs: model.timeoutMs,
        temperature: model.temperature,
        maxTokens: model.maxTokens,
        failRateThreshold: model.failRateThreshold,
        latencyThresholdMs: model.latencyThresholdMs,
      }
    })
  }
  if (demoRes.status === 'fulfilled') demoStatus.value = demoRes.value

  const failure = results.find((item) => item.status === 'rejected')
  if (failure) toast.error(failure.reason.message)
  loading.value = false
}

function selectRole(code) {
  selectedRole.value = code
  const role = roles.value.find((item) => item.code === code)
  rolePerms.value = [...(role?.permissions || [])]
}

async function saveConfig(item) {
  savingConfig.value = item.key
  try {
    const updated = await adminApi.updateConfig(item.key, { value: String(configDrafts[item.key]) })
    const index = configs.value.findIndex((entry) => entry.key === item.key)
    if (index >= 0) configs.value[index] = updated
    configDrafts[item.key] = updated.value
    toast.success(`${item.key} 已更新`)
  } catch (error) {
    toast.error(error.message)
  } finally {
    savingConfig.value = ''
  }
}

async function saveRole() {
  savingRole.value = true
  try {
    const updated = await adminApi.updateRolePermissions(selectedRole.value, { permissions: rolePerms.value })
    const index = roles.value.findIndex((item) => item.code === selectedRole.value)
    if (index >= 0) roles.value[index] = updated
    toast.success('角色权限已更新')
  } catch (error) {
    toast.error(error.message)
  } finally {
    savingRole.value = false
  }
}

async function saveModel(model) {
  savingModel.value = model.id
  try {
    const draft = modelDrafts[model.id]
    await adminApi.updateModel(model.id, {
      timeoutMs: Number(draft.timeoutMs),
      temperature: Number(draft.temperature),
      maxTokens: Number(draft.maxTokens),
      failRateThreshold: Number(draft.failRateThreshold),
      latencyThresholdMs: Number(draft.latencyThresholdMs),
    })
    toast.success('模型参数已保存')
  } catch (error) {
    toast.error(error.message)
  } finally {
    savingModel.value = 0
  }
}

async function toggleDemo() {
  demoSaving.value = true
  try {
    const updated = await adminApi.updateDemoMode({ enabled: !demoEnabled.value })
    configDrafts['demo.mode'] = updated.value
    const index = configs.value.findIndex((entry) => entry.key === 'demo.mode')
    if (index >= 0) configs.value[index] = updated
    toast.success(updated.value === 'true' ? '演示模式已开启' : '演示模式已关闭')
  } catch (error) {
    toast.error(error.message)
  } finally {
    demoSaving.value = false
  }
}

onMounted(loadAll)
</script>
