import { apiRequest } from './client';

const BASE_PATH = '/api/users';

export const usersApi = {
  getAll: () => apiRequest(BASE_PATH),

  create: (payload) =>
    apiRequest(BASE_PATH, {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  update: (id, payload) =>
    apiRequest(`${BASE_PATH}/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload)
    })
};
