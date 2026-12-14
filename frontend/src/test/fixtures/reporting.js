// Fixtures follow reporting.md response examples (non-zero values so
// rendering tests can distinguish fields).

export const summary = {
  periods: { total: 5, draft: 1, open: 3, closed: 1 },
  obligations: {
    totalCount: 120,
    paidCount: 80,
    partialCount: 15,
    unpaidCount: 25,
    overdueCount: 6,
    totalAmountDue: 60000000,
    totalAmountPaid: 42000000,
    totalAmountRemaining: 18000000,
    overdueAmountRemaining: 2500000,
  },
  payments: {
    validCount: 95,
    cancelledCount: 4,
    totalAmount: 44000000,
    mandatoryAmount: 40000000,
    voluntaryAmount: 4000000,
  },
};

export const obligationReport = {
  totalCount: 120,
  paidCount: 80,
  partialCount: 15,
  unpaidCount: 25,
  overdueCount: 6,
  totalAmountDue: 60000000,
  totalAmountPaid: 42000000,
  totalAmountRemaining: 18000000,
  overdueAmountRemaining: 2500000,
};

export const paymentReport = {
  paymentCount: 95,
  paidApartmentCount: 30,
  totalApartments: 120,
  totalAmount: 44000000,
};
