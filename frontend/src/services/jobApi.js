import apiClient from './api'

export async function getJobs(page = 0, size = 10) {
  const response = await apiClient.get('/api/jobs', {
    params: { page, size },
  })
  return response.data
}

export async function getJobById(jobId) {
  const response = await apiClient.get(`/api/jobs/${jobId}`)
  return response.data
}

export async function getJobMatches(limit = 10) {
  const response = await apiClient.get('/api/jobs/matches', {
    params: { limit },
  })
  return response.data
}
