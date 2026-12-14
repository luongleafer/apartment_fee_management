import api from 'services/apiConfig';
import { billing } from 'test/fixtures';
import {
  closePeriod,
  getObligation,
  getPeriodNotices,
  getReceipt,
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
      periodId: 7,
      apartmentId: 2,
      feeTypeId: 4,
      status: 'UNPAID',
      page: 0,
      size: 20,
    })).resolves.toEqual(billing.obligationPage);
    expect(api.get).toHaveBeenCalledWith('/obligations', {
      params: {
        page: 0,
        size: 20,
        periodId: 7,
        apartmentId: 2,
        feeTypeId: 4,
        status: 'UNPAID',
      },
    });
  });

  it('gets obligation detail', async () => {
    api.get.mockResolvedValue({ data: billing.obligation });
    await getObligation(501);
    expect(api.get).toHaveBeenCalledWith('/obligations/501');
  });

  it('publishes and closes periods with POST and no request body', async () => {
    api.post.mockResolvedValue({ data: undefined });
    await publishPeriod(7);
    await closePeriod(7);
    expect(api.post).toHaveBeenNthCalledWith(1, '/periods/7/publish');
    expect(api.post).toHaveBeenNthCalledWith(2, '/periods/7/close');
  });

  it('lists payments using only common pagination parameters until filters are documented', async () => {
    api.get.mockResolvedValue({ data: billing.paymentPage });
    await listPayments({ page: 1, size: 20 });
    expect(api.get).toHaveBeenCalledWith('/payments', {
      params: { page: 1, size: 20 },
    });
  });

  it('loads receipt and period notices JSON for browser printing', async () => {
    api.get.mockResolvedValue({ data: billing.paymentDetail });
    await getReceipt(1001);
    expect(api.get).toHaveBeenLastCalledWith('/payments/1001');
    api.get.mockResolvedValueOnce({ data: [] });
    await getPeriodNotices(7);
    expect(api.get).toHaveBeenLastCalledWith('/periods/7/notices');
  });

});
