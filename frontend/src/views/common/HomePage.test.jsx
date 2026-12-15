import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { reporting } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import { getReportSummary } from 'services/reportingApi';
import HomePage from './HomePage';

jest.mock('services/reportingApi', () => {
  const actual = jest.requireActual('services/reportingApi');
  return { ...actual, getReportSummary: jest.fn() };
});

describe('HomePage dashboard summary', () => {
  beforeEach(() => jest.clearAllMocks());

  it('renders live summary cards from GET /reports/summary above the intro', async () => {
    getReportSummary.mockResolvedValue(reporting.summary);
    renderWithProviders(<HomePage />);
    expect(await screen.findByText(formatVnd(reporting.summary.obligations.totalAmountDue))).toBeInTheDocument();
    expect(screen.getByText(formatVnd(reporting.summary.payments.totalAmount))).toBeInTheDocument();
    expect(screen.getByText('Tổng số đợt thu')).toBeInTheDocument();
    expect(screen.getByText('Giới thiệu về BlueMoon')).toBeInTheDocument();
    expect(getReportSummary).toHaveBeenCalled();
  });

  it('shows the backend error message when the summary fails', async () => {
    getReportSummary.mockRejectedValue({
      response: { status: 500, data: { code: 'INTERNAL_ERROR', message: 'Lỗi máy chủ nội bộ', errors: [] } },
    });
    renderWithProviders(<HomePage />);
    expect(await screen.findByText('Lỗi máy chủ nội bộ')).toBeInTheDocument();
    expect(screen.getByText('Giới thiệu về BlueMoon')).toBeInTheDocument();
  });
});
