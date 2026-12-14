import { billing } from 'test/fixtures';
import {
  normalizePaymentItems, remainingForObligation, validatePaymentItems,
} from './paymentValidation';

const byId = { [billing.obligation.id]: billing.obligation }; // due 598500, paid 0

describe('paymentValidation', () => {
  it('remainingForObligation = amountDue - amountPaid, floored at 0', () => {
    expect(remainingForObligation(billing.obligation)).toBe(598500);
    expect(remainingForObligation({ amountDue: 100, amountPaid: 150 })).toBe(0);
    expect(remainingForObligation(null)).toBe(0);
  });

  it('normalizePaymentItems coerces amounts to integers, rejects non-int', () => {
    const [a, b, c] = normalizePaymentItems([
      { obligationId: 501, amount: '1000' },
      { obligationId: 501, amount: 1.5 },
      { obligationId: 501, amount: '' },
    ]);
    expect(a.amount).toBe(1000);
    expect(Number.isNaN(b.amount)).toBe(true);
    expect(Number.isNaN(c.amount)).toBe(true);
  });

  it('empty items -> error', () => {
    expect(validatePaymentItems([], byId).length).toBeGreaterThan(0);
    expect(validatePaymentItems(undefined, byId)[0].code).toBe('EMPTY_ITEMS');
  });

  it('positive-integer rule', () => {
    expect(validatePaymentItems([{ obligationId: 501, amount: 0 }], byId).length).toBeGreaterThan(0);
    expect(validatePaymentItems([{ obligationId: 501, amount: -5 }], byId).length).toBeGreaterThan(0);
    expect(validatePaymentItems([{ obligationId: 501, amount: 100 }], byId)).toEqual([]);
  });

  it('obligation item may carry periodId/feeTypeId (billing.md:361-366: fields must correspond)', () => {
    expect(validatePaymentItems([{ obligationId: 501, periodId: 7, feeTypeId: 4, amount: 100 }], byId)).toEqual([]);
    expect(validatePaymentItems([{ obligationId: 501, periodId: 0, feeTypeId: 0, amount: 100 }], byId)).toEqual([]);
  });

  it('voluntary item needs periodId+feeTypeId, no obligationId, uncapped', () => {
    expect(validatePaymentItems([{ periodId: 7, feeTypeId: 4, amount: 999999999 }], byId)).toEqual([]);
    const errs = validatePaymentItems([{ periodId: 7, amount: 100 }], byId);
    expect(errs.length).toBeGreaterThan(0);
  });

  it('overpayment: amount > remaining -> OVERPAYMENT', () => {
    const errs = validatePaymentItems([{ obligationId: 501, amount: 598501 }], byId);
    expect(errs.some((e) => e.code === 'OVERPAYMENT')).toBe(true);
    expect(errs[0].message).toMatch(/nộp thừa/i);
  });

  it('duplicate obligation items summed vs remaining', () => {
    const errs = validatePaymentItems([
      { obligationId: 501, amount: 400000 },
      { obligationId: 501, amount: 400000 },
    ], byId);
    expect(errs.some((e) => e.code === 'OVERPAYMENT')).toBe(true);
  });

  it('partial amount within remaining is valid', () => {
    expect(validatePaymentItems([{ obligationId: 501, amount: 300000 }], byId)).toEqual([]);
  });

  it('non-integer id normalizes to null and fails shape validation', () => {
    const [item] = normalizePaymentItems([{ obligationId: 'abc', amount: 100 }]);
    expect(item.obligationId).toBeNull();
    const errs = validatePaymentItems([{ obligationId: 'abc', amount: 100 }], byId);
    expect(errs.some((e) => e.code === 'INVALID_ITEM_SHAPE')).toBe(true);
  });

  it('unknown obligation -> UNKNOWN_OBLIGATION only when a map was provided', () => {
    const errs = validatePaymentItems([{ obligationId: 999, amount: 100 }], byId);
    expect(errs.some((e) => e.code === 'UNKNOWN_OBLIGATION')).toBe(true);
    // Empty/absent map: no cap knowledge, so no unknown-obligation error.
    expect(validatePaymentItems([{ obligationId: 999, amount: 100 }], {})).toEqual([]);
    expect(validatePaymentItems([{ obligationId: 999, amount: 100 }])).toEqual([]);
  });
});
