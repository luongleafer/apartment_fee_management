// Request fixtures follow the documented flat POST /payments body
// (billing.md:336-366). Of the response fixtures, only paymentDetail
// follows the documented GET /payments/{id} shape (billing.md:394-458);
// the flat `payment` fixture is the provisional, undocumented
// GET /payments list row. The POST /payments contract is documented
// (apartmentId, billing.md:342) but still planned (yellow); the
// submit path is simply not implemented in the frontend yet.

export const obligation = {
  id: 501,
  collectionPeriod: { id: 7, name: 'Đợt tháng 12/2026' },
  feeType: { id: 4, name: 'Phí quản lý' },
  apartment: { id: 2, code: 'A-101' },
  periodId: 7,
  apartmentId: 2,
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
  apartmentId: 2,
  method: 'CASH',
  note: 'Nộp tại văn phòng BQT',
  obligationId: 501,
  periodId: 7,
  feeTypeId: 4,
  amount: 525000,
};

export const payment = {
  id: 1001,
  obligationId: 501,
  apartmentId: 2,
  householdId: 12,
  payerName: 'Nguyễn Văn A',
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
  apartmentId: 2,
  householdId: 12,
  payerName: 'Nguyễn Văn A',
  status: 'VALID',
  note: 'Nộp tại văn phòng BQT',
  method: 'CASH',
  amount: 525000,
  paidAt: '2026-12-08T09:30:00',
  paidFor: {
    obligation: { id: 501, unitPrice: 7000, quantity: 75, amountDue: 525000 },
    householdId: 12,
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
  apartmentId: 2,
  method: 'TRANSFER',
  note: null,
  obligationId: 501,
  periodId: 7,
  feeTypeId: 4,
  amount: 300000,
};
