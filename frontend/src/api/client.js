/**
 * 统一 API 客户端。
 * 约定：后端所有接口返回 { code, message, data }，code=0 表示成功。
 * 这里负责：拼接 Base URL、注入 Bearer Token、解析统一响应、转换为 ApiError。
 */

const BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '')

export class ApiError extends Error {
  constructor(status, message, body) {
    super(message || `请求失败（HTTP ${status}）`)
    this.name = 'ApiError'
    this.status = status
    this.body = body
  }
}

let getToken = () => ''
let onUnauthorized = () => {}

export function configureClient({ getToken: tokenGetter, onUnauthorized: unauthorizedHandler }) {
  if (tokenGetter) getToken = tokenGetter
  if (unauthorizedHandler) onUnauthorized = unauthorizedHandler
}

function buildQuery(query) {
  if (!query) return ''
  const params = new URLSearchParams()
  Object.entries(query).forEach(([key, value]) => {
    if (value === undefined || value === null || value === '') return
    params.append(key, String(value))
  })
  const text = params.toString()
  return text ? `?${text}` : ''
}

async function request(path, { method = 'GET', body, query, headers = {}, timeout = 30000 } = {}) {
  const token = getToken()
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeout)

  let response
  try {
    response = await fetch(`${BASE_URL}${path}${buildQuery(query)}`, {
      method,
      signal: controller.signal,
      headers: {
        Accept: 'application/json',
        ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...headers,
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch (error) {
    clearTimeout(timer)
    if (error.name === 'AbortError') {
      throw new ApiError(0, '请求超时，请稍后重试')
    }
    throw new ApiError(0, '无法连接后端服务，请确认服务已启动')
  }
  clearTimeout(timer)

  if (response.status === 204) return null

  let payload = null
  const text = await response.text()
  if (text) {
    try {
      payload = JSON.parse(text)
    } catch {
      payload = null
    }
  }

  if (response.status === 401) {
    onUnauthorized()
    throw new ApiError(401, payload?.message || '登录状态已失效，请重新登录', payload)
  }

  if (!response.ok) {
    throw new ApiError(response.status, payload?.message || `请求失败（HTTP ${response.status}）`, payload)
  }

  if (payload && typeof payload.code === 'number' && payload.code !== 0) {
    throw new ApiError(payload.code, payload.message || '业务处理失败', payload)
  }

  return payload ? payload.data ?? null : null
}

export const http = {
  get: (path, query, options = {}) => request(path, { ...options, query }),
  post: (path, body, options = {}) => request(path, { ...options, method: 'POST', body }),
  put: (path, body, options = {}) => request(path, { ...options, method: 'PUT', body }),
  delete: (path, options = {}) => request(path, { ...options, method: 'DELETE' }),
}
