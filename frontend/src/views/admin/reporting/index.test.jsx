import React from 'react';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing, fee, reporting } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import * as reportingApi from 'services/reportingApi';
import { listObligations, listPayments } from 'services/billingApi';
import ReportingPage from './index';

jest.mock('services/reportingApi', () => {
  const actual = jest.requireActual('services/reportingApi');
  return {
    ...actual,
    getReportSummary: jest.fn(),
    getObligationReport: jest.fn(),
    getPaymentReport: jest.fn(),
    exportObligationReport: jest.fn(),
    exportPaymentReport: jest.fn(),
  };
});

jest.mock('services/billingApi', () => {
  const actual = jest.requireActual('services/billingApi');
  return { ...actual, listObligations: jest.fn(), listPayments: jest.fn() };
});

jest.mock('services/feeApi', () => {
  const actual = jest.requireActual('services/feeApi');
  return { ...actual, listPeriods: jest.fn(), listFeeTypes: jest.fn() };
});

jest.mock('services/residenceApi', () => {
  const actual = jest.requireActual('services/residenceApi');
  return { ...actual, listApartments: jest.fn() };
});

const apartmentPage = {
  content: [{ id: 2, code: 'A-101' }],
  page: 0, size: 100, totalElements: 1, totalPages: 1,
};

