import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing, errors } from 'test/fixtures';
import PaymentDetailLookup from './PaymentDetailLookup';

const mockRefetch = jest.fn();
const mockCancel = jest.fn();
jest.mock('hooks/admin/useAdminBilling', () => ({
  __esModule: true,
  useReceiptQuery: jest.fn(),
  useBillingMutations: jest.fn(),
}));

const { useReceiptQuery, useBillingMutations } = jest.requireMock('hooks/admin/useAdminBilling');

function doLookup() {
  fireEvent.change(screen.getByLabelText(/mã thanh toán/i), { target: { value: '1001' } });
  fireEvent.click(screen.getByRole('button', { name: /^tra cứu$/i }));
}

describe('PaymentDetailLookup', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    mockRefetch.mockResolvedValue(undefined);
    mockCancel.mockResolvedValue(undefined);
    useBillingMutations.mockReturnValue({
      cancelPayment: { mutateAsync: mockCancel, isPending: false },
      createPayment: { mutateAsync: jest.fn(), isPending: false },
      publishPeriod: { mutateAsync: jest.fn(), isPending: false },
      closePeriod: { mutateAsync: jest.fn(), isPending: false },
    });
    useReceiptQuery.mockReturnValue({ data: billing.paymentDetail, isLoading: false, isError: false, refetch: mockRefetch });
  });

  it('looks up receipt by id (visible to any BILLING_READ role — no print gate)', async () => {
    renderWithProviders(<PaymentDetailLookup canCancel={false} />);
    doLookup();
    expect(await screen.findByText('Người nộp tiền: Nguyễn Văn A')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /hủy thanh toán/i })).not.toBeInTheDocument();
  });

  it('initialId arriving after mount (created-payment handoff) triggers lookup', async () => {
    const { rerender } = renderWithProviders(<PaymentDetailLookup canCancel={false} initialId={null} />);
    expect(useReceiptQuery).toHaveBeenCalledWith(null);
    rerender(<PaymentDetailLookup canCancel={false} initialId={1001} />);
    expect(await screen.findByText('Người nộp tiền: Nguyễn Văn A')).toBeInTheDocument();
    expect(useReceiptQuery).toHaveBeenLastCalledWith(1001);
    expect(screen.getByLabelText(/mã thanh toán/i)).toHaveValue(1001);
  });

  it('ADMIN cancel submits reason, then refetches detail and calls onCancelled', async () => {
    const onCancelled = jest.fn();
    renderWithProviders(<PaymentDetailLookup canCancel onCancelled={onCancelled} />);
    doLookup();
    fireEvent.click(await screen.findByRole('button', { name: /^hủy thanh toán$/i }));
    fireEvent.change(screen.getByLabelText(/lý do hủy/i), { target: { value: 'Nộp nhầm' } });
    fireEvent.click(screen.getByRole('button', { name: /xác nhận hủy/i }));
    await waitFor(() => expect(mockCancel).toHaveBeenCalledWith({ id: 1001, reason: 'Nộp nhầm' }));
    await waitFor(() => expect(mockRefetch).toHaveBeenCalled());
    await waitFor(() => expect(onCancelled).toHaveBeenCalledWith(1001));
  });

  it('surfaces PERIOD_CLOSED (cancel context, 409) error', async () => {
    mockCancel.mockRejectedValueOnce(errors.axiosError(409, errors.periodClosedCancelError));
    renderWithProviders(<PaymentDetailLookup canCancel />);
    doLookup();
    fireEvent.click(await screen.findByRole('button', { name: /^hủy thanh toán$/i }));
    fireEvent.change(screen.getByLabelText(/lý do hủy/i), { target: { value: 'x' } });
    fireEvent.click(screen.getByRole('button', { name: /xác nhận hủy/i }));
    expect(await screen.findByText(/không thể hủy khoản nộp trong đợt thu đã chốt/i)).toBeInTheDocument();
  });

  it('surfaces PAYMENT_CANCELLED (409) error', async () => {
    mockCancel.mockRejectedValueOnce(errors.axiosError(409, errors.paymentCancelledError));
    renderWithProviders(<PaymentDetailLookup canCancel />);
    doLookup();
    fireEvent.click(await screen.findByRole('button', { name: /^hủy thanh toán$/i }));
    fireEvent.change(screen.getByLabelText(/lý do hủy/i), { target: { value: 'x' } });
    fireEvent.click(screen.getByRole('button', { name: /xác nhận hủy/i }));
    expect(await screen.findByText(/không thể hủy khoản nộp đã bị hủy/i)).toBeInTheDocument();
  });

  it('shows cancelReason exactly once (from ReceiptPrintView) and hides cancel button', async () => {
    useReceiptQuery.mockReturnValue({ data: billing.cancelledPaymentDetail, isLoading: false, isError: false, refetch: mockRefetch });
    renderWithProviders(<PaymentDetailLookup canCancel initialId={1001} />);
    const lines = await screen.findAllByText(/lý do hủy: nộp nhầm/i);
    expect(lines).toHaveLength(1);
    expect(screen.queryByRole('button', { name: /^hủy thanh toán$/i })).not.toBeInTheDocument();
  });
});
