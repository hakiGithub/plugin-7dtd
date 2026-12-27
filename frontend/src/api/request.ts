/**
 * API 请求封装：fetch + Result 信封解包 + Wujie token 注入
 */

const API_BASE = '/api/plugin/sdtd'

interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

/** 获取鉴权 Token：优先 Wujie props，其次 localStorage（与主前端同源共享） */
function getAuthToken(): string | null {
  try {
    const props = (window as any)?.$wujie?.props
    const wujieToken = props?.auth?.token || props?.token
    if (typeof wujieToken === 'string' && wujieToken) {
      return wujieToken
    }
  } catch {
    /* ignore */
  }
  try {
    return localStorage.getItem('token')
  } catch {
    return null
  }
}

async function request<T>(url: string, options?: RequestInit): Promise<T> {
  const token = getAuthToken()
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...((options?.headers as Record<string, string>) || {})
  }
  if (token && !headers['Authorization']) {
    headers['Authorization'] = `Bearer ${token}`
  }

  const response = await fetch(`${API_BASE}${url}`, { headers, ...options })
  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`)
  }

  const result: ApiResponse<T> = await response.json()
  if (result.code !== 200 && result.code !== 0) {
    throw new Error(result.message || '请求失败')
  }
  return result.data
}

/** GET：undefined/null 参数会被跳过，避免序列化成 "undefined" */
export function get<T>(url: string, params?: Record<string, any>): Promise<T> {
  const queryString = params
    ? '?' +
      new URLSearchParams(
        Object.entries(params).reduce((acc, [key, value]) => {
          if (value !== undefined && value !== null && value !== '') {
            acc[key] = String(value)
          }
          return acc
        }, {} as Record<string, string>)
      ).toString()
    : ''
  return request<T>(`${url}${queryString}`)
}

export function post<T>(url: string, data?: any): Promise<T> {
  return request<T>(url, {
    method: 'POST',
    body: data !== undefined ? JSON.stringify(data) : undefined
  })
}

export function put<T>(url: string, data?: any): Promise<T> {
  return request<T>(url, {
    method: 'PUT',
    body: data !== undefined ? JSON.stringify(data) : undefined
  })
}

export function del<T>(url: string, params?: Record<string, any>): Promise<T> {
  const queryString = params
    ? '?' +
      new URLSearchParams(
        Object.entries(params)
          .filter(([, v]) => v !== undefined && v !== null && v !== '')
          .map(([k, v]) => [k, String(v)])
      ).toString()
    : ''
  return request<T>(`${url}${queryString}`, { method: 'DELETE' })
}

export async function upload<T>(url: string, file: File): Promise<T> {
  const formData = new FormData()
  formData.append('file', file)
  const token = getAuthToken()
  const response = await fetch(`${API_BASE}${url}`, {
    method: 'POST',
    headers: token ? { Authorization: `Bearer ${token}` } : undefined,
    body: formData
  })
  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`)
  }
  const result: ApiResponse<T> = await response.json()
  if (result.code !== 200 && result.code !== 0) {
    throw new Error(result.message || '上传失败')
  }
  return result.data
}

export const api = { get, post, put, delete: del, upload }
export default api
