import api from 'services/apiConfig';
import { buildPageQuery, normalizePageResponse } from 'services/pagination';

export function listObligations({
  periodId,
  apartmentId,
  feeTypeId,
  status,
  page,
  size,
  sort,
} = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort,
    filters: { periodId, apartmentId, feeTypeId, status },
  });
  return api.get('/obligations', { params }).then((response) =>
    normalizePageResponse(response.data, params),
  );
}

export function getObligation(id) {
  return api.get(`/obligations/${id}`).then((response) => response.data);
}

export function publishPeriod(id) {
  return api.post(`/periods/${id}/publish`).then((response) => response.data);
}

export function closePeriod(id) {
  return api.post(`/periods/${id}/close`).then((response) => response.data);
}

export function listPayments({ page, size, sort } = {}) {
  const params = buildPageQuery({ page, size, sort });
  return api.get('/payments', { params }).then((response) =>
    normalizePageResponse(response.data, params),
  );
}

export function getReceipt(id) {
  return api.get(`/payments/${id}`).then((response) => response.data);
}

export function getPeriodNotices(periodId) {
  return api.get(`/periods/${periodId}/notices`).then((response) => response.data);
}

