import { apiRequest } from './client';

const BASE_PATH = '/api/technicians';

export const techniciansApi = {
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

  remove: (id) =>
    apiRequest(`${BASE_PATH}/${id}`, {
      method: 'DELETE'
    }),

  recommend: (requestId) =>
    apiRequest(`${BASE_PATH}/recommend`, {
      method: 'POST',
      body: JSON.stringify({ requestId })
    }),

  createLogin: (id, password) =>
    apiRequest(`${BASE_PATH}/${id}/login`, {
      method: 'POST',
      body: JSON.stringify({ password })
    }),

  updateAvailability: (id, availability) =>
    apiRequest(`${BASE_PATH}/${id}/availability`, {
      method: 'PUT',
      body: JSON.stringify({ availability })
    }),

  updateAccountStatus: (id, enabled) =>
    apiRequest(`${BASE_PATH}/${id}/account-status`, {
      method: 'PUT',
      body: JSON.stringify({ enabled })
    })
};
