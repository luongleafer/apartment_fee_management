import api from 'services/apiConfig';
import { buildPageQuery, normalizePageResponse } from 'services/pagination';

// Billing transport per docs/knowledge-base/modules/billing.md.
// Publish/close/obligations/payments/receipt/cancel are 🟢; notices and
// utility-bills are planned. GET /payments list is implemented by the
// backend (PaymentController, isAuthenticated) per billing.md GET /payments.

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

// GET /payments list (backend PaymentController.list; billing.md
// "GET /payments"). Whitelist only: periodId, periodType, feeTypeId,
// feeTypeCalcMethod, paidFrom, paidTo, apartmentId, status (planned in
// billing.md for reporting reconciliation; omitted when not given) +
// page/size/sort. Elements have the same shape as GET /payments/{id}.
export function listPayments({
  periodId,
  periodType,
  feeTypeId,
  feeTypeCalcMethod,
  paidFrom,
  paidTo,
  apartmentId,
  status,
  page,
  size,
  sort,
} = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort,
    filters: { periodId, periodType, feeTypeId, feeTypeCalcMethod, paidFrom, paidTo, apartmentId, status },
  });
  return api.get('/payments', { params }).then((response) =>
    normalizePageResponse(response.data, params),
  );
}

// 🟡 MOCK until backend GET /periods/{id}/notices lands (per
// 05-frontend-guide planned rule): returns doc-shaped data (billing.md
// "GET /periods/{id}/notices" example) WITHOUT calling HTTP. Filtered by
// apartmentId / onlyUnpaid (default true) and paginated by page/size;
// the result passes through normalizePageResponse like a real page.
function mockPeriodNotices(periodId) {
  const collectionPeriod = {
    id: periodId,
    name: 'Thu phí tháng 12/2026',
    type: 'MONTHLY',
    startDate: '2026-12-01',
    endDate: '2026-12-31',
    paymentDueDate: '2027-01-05',
    status: 'OPEN',
  };
  const notice = (apartment, householdId, recipient, items) => {
    const totalAmountDue = items.reduce((sum, item) => sum + item.amountDue, 0);
    const totalAmountPaid = items.reduce((sum, item) => sum + item.amountPaid, 0);
    return {
      collectionPeriod,
      apartment,
      householdId,
      recipient,
      items,
      totalAmountDue,
      totalAmountPaid,
      totalAmountRemaining: totalAmountDue - totalAmountPaid,
    };
  };
  const item = (obligationId, feeType, unitPrice, quantity, amountDue, amountPaid, status) => ({
    obligationId,
    feeType,
    unitPrice,
    quantity,
    amountDue,
    amountPaid,
    amountRemaining: amountDue - amountPaid,
    status,
  });
  return [
    notice(
      { id: 10, code: '1203' },
      5,
      { fullName: 'Nguyễn Văn A', phone: '0900000001', type: 'HOUSEHOLD_HEAD' },
      [item(101, { id: 1, name: 'Phí dịch vụ' }, 7000, 75.5, 528500, 0, 'UNPAID')],
    ),
    notice(
      { id: 11, code: '1204' },
      6,
      { fullName: 'Trần Thị B', phone: '0900000002', type: 'HOUSEHOLD_HEAD' },
      [
        item(102, { id: 1, name: 'Phí dịch vụ' }, 7000, 60, 420000, 200000, 'PARTIAL'),
        item(103, { id: 4, name: 'Phí quản lý' }, 7000, 60, 420000, 0, 'UNPAID'),
      ],
    ),
    notice(
      { id: 12, code: '1205' },
      7,
      { fullName: 'Lê Văn C', phone: '0900000003', type: 'PRIMARY_OWNER' },
      [item(104, { id: 1, name: 'Phí dịch vụ' }, 7000, 50, 350000, 350000, 'PAID')],
    ),
  ];
}

export function getPeriodNotices(periodId, { apartmentId, onlyUnpaid, page, size, sort } = {}) {
  void sort; // mock rows are pre-sorted by apartmentId,asc (the only documented sort)
  const params = buildPageQuery({
    page,
    size,
    sort: sort ?? 'apartmentId,asc',
    filters: {
      apartmentId,
      onlyUnpaid: onlyUnpaid === undefined || onlyUnpaid === null ? undefined : onlyUnpaid,
    },
  });
  const unpaidOnly = params.onlyUnpaid === undefined ? true : params.onlyUnpaid === true || params.onlyUnpaid === 'true';
  let rows = [...mockPeriodNotices(periodId)].sort((a, b) => a.apartment.id - b.apartment.id);
  if (params.apartmentId !== undefined) {
    rows = rows.filter((row) => row.apartment.id === Number(params.apartmentId));
  }
  if (unpaidOnly) {
    rows = rows.filter((row) => row.totalAmountRemaining > 0);
  }
  const pageNum = params.page;
  const pageSize = params.size;
  const content = rows.slice(pageNum * pageSize, pageNum * pageSize + pageSize);
  return Promise.resolve(normalizePageResponse(
    { content, page: pageNum, size: pageSize, totalElements: rows.length, totalPages: Math.ceil(rows.length / pageSize) },
    params,
  ));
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
