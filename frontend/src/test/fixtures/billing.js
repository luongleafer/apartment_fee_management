// Fixtures follow billing.md. GET /payments list elements match
// GET /payments/{id} (paymentDetail).

export const obligation = {
  id: 501,
  collectionPeriod: {
    id: 7,
    name: 'Đợt tháng 12/2026',
    type: 'MONTHLY',
    startDate: '2026-12-01',
    endDate: '2026-12-31',
    paymentDueDate: '2027-01-05',
  },
  feeType: { id: 4, name: 'Phí quản lý' },
  apartment: { id: 2, code: 'A-101' },
  householdId: 12,
  unitPrice: 7000,
  quantity: 85.5,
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
  payerName: 'Nguyễn Văn A',
  amount: 525000,
};

export const paymentDetail = {
  id: 1001,
  status: 'VALID',
  note: 'Nộp tại văn phòng BQT',
  method: 'CASH',
  amount: 525000,
  paidAt: '2026-12-08T09:30:00',
  payerName: 'Nguyễn Văn A',
  paidFor: {
    obligation: { id: 501, unitPrice: 7000, quantity: 75, amountDue: 525000 },
    apartment: { id: 2, code: 'A-101' },
    householdId: 12,
    feeType: { id: 4, name: 'Phí quản lý' },
    collectionPeriod: { id: 7, name: 'Đợt tháng 12/2026' },
  },
  collectedBy: { id: 3, fullName: 'Nhân viên thu phí' },
  cancelReason: null,
};

export const paymentPage = {
  content: [paymentDetail],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

export const cancelledPaymentDetail = {
  ...paymentDetail,
  status: 'CANCELLED',
  cancelReason: 'Nộp nhầm căn hộ',
};

export const partialPaymentRequest = {
  apartmentId: 2,
  method: 'TRANSFER',
  obligationId: 501,
  periodId: 7,
  feeTypeId: 4,
  amount: 300000,
};

export const voluntaryPaymentRequest = {
  apartmentId: 2,
  method: 'CASH',
  periodId: 7,
  feeTypeId: 9,
  amount: 100000,
};

export const publishResult = { periodId: 7, publishedObligations: 12 };

export const periodNoticePage = {
  content: [
    {
      collectionPeriod: {
        id: 1,
        name: 'Thu phí tháng 12/2026',
        type: 'MONTHLY',
        startDate: '2026-12-01',
        endDate: '2026-12-31',
        paymentDueDate: '2027-01-05',
        status: 'OPEN',
      },
      apartment: { id: 10, code: '1203' },
      householdId: 5,
      recipient: { fullName: 'Nguyễn Văn A', phone: '0900000001', type: 'HOUSEHOLD_HEAD' },
      items: [
        {
          obligationId: 101,
          feeType: { id: 1, name: 'Phí dịch vụ' },
          unitPrice: 7000,
          quantity: 75.5,
          amountDue: 528500,
          amountPaid: 0,
          amountRemaining: 528500,
          status: 'UNPAID',
        },
      ],
      totalAmountDue: 528500,
      totalAmountPaid: 0,
      totalAmountRemaining: 528500,
    },
  ],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};
