import { apiRequest } from './client';

export const aiApi = {
  health: () => apiRequest('/api/ai/health'),

  analyze: (payload) =>
    apiRequest('/api/ai/analyze', {
      method: 'POST',
      body: JSON.stringify(payload)
    })
};
