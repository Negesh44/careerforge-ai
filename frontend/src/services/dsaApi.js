import apiClient from './api'

export async function addProblem(payload) {
  const { data } = await apiClient.post('/api/dsa/problems', payload)
  return data
}

export async function getProblems(filters = {}) {
  const params = {}
  if (filters.topic) {
    params.topic = filters.topic
  }
  if (filters.difficulty) {
    params.difficulty = filters.difficulty
  }
  if (typeof filters.solved === 'boolean') {
    params.solved = filters.solved
  }
  const { data } = await apiClient.get('/api/dsa/problems', { params })
  return data
}

export async function getSummary() {
  const { data } = await apiClient.get('/api/dsa/summary')
  return data
}

export async function getTopics() {
  const { data } = await apiClient.get('/api/dsa/topics')
  return data
}

export async function getRecommendations() {
  const { data } = await apiClient.get('/api/dsa/recommendations')
  return data
}

export async function getTrends() {
  const { data } = await apiClient.get('/api/dsa/trends')
  return data
}
