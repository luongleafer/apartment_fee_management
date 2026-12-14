import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import { listPayments } from 'services/billingApi';
import PaymentsList from './PaymentsList';

jest.mock('services/billingApi', () => {
  const actual = jest.requireActual('services/billingApi');
  return { ...actual, listPayments: jest.fn() };
});

describe('PaymentsList (GET /payments)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    listPayments.mockResolvedValue(billing.paymentPage);
  });

  it('renders the server page; row click hands the payment to the detail lookup', async () => {
    const onSelect = jest.fn();
    renderWithProviders(<PaymentsList onSelect={onSelect} />);
    expect(await screen.findByText(formatVnd(billing.paymentDetail.amount))).toBeInTheDocument();
    expect(screen.getByText('A-101')).toBeInTheDocument();
    expect(screen.getByText('Phí quản lý')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: String(billing.paymentDetail.id) }));
    expect(onSelect).toHaveBeenCalledWith(billing.paymentDetail);
  });

  it('sends documented filters (period/feeType/apartment/date range) to the payments API', async () => {
    renderWithProviders(<PaymentsList />);
    await screen.findByText(formatVnd(billing.paymentDetail.amount));
    fireEvent.change(screen.getByLabelText('Mã căn hộ cần lọc thanh toán'), { target: { value: '2' } });
    fireEvent.change(screen.getByLabelText('Mã đợt thu cần lọc thanh toán'), { target: { value: '7' } });
    fireEvent.change(screen.getByLabelText('Mã loại phí cần lọc thanh toán'), { target: { value: '4' } });
    fireEvent.change(screen.getByLabelText('Nộp từ ngày'), { target: { value: '2026-12-01T00:00' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    await waitFor(() => expect(listPayments).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 0,
      apartmentId: '2',
      periodId: '7',
      feeTypeId: '4',
      paidFrom: '2026-12-01T00:00:00',
    })));
  });

  it('sends periodType, feeTypeCalcMethod and paidTo filter params', async () => {
    renderWithProviders(<PaymentsList />);
    await screen.findByText(formatVnd(billing.paymentDetail.amount));
    fireEvent.change(screen.getByLabelText('Lọc theo loại đợt thu'), { target: { value: 'MONTHLY' } });
    // Each select change refetches (spinner replaces the filters); wait for the list again.
    await screen.findByText(formatVnd(billing.paymentDetail.amount));
    fireEvent.change(screen.getByLabelText('Lọc theo cách tính phí'), { target: { value: 'PER_M2' } });
    await screen.findByText(formatVnd(billing.paymentDetail.amount));
    fireEvent.change(screen.getByLabelText('Nộp đến ngày'), { target: { value: '2026-12-31T23:59' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    await waitFor(() => expect(listPayments).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 0,
      periodType: 'MONTHLY',
      feeTypeCalcMethod: 'PER_M2',
      paidTo: '2026-12-31T23:59:00',
    })));
  });

  it('shows the empty state when the page has no payments', async () => {
    listPayments.mockResolvedValue({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
    renderWithProviders(<PaymentsList />);
    expect(await screen.findByText('Chưa có thanh toán nào')).toBeInTheDocument();
  });
});
