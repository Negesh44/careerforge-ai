import apiClient from './api'

export async function uploadResume(file, onUploadProgress) {
  const formData = new FormData()
  formData.append('file', file)

  const response = await apiClient.post('/api/resumes/upload', formData, {
    onUploadProgress: (progressEvent) => {
      if (onUploadProgress && progressEvent.total) {
        const percent = Math.round((progressEvent.loaded * 100) / progressEvent.total)
        onUploadProgress(percent)
      }
    },
  })
  return response.data
}

export async function listResumes() {
  const response = await apiClient.get('/api/resumes')
  return response.data
}

export async function deleteResume(resumeId) {
  const response = await apiClient.delete(`/api/resumes/${resumeId}`)
  return response.data
}
