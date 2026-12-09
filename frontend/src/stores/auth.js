import { reactive } from 'vue'
import { authApi } from '@/api'
import { configureClient } from '@/api/client'

const TOKEN_KEY = 'cm_token'
const USER_KEY = 'cm_user'

function readUser() {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export const auth = reactive({
  token: localStorage.getItem(TOKEN_KEY) || '',
  user: readUser(),
  ready: false,
})

export const ROLE_HOME = {
  patient: '/patient',
  doctor: '/doctor',
  admin: '/admin',
}

export function homeForRole(role) {
  return ROLE_HOME[role] || '/login'
}

export function setSession(token, user) {
  auth.token = token
  auth.user = user
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function clearSession() {
  auth.token = ''
  auth.user = null
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export async function login(username, password) {
  const data = await authApi.login({ username, password })
  setSession(data.token, data.user)
  return data.user
}

export async function logout() {
  try {
    if (auth.token) await authApi.logout()
  } catch {
    // 退出接口失败不影响本地会话清理
  } finally {
    clearSession()
  }
}

let restorePromise = null
export function restoreSession() {
  if (auth.ready) return Promise.resolve(auth.user)
  if (!restorePromise) {
    restorePromise = (async () => {
      if (!auth.token) {
        auth.ready = true
        return null
      }
      try {
        const user = await authApi.me()
        auth.user = user
        localStorage.setItem(USER_KEY, JSON.stringify(user))
        return user
      } catch {
        clearSession()
        return null
      } finally {
        auth.ready = true
      }
    })()
  }
  return restorePromise
}

export function hasRole(...roles) {
  return !!auth.user && roles.includes(auth.user.roleType)
}

export function can(permission) {
  return !!auth.user?.permissions?.includes(permission)
}

configureClient({ getToken: () => auth.token })
