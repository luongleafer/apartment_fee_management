import { billing } from 'test/fixtures';
import { remainingForObligation, validateSinglePayment } from './paymentValidation';

const byId = { [billing.obligation.id]: billing.obligation }; // due 598500

const base = { apartmentId: 2, periodId: 7, feeTypeId: 4, method: 'CASH', amount: 100000 };

describe('paymentValidation (single payment)', () => {
  it('remainingForObligation = amountDue - amountPaid, floored at 0', () => {
    expect(remainingForObligation(billing.obligation)).toBe(598500);
    expect(remainingForObligation({ amountDue: 100, amountPaid: 150 })).toBe(0);
    expect(remainingForObligation(null)).toBe(0);
  });

  it('valid obligation payment passes', () => {
    expect(validateSinglePayment({ ...base, obligationId: 501 }, byId)).toEqual([]);
  });

  it('voluntary payment without obligationId passes (uncapped)', () => {
    expect(validateSinglePayment({ ...base, amount: 999999999 }, byId)).toEqual([]);
    expect(validateSinglePayment({ ...base, feeTypeId: 9, amount: 999999999 })).toEqual([]);
  });

  it('requires apartmentId/periodId/feeTypeId/method', () => {
    const errs = validateSinglePayment({ method: 'CASH', amount: 100 });
    expect(errs.map((e) => e.field)).toEqual(expect.arrayContaining(['apartmentId', 'periodId', 'feeTypeId']));
    expect(validateSinglePayment({ ...base, method: 'CARD' }).some((e) => e.field === 'method')).toBe(true);
  });

  it('amount must be a positive integer', () => {
    expect(validateSinglePayment({ ...base, amount: 0 }).length).toBeGreaterThan(0);
    expect(validateSinglePayment({ ...base, amount: -5 }).length).toBeGreaterThan(0);
    expect(validateSinglePayment({ ...base, amount: 1.5 }).length).toBeGreaterThan(0);
    expect(validateSinglePayment({ ...base, amount: '' }).length).toBeGreaterThan(0);
  });

  it('overpayment vs remaining when obligation known', () => {
    const errs = validateSinglePayment({ ...base, obligationId: 501, amount: 598501 }, byId);
    expect(errs.some((e) => e.code === 'OVERPAYMENT')).toBe(true);
    expect(errs[0].message).toMatch(/nộp thừa/i);
    expect(validateSinglePayment({ ...base, obligationId: 501, amount: 300000 }, byId)).toEqual([]);
  });

  it('unknown obligation flagged only when a map was provided', () => {
    expect(validateSinglePayment({ ...base, obligationId: 999 }, byId).some((e) => e.code === 'UNKNOWN_OBLIGATION')).toBe(true);
    expect(validateSinglePayment({ ...base, obligationId: 999 })).toEqual([]);
  });
});
