import { useCallback, useEffect, useMemo, useState } from 'react'
import apiClient, { TOKEN_STORAGE_KEY, UNAUTHORIZED_EVENT } from '../services/api'
import { AuthContext } from './authContext'

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [token, setToken] = useState(() => localStorage.getItem(TOKEN_STORAGE_KEY))
  const [loading, setLoading] = useState(() => Boolean(localStorage.getItem(TOKEN_STORAGE_KEY)))

  const clearAuthState = useCallback(() => {
    localStorage.removeItem(TOKEN_STORAGE_KEY)
    setToken(null)
    setUser(null)
  }, [])

  useEffect(() => {
    let active = true

    async function restoreSession() {
      const storedToken = localStorage.getItem(TOKEN_STORAGE_KEY)
      if (!storedToken) {
        if (active) {
          setLoading(false)
        }
        return
      }

      try {
        const response = await apiClient.get('/api/auth/me')
        if (active) {
          setToken(storedToken)
          setUser(response.data)
        }
      } catch {
        if (active) {
          clearAuthState()
        }
      } finally {
        if (active) {
          setLoading(false)
        }
      }
    }

    restoreSession()

    const handleUnauthorized = () => {
      if (active) {
        clearAuthState()
      }
    }
    window.addEventListener(UNAUTHORIZED_EVENT, handleUnauthorized)

    return () => {
      active = false
      window.removeEventListener(UNAUTHORIZED_EVENT, handleUnauthorized)
    }
  }, [clearAuthState])

  const login = useCallback(async ({ email, password }) => {
    const response = await apiClient.post('/api/auth/login', { email, password })
    const { token: jwtToken, user: loggedInUser } = response.data
    localStorage.setItem(TOKEN_STORAGE_KEY, jwtToken)
    setToken(jwtToken)
    setUser(loggedInUser)
    return loggedInUser
  }, [])

  const register = useCallback(async ({ name, email, password }) => {
    const response = await apiClient.post('/api/auth/register', { name, email, password })
    return response.data
  }, [])

  const logout = useCallback(async () => {
    try {
      if (localStorage.getItem(TOKEN_STORAGE_KEY)) {
        await apiClient.post('/api/auth/logout')
      }
    } catch {
      // Stateless JWT logout: always clear local session even if backend/network is unavailable.
    } finally {
      clearAuthState()
    }
  }, [clearAuthState])

  const value = useMemo(
    () => ({
      user,
      token,
      loading,
      isAuthenticated: Boolean(user && token),
      login,
      register,
      logout,
    }),
    [user, token, loading, login, register, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
