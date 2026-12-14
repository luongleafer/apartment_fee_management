// Fee fixtures built from docs/knowledge-base/03-erd.md and modules/fee.md
// (examples documented in fee.md API section; mandatory vs voluntary is
// derived from calcMethod — VOLUNTARY is voluntary, fee.md:7 — there is no
// separate category field).

export const feeType = {
  id: 4,
  name: 'Phí quản lý',
  calcMethod: 'PER_M2',
  unitPrice: 7000,
  isActive: true,
};

export const feeTypePage = {
  content: [feeType],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const voluntaryFeeType = {
  id: 5,
  name: 'Quỹ vì người nghèo',
  calcMethod: 'VOLUNTARY',
  unitPrice: 0,
  isActive: true,
};

export const period = {
  id: 7,
  name: 'Tháng 12/2026',
  type: 'MONTHLY',
  startDate: '2026-12-01',
  endDate: '2026-12-31',
  paymentDueDate: '2026-12-31',
  status: 'DRAFT',
};

export const periodPage = {
  content: [period],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

// PATCH /periods/{id}/fees request row (fee.md:320-329).
export const periodFee = {
  fees: [{ feeTypeId: 4, overrideUnitPrice: 7000, action: 'update' }],
};
