// Fee fixtures built from docs/knowledge-base/03-erd.md and modules/fee.md
// (baseline 2026-12-09). The module still marks request/response examples as
// TODO, so these are shape fixtures only.

export const feeType = {
  id: 4,
  name: 'Phí quản lý',
  category: 'MANDATORY',
  calcMethod: 'PER_M2',
  unitPrice: 7000,
  active: true,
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
  category: 'VOLUNTARY',
  calcMethod: 'VOLUNTARY',
  unitPrice: 0,
  active: true,
};

export const period = {
  id: 7,
  name: 'Tháng 12/2026',
  type: 'MONTHLY',
  startDate: '2026-12-01',
  endDate: '2026-12-31',
  dueDate: '2026-12-31',
  status: 'DRAFT',
};

export const periodPage = {
  content: [period],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const periodFee = {
  periodId: 7,
  feeTypeId: 4,
  unitPriceOverride: null,
};
