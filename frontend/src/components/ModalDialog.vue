<template>
  <Teleport to="body">
    <Transition name="fade">
      <div v-if="modelValue" class="modal-mask" @mousedown.self="onMask">
        <div class="modal" :class="size" role="dialog" aria-modal="true" :aria-label="title">
          <div class="modal-head">
            <div>
              <h3>{{ title }}</h3>
              <div v-if="sub" class="modal-sub">{{ sub }}</div>
            </div>
            <button class="modal-close" type="button" aria-label="关闭" @click="close">
              <Icon name="close" style="width: 16px; height: 16px" />
            </button>
          </div>
          <div class="modal-body">
            <slot />
          </div>
          <div v-if="$slots.foot" class="modal-foot">
            <slot name="foot" />
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup>
import { onBeforeUnmount, watch } from 'vue'
import Icon from './Icon.vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '' },
  sub: { type: String, default: '' },
  size: { type: String, default: '' },
  closeOnMask: { type: Boolean, default: true },
})
const emit = defineEmits(['update:modelValue', 'close'])

function close() {
  emit('update:modelValue', false)
  emit('close')
}

function onMask() {
  if (props.closeOnMask) close()
}

function onKey(event) {
  if (event.key === 'Escape' && props.modelValue) close()
}

watch(
  () => props.modelValue,
  (open) => {
    document.body.style.overflow = open ? 'hidden' : ''
    if (open) window.addEventListener('keydown', onKey)
    else window.removeEventListener('keydown', onKey)
  },
)

onBeforeUnmount(() => {
  document.body.style.overflow = ''
  window.removeEventListener('keydown', onKey)
})
</script>
