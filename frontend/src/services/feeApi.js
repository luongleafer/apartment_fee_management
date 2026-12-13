// BOILERPLATE — M3 fee/period transport (Tier 1, new-files-only).
// Endpoints are 🟡 planned per docs/knowledge-base/modules/fee.md (paths only,
// zero documented DTO fields). Request/response shapes below are GUESSED from
// docs/knowledge-base/03-erd.md and test/fixtures/fee.js. This is NOT done:
// real-endpoint verification is pending until the backend contract lands.
// Every guessed field is quarantined in this file (toFeeTypeBody/toPeriodBody).

import api from 'services/apiConfig';
import { buildPageQuery, normalizePageResponse } from 'services/pagination';

export function toIntegerOrNull(value) {
  if (value === null || value === undefined || value === '') return null;
  const number = typeof value === 'string' ? Number(value.trim()) : Number(value);
  return Number.isInteger(number) ? number : null;
}

/** Whitelist a fee-type body: {name,category,calcMethod,unitPrice,active}. */
export function toFeeTypeBody({ name, category, calcMethod, unitPrice, active } = {}) {
  return {
    name: typeof name === 'string' ? name.trim() : name,
    category,
    calcMethod,
    unitPrice: toIntegerOrNull(unitPrice),
    active: active === undefined ? undefined : Boolean(active),
  };
}

/** Whitelist a period body; periodFees items exactly {feeTypeId,unitPriceOverride}. */
export function toPeriodBody({ name, type, startDate, endDate, dueDate, periodFees } = {}) {
  const fees = Array.isArray(periodFees)
    ? periodFees.map(({ feeTypeId, unitPriceOverride }) => ({
        feeTypeId: toIntegerOrNull(feeTypeId),
        unitPriceOverride: toIntegerOrNull(unitPriceOverride), // empty -> null
      }))
    : [];
  return { name, type, startDate, endDate, dueDate, periodFees: fees };
}

export function listFeeTypes({ keyword, category, active, page, size, sort } = {}) {
  const params = buildPageQuery({ page, size, sort, filters: { keyword, category, active } });
  return api.get('/fee-types', { params }).then((r) => normalizePageResponse(r.data, params));
}

export function createFeeType(payload = {}) {
  return api.post('/fee-types', toFeeTypeBody(payload)).then((r) => r.data);
}

export function updateFeeType(id, payload = {}) {
  return api.put(`/fee-types/${id}`, toFeeTypeBody(payload)).then((r) => r.data);
}

/** No DELETE for fee types: deactivation is an update with active:false. */
export function deactivateFeeType(id, current = {}) {
  return updateFeeType(id, { ...current, active: false });
}

export function listPeriods({ keyword, type, status, page, size, sort } = {}) {
  const params = buildPageQuery({ page, size, sort, filters: { keyword, type, status } });
  return api.get('/periods', { params }).then((r) => normalizePageResponse(r.data, params));
}

export function getPeriod(id) {
  return api.get(`/periods/${id}`).then((r) => r.data);
}

export function createPeriod(payload = {}) {
  return api.post('/periods', toPeriodBody(payload)).then((r) => r.data);
}

export function updatePeriod(id, payload = {}) {
  return api.put(`/periods/${id}`, toPeriodBody(payload)).then((r) => r.data);
}
