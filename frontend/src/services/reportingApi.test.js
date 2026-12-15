import api from 'services/apiConfig';
import { reporting } from 'test/fixtures';
import {
  exportObligationReport,
  exportPaymentReport,
  getObligationReport,
  getPaymentReport,
  getReportSummary,
} from './reportingApi';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn() },
}));

describe('reportingApi', () => {
  beforeEach(() => jest.clearAllMocks());

  it('getReportSummary calls GET /reports/summary with no params', async () => {
    api.get.mockResolvedValue({ data: reporting.summary });
    await expect(getReportSummary()).resolves.toEqual(reporting.summary);
    expect(api.get).toHaveBeenCalledWith('/reports/summary');
  });

  it('getObligationReport whitelists filters, coerces ids, omits empties, never sends page/size/sort', async () => {
    api.get.mockResolvedValue({ data: reporting.obligationReport });
    await expect(
      getObligationReport({
        periodId: '7', feeTypeId: 4, apartmentId: '2', status: 'UNPAID',
        unpaidOnly: true, overdue: false, page: 3, size: 50, sort: 'id,asc', stray: 'x',
      }),
    ).resolves.toEqual(reporting.obligationReport);
    expect(api.get).toHaveBeenCalledWith('/reports/obligations', {
      params: {
        periodId: 7, feeTypeId: 4, apartmentId: 2, status: 'UNPAID',
        unpaidOnly: true, overdue: false,
      },
    });
    api.get.mockResolvedValue({ data: reporting.obligationReport });
    await getObligationReport({ periodId: '', status: undefined, unpaidOnly: undefined });
    expect(api.get).toHaveBeenLastCalledWith('/reports/obligations', { params: {} });
  });

  it('getPaymentReport whitelists filters and omits empties', async () => {
    api.get.mockResolvedValue({ data: reporting.paymentReport });
    await expect(
      getPaymentReport({
        periodId: '7', periodType: 'MONTHLY', feeTypeId: 4, feeTypeCalcMethod: 'PER_M2',
        paidFrom: '2026-12-01T00:00:00', paidTo: '2026-12-31T23:59:59', apartmentId: 2,
        page: 0, size: 20, status: 'VALID', stray: 1,
      }),
    ).resolves.toEqual(reporting.paymentReport);
    expect(api.get).toHaveBeenCalledWith('/reports/payments', {
      params: {
        periodId: 7, periodType: 'MONTHLY', feeTypeId: 4, feeTypeCalcMethod: 'PER_M2',
        paidFrom: '2026-12-01T00:00:00', paidTo: '2026-12-31T23:59:59', apartmentId: 2,
      },
    });
  });

  it('exports obligations as blob with format=xlsx and parses filename, with fallback', async () => {
    const blob = new Blob(['x']);
    api.get.mockResolvedValue({
      data: blob,
      headers: { 'content-disposition': 'attachment; filename="obligations_20261214_120000.xlsx"' },
    });
    await expect(exportObligationReport({ periodId: 7, page: 1 })).resolves.toEqual({
      blob, filename: 'obligations_20261214_120000.xlsx',
    });
    expect(api.get).toHaveBeenCalledWith('/reports/obligations/export', {
      params: { periodId: 7, format: 'xlsx' },
      responseType: 'blob',
    });
    api.get.mockResolvedValue({ data: blob, headers: {} });
    await expect(exportObligationReport({})).resolves.toEqual({ blob, filename: 'obligations.xlsx' });
  });

  it('exports payments as blob with format=xlsx and parses filename, with fallback', async () => {
    const blob = new Blob(['x']);
    api.get.mockResolvedValue({
      data: blob,
      headers: { 'content-disposition': "attachment; filename*=UTF-8''payments_20261214.xlsx" },
    });
    await expect(exportPaymentReport({ periodType: 'CAMPAIGN' })).resolves.toEqual({
      blob, filename: 'payments_20261214.xlsx',
    });
    expect(api.get).toHaveBeenCalledWith('/reports/payments/export', {
      params: { periodType: 'CAMPAIGN', format: 'xlsx' },
      responseType: 'blob',
    });
    api.get.mockResolvedValue({ data: blob, headers: {} });
    await expect(exportPaymentReport({})).resolves.toEqual({ blob, filename: 'payments.xlsx' });
  });

  it('propagates errors', async () => {
    const err = { response: { status: 422, data: { code: 'INVALID_DATE_RANGE', message: 'x', errors: [] } } };
    api.get.mockRejectedValue(err);
    await expect(getPaymentReport({ paidFrom: '2026-12-31T00:00:00' })).rejects.toEqual(err);
    api.get.mockRejectedValue(err);
    await expect(exportPaymentReport({})).rejects.toEqual(err);
  });
});
