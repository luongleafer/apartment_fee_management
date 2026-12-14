import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import ReceiptPrintView from './ReceiptPrintView';
import PeriodNoticePrintView from './PeriodNoticePrintView';

describe('print views', () => {
  it('renders receipt fields + formatted amount from prop', () => {
    renderWithProviders(<ReceiptPrintView receipt={billing.paymentDetail} />);
    expect(screen.getByText('Phiếu thu')).toBeInTheDocument();
    expect(screen.getAllByText(new RegExp(formatVnd(billing.paymentDetail.amount).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')))).toHaveLength(2);
    expect(screen.getByText(/1001/)).toBeInTheDocument();
    expect(screen.getByText(/A-101/)).toBeInTheDocument();
  });

  it('renders documented payerName/paidFor fields (billing.md:413-433)', () => {
    renderWithProviders(<ReceiptPrintView receipt={billing.paymentDetail} />);
    expect(screen.getByText('Người nộp tiền: Nguyễn Văn A')).toBeInTheDocument();
    expect(screen.getByText(/Thành tiền:/)).toBeInTheDocument();
    expect(screen.getByText(new RegExp(`Thành tiền: ${formatVnd(billing.paymentDetail.paidFor.obligation.amountDue).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}`))).toBeInTheDocument();
  });

  it('renders apartment scope and payer name from flat fallback fields', () => {
    renderWithProviders(
      <ReceiptPrintView
        receipt={{
          id: 1002,
          apartmentId: 3,
          payer: { name: 'Nguyễn Văn B' },
          amount: 100000,
        }}
      />,
    );
    expect(screen.getByText('Căn hộ: 3')).toBeInTheDocument();
    expect(screen.getByText('Người nộp tiền: Nguyễn Văn B')).toBeInTheDocument();
  });

  afterEach(() => {
    jest.restoreAllMocks();
  });

  it('print button click does not crash (stubbed window.print)', () => {
    const printSpy = jest.spyOn(window, 'print').mockImplementation(() => {});
    renderWithProviders(<ReceiptPrintView receipt={billing.paymentDetail} />);
    fireEvent.click(screen.getByRole('button', { name: /^in$/i }));
    expect(printSpy).toHaveBeenCalled();
  });

  it('period notice renders period and prints the server payload without assuming its shape', () => {
    renderWithProviders(
      <PeriodNoticePrintView period={{ name: 'Tháng 12/2026', paymentDueDate: '2026-12-31' }} notices={[billing.obligation]} />,
    );
    expect(screen.getByText(/Tháng 12\/2026/)).toBeInTheDocument();
    expect(screen.getByText(/Hạn nộp: 31\/12\/2026/)).toBeInTheDocument();
    expect(screen.getByText(/Dữ liệu thông báo từ máy chủ/)).toBeInTheDocument();
    expect(screen.getByText(/598500/)).toBeInTheDocument();
  });
});
