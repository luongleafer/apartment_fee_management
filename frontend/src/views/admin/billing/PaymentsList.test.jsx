import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing } from 'test/fixtures';
import PaymentsList from './PaymentsList';

jest.mock('hooks/admin/useAdminBilling', () => ({
  __esModule: true,
  usePaymentsQuery: jest.fn(),
  useReceiptQuery: jest.fn(),
}));

const { usePaymentsQuery, useReceiptQuery } = jest.requireMock('hooks/admin/useAdminBilling');

describe('PaymentsList', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    usePaymentsQuery.mockReturnValue({
      data: billing.paymentPage,
      isLoading: false,
      isError: false,
    });
    useReceiptQuery.mockReturnValue({
      data: billing.paymentDetail,
      isLoading: false,
      isError: false,
    });
  });

  it('does not assume undocumented payment-row fields', () => {
    renderWithProviders(<PaymentsList />);
    expect(screen.getByText(/"id": 1001/)).toBeInTheDocument();
    expect(screen.getByText(/"amount": 525000/)).toBeInTheDocument();
    expect(screen.getByText(/cấu trúc phản hồi.*chưa được mô tả/i)).toBeInTheDocument();
  });

  it('hides the receipt button when the caller cannot print (STAFF)', () => {
    renderWithProviders(<PaymentsList canPrintReceipt={false} />);
    expect(screen.queryByRole('button', { name: /xem\/in phiếu thu/i })).not.toBeInTheDocument();
  });

  it('shows the receipt button when the caller can print (ADMIN/ACCOUNTANT)', () => {
    renderWithProviders(<PaymentsList canPrintReceipt />);
    expect(screen.getByRole('button', { name: /xem\/in phiếu thu/i })).toBeInTheDocument();
  });

  it('loads the documented receipt detail from the payment id', async () => {
    renderWithProviders(<PaymentsList canPrintReceipt />);
    fireEvent.click(screen.getByRole('button', { name: /xem\/in phiếu thu/i }));

    expect(await screen.findByRole('dialog', { name: 'Phiếu thu' })).toBeInTheDocument();
    expect(screen.getByText('Căn hộ: A-101')).toBeInTheDocument();
    expect(useReceiptQuery).toHaveBeenLastCalledWith(1001);
  });

  it('requests the next server page', () => {
    usePaymentsQuery.mockReturnValue({
      data: { ...billing.paymentPage, page: 0, totalPages: 2 },
      isLoading: false,
      isError: false,
    });
    renderWithProviders(<PaymentsList />);
    fireEvent.click(screen.getByRole('button', { name: /sau/i }));
    expect(usePaymentsQuery).toHaveBeenLastCalledWith({ page: 1, size: 20 });
  });
});
