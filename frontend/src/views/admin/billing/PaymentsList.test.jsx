import React from 'react';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import { listPayments } from 'services/billingApi';
import PaymentsList from './PaymentsList';

jest.mock('services/billingApi', () => {
  const actual = jest.requireActual('services/billingApi');
  return { ...actual, listPayments: jest.fn() };
});

// Open the shared FilterModal via the ServerTable "Lọc" trigger. While it is
// open there are two "Lọc" buttons (trigger + modal submit), so always scope
// modal queries within the dialog. Labels carry a trailing "*" from
// showRequired, hence the regex label queries.
async function openFilterModal() {
  fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
  return screen.findByRole('dialog');
}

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
    const row = screen.getByText(String(billing.paymentDetail.id)).closest('tr');
    fireEvent.click(within(row).getByRole('button', { name: 'Xem' }));
    expect(onSelect).toHaveBeenCalledWith(billing.paymentDetail);
  });

  it('sends documented filters (period/feeType/apartment/date range) to the payments API', async () => {
    renderWithProviders(<PaymentsList />);
    await screen.findByText(formatVnd(billing.paymentDetail.amount));
    const dialog = await openFilterModal();
    fireEvent.change(within(dialog).getByLabelText(/Mã căn hộ/), { target: { value: '2' } });
    fireEvent.change(within(dialog).getByLabelText(/Mã đợt thu/), { target: { value: '7' } });
    fireEvent.change(within(dialog).getByLabelText(/Mã loại phí/), { target: { value: '4' } });
    fireEvent.change(within(dialog).getByLabelText(/Nộp từ/), { target: { value: '2026-12-01T08:30' } });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Lọc' }));
    // FilterModal delays onFilterSuccess by 300 ms of fake progress.
    await waitFor(() => expect(listPayments).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 0,
      size: 20,
      apartmentId: '2',
      periodId: '7',
      feeTypeId: '4',
      paidFrom: '2026-12-01T08:30:00',
    })), { timeout: 3000 });
  });

  it('sends periodType, feeTypeCalcMethod and paidTo filter params', async () => {
    renderWithProviders(<PaymentsList />);
    await screen.findByText(formatVnd(billing.paymentDetail.amount));
    // All fields are set in a single modal session and applied together on
    // submit; there is no refetch between field changes any more.
    const dialog = await openFilterModal();
    fireEvent.change(within(dialog).getByLabelText(/Loại đợt thu/), { target: { value: 'MONTHLY' } });
    fireEvent.change(within(dialog).getByLabelText(/Cách tính phí/), { target: { value: 'PER_M2' } });
    fireEvent.change(within(dialog).getByLabelText(/Nộp đến/), { target: { value: '2026-12-31T23:59' } });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Lọc' }));
    // FilterModal delays onFilterSuccess by 300 ms of fake progress.
    await waitFor(() => expect(listPayments).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 0,
      size: 20,
      periodType: 'MONTHLY',
      feeTypeCalcMethod: 'PER_M2',
      paidTo: '2026-12-31T23:59:00',
    })), { timeout: 3000 });
  });

  it('pages via ServerTable onPageChange and keeps the applied apartmentId filter', async () => {
    listPayments.mockResolvedValue({ ...billing.paymentPage, totalElements: 35, totalPages: 2 });
    renderWithProviders(<PaymentsList />);
    await screen.findByText(formatVnd(billing.paymentDetail.amount));
    const dialog = await openFilterModal();
    fireEvent.change(within(dialog).getByLabelText(/Mã căn hộ/), { target: { value: '2' } });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Lọc' }));
    // FilterModal delays onFilterSuccess by 300 ms of fake progress.
    await waitFor(() => expect(listPayments).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 0,
      size: 20,
      apartmentId: '2',
    })), { timeout: 3000 });
    await screen.findByText(formatVnd(billing.paymentDetail.amount));
    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    await waitFor(() => expect(listPayments).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 1,
      size: 20,
      apartmentId: '2',
    })));
  });

  it('shows the empty state when the page has no payments', async () => {
    listPayments.mockResolvedValue({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
    renderWithProviders(<PaymentsList />);
    expect(await screen.findByText('Chưa có thanh toán nào')).toBeInTheDocument();
  });
});
