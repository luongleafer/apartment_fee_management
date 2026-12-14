import api from 'services/apiConfig';
import { buildPageQuery, normalizePageResponse } from 'services/pagination';

// Billing transport per NEW_billing.md (frontend/NEW_billing.md, source of
// truth where it differs from docs/). Publish/close/obligations/payments/
// receipt/cancel are 🟢; notices and utility-bills are 🟡 planned.
// There is NO GET /payments list endpoint in NEW — detail lookup by id only.

const omitEmpty = (value) =>
  value === undefined || value === null || value === '' ? undefined : value;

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

export function listHouseholdObligations(householdId, { periodId, feeTypeId, status, page, size, sort } = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort,
    filters: { periodId, feeTypeId, status },
  });
  return api
    .get(`/households/${householdId}/obligations`, { params })
    .then((response) => normalizePageResponse(response.data, params));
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

// Flat NEW body whitelist {apartmentId, method, note?, obligationId?, periodId,
// feeTypeId, payerName?, amount}. Optional keys are omitted when
// undefined/null/''; householdId is NEVER sent; amount is integer VND.
export function createPayment(payload = {}) {
  const body = {
    apartmentId: payload.apartmentId,
    method: payload.method,
  };
  const note = omitEmpty(payload.note);
  if (note !== undefined) body.note = note;
  const obligationId = omitEmpty(payload.obligationId);
  if (obligationId !== undefined) body.obligationId = obligationId;
  body.periodId = payload.periodId;
  body.feeTypeId = payload.feeTypeId;
  const payerName = omitEmpty(payload.payerName);
  if (payerName !== undefined) body.payerName = payerName;
  body.amount = payload.amount;
  return api.post('/payments', body).then((response) => response.data);
}

export function cancelPayment(id, { reason } = {}) {
  return api
    .post(`/payments/${id}/cancel`, { reason })
    .then((response) => response.data);
}

export function getReceipt(id) {
  return api.get(`/payments/${id}`).then((response) => response.data);
}

export function getPeriodNotices(periodId, { apartmentId, onlyUnpaid, page, size, sort } = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort: sort ?? 'apartmentId,asc',
    filters: {
      apartmentId,
      onlyUnpaid: onlyUnpaid === undefined || onlyUnpaid === null ? undefined : onlyUnpaid,
    },
  });
  return api.get(`/periods/${periodId}/notices`, { params }).then((response) => response.data);
}

// Transport only (v2, 🟡 planned) — no UI.
export function createUtilityBill(periodId, payload = {}) {
  const body = {
    feeTypeId: payload.feeTypeId,
    householdId: payload.householdId,
    amount: payload.amount,
  };
  return api
    .post(`/periods/${periodId}/utility-bills`, body)
    .then((response) => response.data);
}
