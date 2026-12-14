import api from 'services/apiConfig';

// Lists are returned as plain arrays by the backend. Some endpoints wrap the
// payload in { data: [...] }, so unwrap defensively.
const unwrap = (response) => response.data?.data ?? response.data;

const fetchList = (filters, basePath, filterPath) => {
  const hasFilters = filters && Object.keys(filters).length > 0;
  return api
    .get(
      hasFilters ? filterPath : basePath,
      hasFilters ? { params: filters } : undefined,
    )
    .then(unwrap);
};

/**
 * Pure transport functions for admin resources.
 * These must not import Chakra, show toasts, or mutate React state.
 * Components/hooks own UI concerns.
 */

// Account administration moved to services/identityApi.js (/admin/users*);
// the legacy usersApi (delete/batch/notify/resident-info) is removed (M1-18).

export const billsApi = {
  list: (filters) => fetchList(filters, '/admin/bills', '/bills/filter'),
  view: (id) =>
    api.get(`/admin/bills/${id}`).then((response) => response.data),
  create: (payload) =>
    api.post('/admin/bills', payload).then((response) => response.data),
  update: (id, payload) =>
    api.put(`/admin/bills/edit/${id}`, payload).then((response) => response.data),
  remove: (id) =>
    api.delete(`/admin/bills/${id}`).then((response) => response.data),
  confirmPayment: (id) =>
    api
      .post(`/admin/bills/${id}/confirm-payment`)
      .then((response) => response.data),
  batchUpdateStatus: ({ ids, status }) =>
    api
      .post('/bills/batch-update-status', { ids, status })
      .then((response) => response.data),
  exportFile: () =>
    api
      .get('/admin/export/bills', { responseType: 'blob' })
      .then((response) => response.data),
};

// Apartment transport moved to services/residenceApi.js (/apartments*,
// /apartment-owners/* per residence.md, M2-01, including the M2-05 Excel
// export); the legacy apartmentsApi (/apartments/list,
// /admin/apartment-list/*, batch status, export) is removed.

const adminApi = { billsApi };

export default adminApi;
