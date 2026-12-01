import apiClient from './api'

export async function sendCareerChatMessage({ message, history = [], topK = 5 }) {
  const { data } = await apiClient.post('/api/career/chat', {
    message,
    history,
    topK,
  })
  return data
}
