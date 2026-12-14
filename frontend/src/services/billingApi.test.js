import api from 'services/apiConfig';
import { billing } from 'test/fixtures';
import {
  cancelPayment,
  closePeriod,
  createPayment,
  createUtilityBill,
  getObligation,
  getPeriodNotices,
  getReceipt,
  listHouseholdObligations,
  listObligations,
  publishPeriod,
} from './billingApi';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn() },
}));

describe('billingApi', () => {
  beforeEach(() => jest.clearAllMocks());

  it('lists obligations with documented filters and server pagination', async () => {
    api.get.mockResolvedValue({ data: billing.obligationPage });
    await expect(listObligations({
      periodId: 7, apartmentId: 2, feeTypeId: 4, status: 'UNPAID', page: 0, size: 20,
    })).resolves.toEqual(billing.obligationPage);
    expect(api.get).toHaveBeenCalledWith('/obligations', {
      params: { page: 0, size: 20, periodId: 7, apartmentId: 2, feeTypeId: 4, status: 'UNPAID' },
    });
  });

  it('lists household obligations without apartmentId', async () => {
    api.get.mockResolvedValue({ data: billing.obligationPage });
    await listHouseholdObligations(12, { periodId: 7, feeTypeId: 4, status: 'UNPAID', page: 0, size: 20, sort: 'id,asc', apartmentId: 99 });
    expect(api.get).toHaveBeenCalledWith('/households/12/obligations', {
      params: { page: 0, size: 20, sort: 'id,asc', periodId: 7, feeTypeId: 4, status: 'UNPAID' },
    });
  });

  it('gets obligation detail', async () => {
    api.get.mockResolvedValue({ data: billing.obligation });
    await getObligation(501);
    expect(api.get).toHaveBeenCalledWith('/obligations/501');
  });

  it('publish returns 200 body {periodId,publishedObligations}; close POSTs no body', async () => {
    api.post.mockResolvedValueOnce({ data: billing.publishResult });
    await expect(publishPeriod(7)).resolves.toEqual({ periodId: 7, publishedObligations: 12 });
    expect(api.post).toHaveBeenNthCalledWith(1, '/periods/7/publish');
    api.post.mockResolvedValueOnce({ data: undefined });
    await closePeriod(7);
    expect(api.post).toHaveBeenNthCalledWith(2, '/periods/7/close');
  });

  it('createPayment posts exact flat whitelist, never householdId, omits empty optionals', async () => {
    api.post.mockResolvedValue({ data: billing.paymentDetail });
    await createPayment({ ...billing.paymentRequest, householdId: 999, stray: 'x' });
    expect(api.post).toHaveBeenCalledWith('/payments', {
      apartmentId: 2, method: 'CASH', note: 'Nộp tại văn phòng BQT', obligationId: 501,
      periodId: 7, feeTypeId: 4, payerName: 'Nguyễn Văn A', amount: 525000,
    });
    api.post.mockClear();
    await createPayment({ apartmentId: 2, method: 'TRANSFER', obligationId: null, note: null, periodId: 7, feeTypeId: 4, payerName: '', amount: 300000, householdId: 12 });
    expect(api.post).toHaveBeenCalledWith('/payments', {
      apartmentId: 2, method: 'TRANSFER', periodId: 7, feeTypeId: 4, amount: 300000,
    });
  });

  it('cancelPayment POSTs {reason} to /payments/{id}/cancel', async () => {
    api.post.mockResolvedValue({ data: undefined });
    await cancelPayment(1001, { reason: 'Nộp nhầm' });
    expect(api.post).toHaveBeenCalledWith('/payments/1001/cancel', { reason: 'Nộp nhầm' });
  });

  it('loads receipt and period notices with params', async () => {
    api.get.mockResolvedValue({ data: billing.paymentDetail });
    await getReceipt(1001);
    expect(api.get).toHaveBeenLastCalledWith('/payments/1001');
    api.get.mockResolvedValueOnce({ data: billing.periodNoticePage });
    await getPeriodNotices(7, { apartmentId: 10, onlyUnpaid: true, page: 0, size: 20, sort: 'apartmentId,asc' });
    expect(api.get).toHaveBeenLastCalledWith('/periods/7/notices', {
      params: { page: 0, size: 20, sort: 'apartmentId,asc', apartmentId: 10, onlyUnpaid: true },
    });
  });

  it('createUtilityBill posts {feeTypeId,householdId,amount} only', async () => {
    api.post.mockResolvedValue({ data: { id: 1, periodId: 7, feeTypeId: 3, householdId: 5, amount: 450000 } });
    await createUtilityBill(7, { feeTypeId: 3, householdId: 5, amount: 450000, stray: 1 });
    expect(api.post).toHaveBeenCalledWith('/periods/7/utility-bills', { feeTypeId: 3, householdId: 5, amount: 450000 });
  });
});
