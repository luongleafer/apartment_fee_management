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
  listPayments,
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

  it('loads receipt by id', async () => {
    api.get.mockResolvedValue({ data: billing.paymentDetail });
    await getReceipt(1001);
    expect(api.get).toHaveBeenLastCalledWith('/payments/1001');
  });

  it('lists payments with the backend whitelist filters and server pagination', async () => {
    api.get.mockResolvedValue({ data: billing.paymentPage });
    await expect(listPayments({
      periodId: 7, periodType: 'MONTHLY', feeTypeId: 4, feeTypeCalcMethod: 'PER_M2',
      paidFrom: '2026-12-01T00:00:00', paidTo: '2026-12-31T23:59:59', apartmentId: 2,
      page: 0, size: 20, sort: 'id,asc', stray: 'drop-me',
    })).resolves.toEqual(billing.paymentPage);
    expect(api.get).toHaveBeenCalledWith('/payments', {
      params: {
        page: 0, size: 20, sort: 'id,asc', periodId: 7, periodType: 'MONTHLY', feeTypeId: 4,
        feeTypeCalcMethod: 'PER_M2', paidFrom: '2026-12-01T00:00:00',
        paidTo: '2026-12-31T23:59:59', apartmentId: 2,
      },
    });
  });

  it('listPayments accepts status (reporting reconciliation, billing.md planned)', async () => {
    api.get.mockResolvedValue({ data: billing.paymentPage });
    await listPayments({ status: 'VALID', page: 0, size: 20 });
    expect(api.get).toHaveBeenCalledWith('/payments', {
      params: { page: 0, size: 20, status: 'VALID' },
    });
  });

  it('period notices are a doc-shaped mock: no HTTP, filtered by apartmentId/onlyUnpaid, paginated', async () => {
    const byApartment = await getPeriodNotices(7, { apartmentId: 10, onlyUnpaid: true, page: 0, size: 20, sort: 'apartmentId,asc' });
    expect(api.get).not.toHaveBeenCalled();
    expect(byApartment.content).toHaveLength(1);
    expect(byApartment.content[0]).toMatchObject({
      collectionPeriod: { id: 7, name: 'Thu phí tháng 12/2026', type: 'MONTHLY', status: 'OPEN' },
      apartment: { id: 10, code: '1203' },
      householdId: 5,
      recipient: { fullName: 'Nguyễn Văn A', phone: '0900000001', type: 'HOUSEHOLD_HEAD' },
      totalAmountDue: 528500, totalAmountPaid: 0, totalAmountRemaining: 528500,
    });
    expect(byApartment.content[0].items[0]).toMatchObject({
      obligationId: 101, feeType: { id: 1, name: 'Phí dịch vụ' }, amountRemaining: 528500, status: 'UNPAID',
    });
    expect(byApartment).toMatchObject({ page: 0, size: 20, totalElements: 1, totalPages: 1 });

    // onlyUnpaid defaults to true: the fully paid apartment (12) is excluded.
    const unpaid = await getPeriodNotices(7, { page: 0, size: 20 });
    expect(unpaid.content.map((n) => n.apartment.id)).toEqual([10, 11]);
    const all = await getPeriodNotices(7, { onlyUnpaid: false, page: 0, size: 1 });
    expect(all.content.map((n) => n.apartment.id)).toEqual([10]);
    expect(all).toMatchObject({ totalElements: 3, totalPages: 3 });
    const page2 = await getPeriodNotices(7, { onlyUnpaid: false, page: 2, size: 1 });
    expect(page2.content.map((n) => n.apartment.id)).toEqual([12]);
    expect(api.get).not.toHaveBeenCalled();
  });

  it('createUtilityBill posts {feeTypeId,householdId,amount} only', async () => {
    api.post.mockResolvedValue({ data: { id: 1, periodId: 7, feeTypeId: 3, householdId: 5, amount: 450000 } });
    await createUtilityBill(7, { feeTypeId: 3, householdId: 5, amount: 450000, stray: 1 });
    expect(api.post).toHaveBeenCalledWith('/periods/7/utility-bills', { feeTypeId: 3, householdId: 5, amount: 450000 });
  });
});
