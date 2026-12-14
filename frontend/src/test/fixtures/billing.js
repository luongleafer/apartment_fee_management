// Billing fixtures built from docs/knowledge-base/03-erd.md and
// modules/billing.md (baseline 2026-12-09). `paymentRequest` is copied from
// the documented `POST /payments` example; receipt/notice fields are still
// TODO in the module doc, so they are not invented here.

export const obligation = {
  id: 501,
  periodId: 7,
  householdId: 12,
  feeTypeId: 4,
  quantity: 85.5,
  unitPrice: 7000,
  amountDue: 598500,
  amountPaid: 0,
  status: 'UNPAID',
};

export const obligationPage = {
  content: [obligation],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const paymentRequest = {
  householdId: 12,
  method: 'CASH',
  note: 'Nộp tại văn phòng BQT',
  items: [
    { obligationId: 501, amount: 525000 },
    { obligationId: 502, amount: 300000 },
    { periodId: 7, feeTypeId: 4, amount: 100000 },
  ],
};

export const payment = {
  id: 1001,
  obligationId: 501,
  householdId: 12,
  periodId: 7,
  feeTypeId: 4,
  amount: 525000,
  method: 'CASH',
  note: 'Nộp tại văn phòng BQT',
  paidAt: '2026-12-08T09:30:00',
  collectedBy: 3,
  status: 'VALID',
  cancelReason: null,
};

export const paymentDetail = {
  id: 1001,
  status: 'VALID',
  note: 'Nộp tại văn phòng BQT',
  method: 'CASH',
  amount: 525000,
  paidAt: '2026-12-08T09:30:00',
  payer: { name: 'Nguyễn Văn A' },
  paidFor: {
    obligation: { id: 501, unitPrice: 7000, quantity: 75, total: 525000 },
    apartment: { id: 2, code: 'A-101', floor: 1 },
    feeType: { id: 4, name: 'Phí quản lý' },
    collectionPeriod: { id: 7, name: 'Đợt tháng 12/2026' },
  },
  collectedBy: { id: 3, fullName: 'Nhân viên thu phí' },
};

export const paymentPage = {
  content: [payment],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const partialPaymentRequest = {
  householdId: 12,
  method: 'TRANSFER',
  note: null,
  items: [{ obligationId: 501, amount: 300000 }],
};
