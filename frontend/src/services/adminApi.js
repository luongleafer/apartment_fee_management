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

export const usersApi = {
  list: (filters) => fetchList(filters, '/admin/users', '/residents/admin/filter'),
  view: (id) =>
    api.get(`/admin/users/resident-info/${id}`).then((response) => response.data),
  editDetail: (id) =>
    api.get(`/admin/users/edit/${id}`).then((response) => response.data.resident),
  create: (payload) =>
    api.post('/admin/users/add', payload).then((response) => response.data),
  update: (id, payload) =>
    api.post(`/admin/users/edit/${id}`, payload).then((response) => response.data),
  remove: (id) =>
    api.post(`/admin/users/delete/${id}`).then((response) => response.data),
  activate: (id) =>
    api.post(`/admin/users/activate/${id}`).then((response) => response.data),
  deactivate: (id) =>
    api.post(`/admin/users/deactivate/${id}`).then((response) => response.data),
  batchActivate: (ids) =>
    api
      .post('/admin/users/batch/activate', { ids })
      .then((response) => response.data),
  batchDelete: (ids) =>
    api
      .post('/admin/users/batch/delete', { ids })
      .then((response) => response.data),
  notify: ({ ids, message }) =>
    api
      .post('/admin/users/batch/notify', { ids, message })
      .then((response) => response.data),
  exportFile: () =>
    api
      .get('/export/users', { responseType: 'blob' })
      .then((response) => response.data),
};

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

export const apartmentsApi = {
  list: (filters) => fetchList(filters, '/apartments/list', '/apartments/filter'),
  viewResidents: (id) =>
    api
      .get(`/admin/apartment-list/residents/${id}`)
      .then((response) => response.data),
  editDetail: (id) =>
    api
      .get(`/admin/apartment-list/edit-apartment/${id}`)
      .then((response) => response.data),
  create: (payload) =>
    api
      .post('/admin/apartment-list/add-apartment', payload)
      .then((response) => response.data),
  update: (payload) =>
    api
      .post('/admin/apartment-list/edit-apartment', payload)
      .then((response) => response.data),
  remove: (id) =>
    api
      .delete(`/admin/apartment-list/delete/${id}`)
      .then((response) => response.data),
  batchUpdateStatus: ({ ids, status }) =>
    api
      .post('/apartments/batch-update-status', { ids, status })
      .then((response) => response.data),
  exportFile: () =>
    api
      .get('/export/apartments', { responseType: 'blob' })
      .then((response) => response.data),
};

const adminApi = { usersApi, billsApi, apartmentsApi };

export default adminApi;
