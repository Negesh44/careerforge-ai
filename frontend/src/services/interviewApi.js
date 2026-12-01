import apiClient from './api'

export async function startInterview(payload) {
  const { data } = await apiClient.post('/api/interviews/start', payload)
  return data
}

export async function submitAnswer(interviewId, answer) {
  const { data } = await apiClient.post(`/api/interviews/${interviewId}/answer`, { answer })
  return data
}

export async function finishInterview(interviewId) {
  const { data } = await apiClient.post(`/api/interviews/${interviewId}/finish`)
  return data
}

export async function getInterviews() {
  const { data } = await apiClient.get('/api/interviews')
  return data
}

export async function getInterview(interviewId) {
  const { data } = await apiClient.get(`/api/interviews/${interviewId}`)
  return data
}
