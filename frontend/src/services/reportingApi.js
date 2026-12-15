import api from 'services/apiConfig';
import { buildQueryParams } from 'services/pagination';
import { parseContentDispositionFilename } from 'services/residenceApi';

// Reporting transport per docs/knowledge-base/modules/reporting.md (🟢).
// Read-only: summary/obligation/payment aggregates + Excel exports.
// No page/size/sort is ever sent to /reports/*; params are whitelisted by
// destructuring and empty values omitted via buildQueryParams (false
// booleans are sent as false, which the backend treats as the default).

const toIdValue = (value) => {
  if (value === '' || value === null || value === undefined) return value;
  const number = Number(value);
  return Number.isNaN(number) ? value : number;
};

const toBool = (value) => {
  if (value === true || value === 'true') return true;
  if (value === false || value === 'false') return false;
  return undefined;
};

function obligationParams({ periodId, feeTypeId, apartmentId, status, unpaidOnly, overdue } = {}) {
  return buildQueryParams({
    periodId: toIdValue(periodId),
    feeTypeId: toIdValue(feeTypeId),
    apartmentId: toIdValue(apartmentId),
    status,
    unpaidOnly: toBool(unpaidOnly),
    overdue: toBool(overdue),
  });
}

function paymentParams({ periodId, periodType, feeTypeId, feeTypeCalcMethod, paidFrom, paidTo, apartmentId } = {}) {
  return buildQueryParams({
    periodId: toIdValue(periodId),
    periodType,
    feeTypeId: toIdValue(feeTypeId),
    feeTypeCalcMethod,
    paidFrom,
    paidTo,
    apartmentId: toIdValue(apartmentId),
  });
}

export function getReportSummary() {
  return api.get('/reports/summary').then((response) => response.data);
}

export function getObligationReport(filters = {}) {
  return api
    .get('/reports/obligations', { params: obligationParams(filters) })
    .then((response) => response.data);
}

export function getPaymentReport(filters = {}) {
  return api
    .get('/reports/payments', { params: paymentParams(filters) })
    .then((response) => response.data);
}

export async function exportObligationReport(filters = {}) {
  const response = await api.get('/reports/obligations/export', {
    params: { ...obligationParams(filters), format: 'xlsx' },
    responseType: 'blob',
  });
  return {
    blob: response.data,
    filename: parseContentDispositionFilename(
      response.headers?.['content-disposition'],
      'obligations.xlsx',
    ),
  };
}

export async function exportPaymentReport(filters = {}) {
  const response = await api.get('/reports/payments/export', {
    params: { ...paymentParams(filters), format: 'xlsx' },
    responseType: 'blob',
  });
  return {
    blob: response.data,
    filename: parseContentDispositionFilename(
      response.headers?.['content-disposition'],
      'payments.xlsx',
    ),
  };
}
