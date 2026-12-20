import { apiRequest } from './client';

const BASE_PATH = '/api/requests';

export const requestsApi = {
  getAll: () => apiRequest(BASE_PATH),

  getById: (id) => apiRequest(`${BASE_PATH}/${id}`),

  create: (payload) =>
    apiRequest(BASE_PATH, {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  update: (id, payload) =>
    apiRequest(`${BASE_PATH}/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload)
    }),

  assignTechnician: (requestId, technicianId, options) =>
    apiRequest(`${BASE_PATH}/${requestId}/assign/${technicianId}`, {
      method: 'PUT',
      ...(options ? { body: JSON.stringify(options) } : {})
    }),

  unassignTechnician: (requestId) =>
    apiRequest(`${BASE_PATH}/${requestId}/unassign`, {
      method: 'PUT'
    }),

  updateNotes: (requestId, maintenanceNotes) =>
    apiRequest(`${BASE_PATH}/${requestId}/notes`, {
      method: 'PUT',
      body: JSON.stringify({ maintenanceNotes })
    }),

  reviewAiSuggestion: (requestId, payload) =>
    apiRequest(`${BASE_PATH}/${requestId}/ai-review`, {
      method: 'PUT',
      body: JSON.stringify(payload)
    }),

  remove: (id) =>
    apiRequest(`${BASE_PATH}/${id}`, {
      method: 'DELETE'
    })
};
