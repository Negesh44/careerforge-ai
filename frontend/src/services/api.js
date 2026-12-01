import axios from 'axios'

export const TOKEN_STORAGE_KEY = 'careerforge_token'
export const UNAUTHORIZED_EVENT = 'careerforge:unauthorized'

const API_BASE_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080'

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
})

apiClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem(TOKEN_STORAGE_KEY)
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    if (config.data instanceof FormData) {
      delete config.headers['Content-Type']
    }
    return config
  },
  (error) => Promise.reject(error),
)

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status
    const requestUrl = error?.config?.url || ''
    const isAuthCredentialRoute =
      requestUrl.includes('/api/auth/login') || requestUrl.includes('/api/auth/register')

    if (status === 401 && !isAuthCredentialRoute) {
      localStorage.removeItem(TOKEN_STORAGE_KEY)
      window.dispatchEvent(new Event(UNAUTHORIZED_EVENT))
    }

    return Promise.reject(error)
  },
)

export function extractApiErrorMessage(error, fallback = 'Something went wrong. Please try again.') {
  if (!error?.response) {
    return 'Unable to connect to server'
  }

  const { status, data } = error.response

  if (data?.errors && typeof data.errors === 'object') {
    const firstFieldError = Object.values(data.errors)[0]
    if (typeof firstFieldError === 'string' && firstFieldError.trim()) {
      return firstFieldError
    }
  }

  if (typeof data?.message === 'string' && data.message.trim()) {
    if (status === 401 && data.message === 'Unauthorized') {
      return 'Your session has expired. Please sign in again.'
    }
    return data.message
  }

  if (status === 401) {
    return 'Invalid email or password'
  }
  if (status === 409) {
    return 'Email already registered'
  }
  if (status >= 500) {
    return 'Server error. Please try again later.'
  }

  return fallback
}

export default apiClient
