import api from 'services/apiConfig';
import { billing } from 'test/fixtures';
import {
  buildCreatePaymentBody, cancelPayment, closePeriod, createPayment,
  getObligation, listObligations, publishPeriod,
} from './billingApi';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), put: jest.fn() },
}));

describe('billingApi', () => {
  beforeEach(() => jest.clearAllMocks());

  it('listObligations sends filters and normalizes', async () => {
    api.get.mockResolvedValue({ data: billing.obligationPage });
    await expect(listObligations({ periodId: 7, apartmentId: 2, status: 'UNPAID', page: 0, size: 20 })).resolves.toEqual(billing.obligationPage);
    expect(api.get).toHaveBeenCalledWith('/obligations', { params: { page: 0, size: 20, periodId: 7, apartmentId: 2, status: 'UNPAID' } });
  });

  it('getObligation calls GET /obligations/{id}', async () => {
    api.get.mockResolvedValue({ data: billing.obligation });
    await getObligation(501);
    expect(api.get).toHaveBeenCalledWith('/obligations/501');
  });

  it('publish/close POST with no body', async () => {
    api.post.mockResolvedValue({ data: {} });
    await publishPeriod(7);
    await closePeriod(7);
    expect(api.post).toHaveBeenCalledWith('/periods/7/publish');
    expect(api.post).toHaveBeenLastCalledWith('/periods/7/close');
    api.post.mock.calls.forEach((c) => expect(c).toHaveLength(1));
  });

  it('buildCreatePaymentBody: apartmentId wins, householdId dropped when both', () => {
    const body = buildCreatePaymentBody({
      apartmentId: 2, householdId: 12, method: 'CASH', note: 'x', stray: 1,
      items: [{ obligationId: 501, amount: 100, periodId: 9, stray: 2 }],
    });
    expect(body).toEqual({ apartmentId: 2, method: 'CASH', note: 'x', items: [{ obligationId: 501, amount: 100 }] });
    expect(body).not.toHaveProperty('householdId');
  });

  it('buildCreatePaymentBody: householdId fallback when only it present', () => {
    const body = buildCreatePaymentBody({ householdId: 12, method: 'TRANSFER', note: null, items: [{ periodId: 7, feeTypeId: 4, amount: 1000, obligationId: null }] });
    expect(body.householdId).toBe(12);
    expect(body).not.toHaveProperty('apartmentId');
    expect(body.items[0]).toEqual({ periodId: 7, feeTypeId: 4, amount: 1000 });
  });

  it('buildCreatePaymentBody whitelists voluntary items exactly', () => {
    const body = buildCreatePaymentBody({ apartmentId: 2, method: 'CASH', items: [{ periodId: 7, feeTypeId: 4, amount: '5000', extra: 'drop' }] });
    expect(body.items).toEqual([{ periodId: 7, feeTypeId: 4, amount: 5000 }]);
  });

  it('createPayment posts built body', async () => {
    api.post.mockResolvedValue({ data: billing.payment });
    await createPayment({ apartmentId: 2, householdId: 12, method: 'CASH', note: null, items: [{ obligationId: 501, amount: 300000 }] });
    expect(api.post).toHaveBeenCalledWith('/payments', { apartmentId: 2, method: 'CASH', note: null, items: [{ obligationId: 501, amount: 300000 }] });
  });

  it('cancelPayment body is exactly {cancelReason}', async () => {
    api.post.mockResolvedValue({ data: {} });
    await cancelPayment(1001, { cancelReason: 'wrong amount', stray: 1 });
    expect(api.post).toHaveBeenCalledWith('/payments/1001/cancel', { cancelReason: 'wrong amount' });
  });
});
