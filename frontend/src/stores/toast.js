import { reactive } from 'vue'

let seq = 0
const timers = new Map()

export const toasts = reactive([])

export function dismissToast(id) {
  const index = toasts.findIndex((item) => item.id === id)
  if (index >= 0) toasts.splice(index, 1)
  const timer = timers.get(id)
  if (timer) clearTimeout(timer)
  timers.delete(id)
}

export function pushToast(message, tone = 'info', duration = 4200) {
  if (!message) return
  const id = ++seq
  toasts.push({ id, message: String(message), tone })
  timers.set(id, setTimeout(() => dismissToast(id), duration))
  if (toasts.length > 4) dismissToast(toasts[0].id)
}

export const toast = {
  info: (message) => pushToast(message, 'info'),
  success: (message) => pushToast(message, 'success'),
  error: (message) => pushToast(message, 'error'),
  warn: (message) => pushToast(message, 'warn'),
}
