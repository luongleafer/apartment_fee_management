import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import ReceiptPrintView from './ReceiptPrintView';
import PeriodNoticePrintView from './PeriodNoticePrintView';

describe('print views (boilerplate)', () => {
  it('renders receipt fields + formatted amount from prop', () => {
    renderWithProviders(<ReceiptPrintView receipt={billing.payment} />);
    expect(screen.getByText('Phiếu thu')).toBeInTheDocument();
    expect(screen.getByText(new RegExp(formatVnd(billing.payment.amount).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')))).toBeInTheDocument();
    expect(screen.getByText(/1001/)).toBeInTheDocument();
  });

  afterEach(() => {
    jest.restoreAllMocks();
  });

  it('print button click does not crash (stubbed window.print)', () => {
    const printSpy = jest.spyOn(window, 'print').mockImplementation(() => {});
    renderWithProviders(<ReceiptPrintView receipt={billing.payment} />);
    fireEvent.click(screen.getByRole('button', { name: /print/i }));
    expect(printSpy).toHaveBeenCalled();
  });

  it('period notice renders period + obligation lines', () => {
    renderWithProviders(
      <PeriodNoticePrintView period={{ name: 'Tháng 12/2026', dueDate: '2026-12-31' }} notices={[billing.obligation]} />,
    );
    expect(screen.getByText(/Tháng 12\/2026/)).toBeInTheDocument();
    expect(screen.getByText(new RegExp(formatVnd(billing.obligation.amountDue).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')))).toBeInTheDocument();
  });
});
