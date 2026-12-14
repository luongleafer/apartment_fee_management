import api from 'services/apiConfig';
import { buildPageQuery, normalizePageResponse } from 'services/pagination';

export function toIntegerOrNull(value) {
  if (value === null || value === undefined || value === '') return null;
  const number = typeof value === 'string' ? Number(value.trim()) : Number(value);
  return Number.isInteger(number) ? number : null;
}

function definedFields(value, fields) {
  return fields.reduce((body, field) => {
    if (value[field] !== undefined) body[field] = value[field];
    return body;
  }, {});
}

/** POST/PATCH /fee-types fields from fee.md. */
export function toFeeTypeBody(payload = {}) {
  const body = definedFields(payload, ['name', 'calcMethod', 'unitPrice', 'isActive']);
  if (typeof body.name === 'string') body.name = body.name.trim();
  if (body.unitPrice !== undefined) body.unitPrice = toIntegerOrNull(body.unitPrice);
  return body;
}

/** POST/PATCH /periods fields from fee.md; period fees have their own endpoint. */
export function toPeriodBody(payload = {}) {
  return definedFields(payload, [
    'name',
    'type',
    'startDate',
    'endDate',
    'paymentDueDate',
  ]);
}

export function toPeriodFeesBody(fees = []) {
  return {
    fees: fees.map(({ feeTypeId, overrideUnitPrice, action }) => {
      const fee = { feeTypeId: toIntegerOrNull(feeTypeId) };
      if (action !== undefined) fee.action = action;
      if (action !== 'delete' && overrideUnitPrice !== undefined && overrideUnitPrice !== null && overrideUnitPrice !== '') {
        fee.overrideUnitPrice = toIntegerOrNull(overrideUnitPrice);
      }
      return fee;
    }),
  };
}

export function listFeeTypes({ name, calcMethod, active, page, size, sort } = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort,
    filters: { name, calcMethod, active },
  });
  return api.get('/fee-types', { params }).then((response) =>
    normalizePageResponse(response.data, params),
  );
}

export function getFeeType(id) {
  return api.get(`/fee-types/${id}`).then((response) => response.data);
}

export function createFeeType(payload = {}) {
  const body = toFeeTypeBody(payload);
  delete body.isActive;
  return api.post('/fee-types', body).then((response) => response.data);
}

export function updateFeeType(id, payload = {}) {
  return api.patch(`/fee-types/${id}`, toFeeTypeBody(payload)).then((response) => response.data);
}

/** Fee types are deactivated through PATCH; there is no delete endpoint. */
export function deactivateFeeType(id) {
  return updateFeeType(id, { isActive: false });
}

export function listPeriods({ type, status, page, size, sort } = {}) {
  const params = buildPageQuery({ page, size, sort, filters: { type, status } });
  return api.get('/periods', { params }).then((response) =>
    normalizePageResponse(response.data, params),
  );
}

export function getPeriod(id) {
  return api.get(`/periods/${id}`).then((response) => response.data);
}

export function getPeriodFees(id) {
  return api.get(`/periods/${id}/fees`).then((response) => response.data);
}

export function createPeriod(payload = {}) {
  return api.post('/periods', toPeriodBody(payload)).then((response) => response.data);
}

export function updatePeriod(id, payload = {}) {
  return api.patch(`/periods/${id}`, toPeriodBody(payload)).then((response) => response.data);
}

export function updatePeriodFees(id, fees = []) {
  return api.patch(`/periods/${id}/fees`, toPeriodFeesBody(fees)).then((response) => response.data);
}