describe('ReportingPage', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    reportingApi.getReportSummary.mockResolvedValue(reporting.summary);
    reportingApi.getObligationReport.mockResolvedValue(reporting.obligationReport);
    reportingApi.getPaymentReport.mockResolvedValue(reporting.paymentReport);
    reportingApi.exportObligationReport.mockResolvedValue({ blob: new Blob(['x']), filename: 'obligations.xlsx' });
    reportingApi.exportPaymentReport.mockResolvedValue({ blob: new Blob(['x']), filename: 'payments.xlsx' });
    listObligations.mockResolvedValue(billing.obligationPage);
    listPayments.mockResolvedValue(billing.paymentPage);
    // feeApi/residenceApi mocks (requiredActual spread keeps other fns)
    const feeApi = require('services/feeApi'); // eslint-disable-line global-require
    feeApi.listPeriods.mockResolvedValue({ ...fee.periodPage, size: 100 });
    feeApi.listFeeTypes.mockResolvedValue({ ...fee.feeTypePage, size: 100 });
    const residenceApi = require('services/residenceApi'); // eslint-disable-line global-require
    residenceApi.listApartments.mockResolvedValue(apartmentPage);
  });

  it('shows obligation aggregate stats and detail rows, with export buttons', async () => {
    renderWithProviders(<ReportingPage />);
    expect(await screen.findByText(formatVnd(reporting.obligationReport.totalAmountDue))).toBeInTheDocument();
    expect(screen.getByText(formatVnd(reporting.obligationReport.totalAmountRemaining))).toBeInTheDocument();
    expect(screen.getAllByText('A-101').length).toBeGreaterThan(0);
    expect(screen.getByRole('button', { name: 'Xuất Excel công nợ' })).toBeInTheDocument();
  });

  it('filter change applies to the obligation report and detail queries', async () => {
    renderWithProviders(<ReportingPage />);
    await screen.findByText(formatVnd(reporting.obligationReport.totalAmountDue));
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    const dialog = within(await screen.findByRole('dialog'));
    expect(dialog.getByRole('option', { name: fee.period.name })).toHaveValue('7');
    fireEvent.change(dialog.getByLabelText(/Đợt thu/), { target: { value: '7' } });
    fireEvent.change(dialog.getByLabelText(/Trạng thái/), { target: { value: 'UNPAID' } });
    fireEvent.click(dialog.getByRole('button', { name: 'Lọc' }));
    await waitFor(() => expect(reportingApi.getObligationReport).toHaveBeenLastCalledWith(
      expect.objectContaining({
        periodId: '7', status: 'UNPAID', unpaidOnly: false, overdue: false,
      }),
    ));
    await waitFor(() => expect(listObligations).toHaveBeenLastCalledWith(
      expect.objectContaining({ periodId: '7', status: 'UNPAID', page: 0 }),
    ));
  });

  it('unpaidOnly "Có" in the filter modal applies to aggregates only, not the detail query', async () => {
    renderWithProviders(<ReportingPage />);
    await screen.findByText(formatVnd(reporting.obligationReport.totalAmountDue));
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    const dialog = within(await screen.findByRole('dialog'));
    fireEvent.change(dialog.getByLabelText(/Chỉ công nợ còn nợ/), { target: { value: 'true' } });
    fireEvent.click(dialog.getByRole('button', { name: 'Lọc' }));
    await waitFor(() => expect(reportingApi.getObligationReport).toHaveBeenLastCalledWith(
      expect.objectContaining({ unpaidOnly: true, overdue: false }),
    ));
    expect(await screen.findByText(/chỉ áp dụng cho số liệu tổng hợp phía trên/)).toBeInTheDocument();
    await waitFor(() => expect(listObligations).toHaveBeenCalled());
    const lastParams = listObligations.mock.calls.at(-1)[0];
    expect(lastParams).not.toHaveProperty('unpaidOnly');
    expect(lastParams).not.toHaveProperty('overdue');
  });

  it('export button calls exportObligationReport with the applied filters', async () => {
    renderWithProviders(<ReportingPage />);
    await screen.findByText(formatVnd(reporting.obligationReport.totalAmountDue));
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    const dialog = within(await screen.findByRole('dialog'));
    fireEvent.change(dialog.getByLabelText(/Đợt thu/), { target: { value: '7' } });
    fireEvent.change(dialog.getByLabelText(/Trạng thái/), { target: { value: 'UNPAID' } });
    fireEvent.click(dialog.getByRole('button', { name: 'Lọc' }));
    await waitFor(() => expect(reportingApi.getObligationReport).toHaveBeenLastCalledWith(
      expect.objectContaining({ periodId: '7', status: 'UNPAID' }),
    ));
    fireEvent.click(screen.getByRole('button', { name: 'Xuất Excel công nợ' }));
    await waitFor(() => expect(reportingApi.exportObligationReport).toHaveBeenCalledWith(
      expect.objectContaining({ periodId: '7', status: 'UNPAID' }),
    ));
  });

  it('payment tab shows stats with participation ratio and VALID detail query', async () => {
    renderWithProviders(<ReportingPage />);
    await screen.findByText(formatVnd(reporting.obligationReport.totalAmountDue));
    fireEvent.click(screen.getByRole('tab', { name: 'Báo cáo khoản nộp' }));
    expect(await screen.findByText('30/120 (25%)')).toBeInTheDocument();
    expect(screen.getByText(formatVnd(reporting.paymentReport.totalAmount))).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Xuất Excel khoản nộp' })).toBeInTheDocument();
    expect(screen.getByText(/máy chủ hiện chưa hỗ trợ lọc này/)).toBeInTheDocument();
    await waitFor(() => expect(listPayments).toHaveBeenCalledWith(
      expect.objectContaining({ status: 'VALID' }),
    ));
  });

  it('converts datetime-local inputs to yyyy-MM-ddTHH:mm:ss for report, detail and export', async () => {
    renderWithProviders(<ReportingPage />);
    await screen.findByText(formatVnd(reporting.obligationReport.totalAmountDue));
    fireEvent.click(screen.getByRole('tab', { name: 'Báo cáo khoản nộp' }));
    await screen.findByText('30/120 (25%)');
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    const dialog = within(await screen.findByRole('dialog'));
    fireEvent.change(dialog.getByLabelText(/Nộp từ/), { target: { value: '2026-12-01T08:30' } });
    fireEvent.change(dialog.getByLabelText(/Nộp đến/), { target: { value: '2026-12-31T17:45' } });
    fireEvent.click(dialog.getByRole('button', { name: 'Lọc' }));
    await waitFor(() => expect(reportingApi.getPaymentReport).toHaveBeenLastCalledWith(
      expect.objectContaining({
        paidFrom: '2026-12-01T08:30:00',
        paidTo: '2026-12-31T17:45:00',
      }),
    ));
    await waitFor(() => expect(listPayments).toHaveBeenLastCalledWith(
      expect.objectContaining({
        paidFrom: '2026-12-01T08:30:00',
        paidTo: '2026-12-31T17:45:00',
        status: 'VALID',
      }),
    ));
    const p = reportingApi.getPaymentReport.mock.calls.at(-1)[0];
    expect(p).not.toHaveProperty('status');
    fireEvent.click(screen.getByRole('button', { name: 'Xuất Excel khoản nộp' }));
    await waitFor(() => expect(reportingApi.exportPaymentReport).toHaveBeenCalledWith(
      expect.objectContaining({
        paidFrom: '2026-12-01T08:30:00',
        paidTo: '2026-12-31T17:45:00',
      }),
    ));
  });

  it('obligation detail pagination ("Sau") calls listObligations with page 1 without unpaidOnly/overdue', async () => {
    // Local 2-page override so the ServerTable "Sau" next-page button is enabled;
    // the shared fixture (and existing tests) stay untouched.
    listObligations.mockResolvedValue({
      ...billing.obligationPage, totalElements: 21, totalPages: 2,
    });
    renderWithProviders(<ReportingPage />);
    await screen.findByText(formatVnd(reporting.obligationReport.totalAmountDue));
    await waitFor(() => expect(listObligations).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 0, size: 20 }),
    ));
    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    await waitFor(() => expect(listObligations).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 1, size: 20 }),
    ));
    const lastParams = listObligations.mock.calls.at(-1)[0];
    expect(lastParams).not.toHaveProperty('unpaidOnly');
    expect(lastParams).not.toHaveProperty('overdue');
  });

  it('payment detail pagination ("Sau") calls listPayments with page 1 and status VALID', async () => {
    // Local 2-page override so the ServerTable "Sau" next-page button is enabled;
    // the shared fixture (and existing tests) stay untouched.
    listPayments.mockResolvedValue({
      ...billing.paymentPage, totalElements: 21, totalPages: 2,
    });
    renderWithProviders(<ReportingPage />);
    await screen.findByText(formatVnd(reporting.obligationReport.totalAmountDue));
    fireEvent.click(screen.getByRole('tab', { name: 'Báo cáo khoản nộp' }));
    await screen.findByText('30/120 (25%)');
    await waitFor(() => expect(listPayments).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 0, size: 20, status: 'VALID' }),
    ));
    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    await waitFor(() => expect(listPayments).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 1, size: 20, status: 'VALID' }),
    ));
  });

  it('shows the backend message for INVALID_DATE_RANGE (422)', async () => {
    reportingApi.getPaymentReport.mockRejectedValue({
      response: {
        status: 422,
        data: {
          code: 'INVALID_DATE_RANGE',
          message: 'Thời điểm bắt đầu phải trước hoặc bằng thời điểm kết thúc',
          errors: [],
        },
      },
    });
    renderWithProviders(<ReportingPage />);
    await screen.findByText(formatVnd(reporting.obligationReport.totalAmountDue));
    fireEvent.click(screen.getByRole('tab', { name: 'Báo cáo khoản nộp' }));
    expect(await screen.findByText('Thời điểm bắt đầu phải trước hoặc bằng thời điểm kết thúc')).toBeInTheDocument();
  });
});
