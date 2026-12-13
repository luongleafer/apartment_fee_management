// BOILERPLATE — M4 billing transport (Tier 1, new-files-only).
// Endpoints are 🟡 planned per docs/knowledge-base/modules/billing.md (draft;
// only POST /payments exemplified, with householdId). Shapes are GUESSED from
// the ERD/fixtures. NOT done: real-endpoint verification pending.
// ADR 0009: obligations/payments attach to APARTMENT; householdId is only a
// snapshot. Do NOT build GET /households/{id}/obligations (M4-05, Tier 3).
// Publish errors: branch on code PERIOD_ALREADY_PUBLISHED / HTTP 409 via
// parseApiError/isApiErrorCode from services/apiErrors (see PeriodActions).

import api from 'services/apiConfig';
import { buildPageQuery, normalizePageResponse } from 'services/pagination';
import { toIntegerOrNull } from 'services/feeApi';

/** Decision-7 quarantine: target scope key for POST /payments. */
export const PAYMENT_SCOPE_FIELD = 'apartmentId';

function toPaymentItem(item = {}) {
  const { obligationId, periodId, feeTypeId, amount } = item;
  const amt = toIntegerOrNull(amount);
  if (obligationId !== null && obligationId !== undefined && obligationId !== '') {
    return { obligationId: toIntegerOrNull(obligationId), amount: amt };
  }
  return { periodId: toIntegerOrNull(periodId), feeTypeId: toIntegerOrNull(feeTypeId), amount: amt };
}

/**
 * Build POST /payments body from the frozen billing.md example shape
 * {method,note,items:[{obligationId,amount}|{periodId,feeTypeId,amount}]}.
 * Scope (decision 7): apartmentId wins when present (ADR 0009 target);
 * householdId is the frozen-example fallback. Never send both.
 * If neither apartmentId nor householdId is supplied the body is scopeless
 * (no scope key) — the caller must supply one; PaymentForm blocks submit
 * in that case.
 */
export function buildCreatePaymentBody(input = {}) {
  const { apartmentId, householdId, method, note, items } = input;
  const body = {};
  if (apartmentId !== null && apartmentId !== undefined && apartmentId !== '') {
    body.apartmentId = toIntegerOrNull(apartmentId);
  } else if (householdId !== null && householdId !== undefined && householdId !== '') {
    body.householdId = toIntegerOrNull(householdId);
  }
  body.method = method;
  body.note = note === undefined ? null : note;
  body.items = Array.isArray(items) ? items.map(toPaymentItem) : [];
  return body;
}

export function listObligations({ periodId, apartmentId, feeTypeId, status, page, size, sort } = {}) {
  const params = buildPageQuery({ page, size, sort, filters: { periodId, apartmentId, feeTypeId, status } });
  return api.get('/obligations', { params }).then((r) => normalizePageResponse(r.data, params));
}

export function getObligation(id) {
  return api.get(`/obligations/${id}`).then((r) => r.data);
}

export function publishPeriod(id) {
  return api.post(`/periods/${id}/publish`).then((r) => r.data);
}

export function closePeriod(id) {
  return api.post(`/periods/${id}/close`).then((r) => r.data);
}

export function listPayments({ periodId, apartmentId, householdId, status, page, size, sort } = {}) {
  const params = buildPageQuery({ page, size, sort, filters: { periodId, apartmentId, householdId, status } });
  return api.get('/payments', { params }).then((r) => normalizePageResponse(r.data, params));
}

export function getReceipt(id) {
  return api.get(`/payments/${id}/receipt`).then((r) => r.data);
}

export function getPeriodNotices(periodId) {
  return api.get(`/periods/${periodId}/notices`).then((r) => r.data);
}

export function createPayment(payload = {}) {
  return api.post('/payments', buildCreatePaymentBody(payload)).then((r) => r.data);
}

/** Cancel body is exactly {cancelReason}. */
export function cancelPayment(id, { cancelReason } = {}) {
  return api.post(`/payments/${id}/cancel`, { cancelReason }).then((r) => r.data);
}
