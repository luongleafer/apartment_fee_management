import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import ReceiptPrintView from './ReceiptPrintView';
import PeriodNoticePrintView from './PeriodNoticePrintView';

describe('print views', () => {
  it('renders NEW receipt fields + formatted amount', () => {
    renderWithProviders(<ReceiptPrintView receipt={billing.paymentDetail} />);
    expect(screen.getByText('Phiếu thu')).toBeInTheDocument();
    expect(screen.getAllByText(new RegExp(formatVnd(billing.paymentDetail.amount).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')))).toHaveLength(2);
    expect(screen.getByText(/1001/)).toBeInTheDocument();
    expect(screen.getByText(/A-101/)).toBeInTheDocument();
    expect(screen.getByText('Người nộp tiền: Nguyễn Văn A')).toBeInTheDocument();
    expect(screen.getByText(new RegExp(`Thành tiền: ${formatVnd(billing.paymentDetail.paidFor.obligation.amountDue).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}`))).toBeInTheDocument();
    expect(screen.getByText(/hợp lệ/i)).toBeInTheDocument();
  });

  it('does not render legacy flat fallbacks', () => {
    renderWithProviders(
      <ReceiptPrintView receipt={{ id: 1002, apartmentId: 3, payer: { name: 'Nguyễn Văn B' }, amount: 100000 }} />,
    );
    expect(screen.queryByText('Căn hộ: 3')).not.toBeInTheDocument();
    expect(screen.queryByText(/Nguyễn Văn B/)).not.toBeInTheDocument();
  });

  it('shows status + cancelReason when cancelled', () => {
    renderWithProviders(<ReceiptPrintView receipt={billing.cancelledPaymentDetail} />);
    expect(screen.getByText(/lý do hủy: nộp nhầm/i)).toBeInTheDocument();
    expect(screen.getByText(/đã hủy/i)).toBeInTheDocument();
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

  it('renders documented paginated notice payload (no raw JSON dump)', () => {
    renderWithProviders(<PeriodNoticePrintView noticeData={billing.periodNoticePage} />);
    expect(screen.getByText(/thu phí tháng 12\/2026/i)).toBeInTheDocument();
    expect(screen.getByText(/hạn nộp: 05\/01\/2027/i)).toBeInTheDocument();
    expect(screen.getByText(/1203/)).toBeInTheDocument();
    expect(screen.getByText(/nguyễn văn a/i)).toBeInTheDocument();
    expect(screen.getByText(/phí dịch vụ/i)).toBeInTheDocument();
    expect(screen.getByText(/còn lại:/i)).toBeInTheDocument();
    expect(screen.queryByText(/"collectionPeriod"/)).not.toBeInTheDocument();
  });
});
