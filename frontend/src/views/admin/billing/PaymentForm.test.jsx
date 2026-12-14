import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing, errors } from 'test/fixtures';
import PaymentForm from './PaymentForm';

function fillValid(overrides = {}) {
  fireEvent.change(screen.getByLabelText(/mã căn hộ/i), { target: { value: '2' } });
  fireEvent.change(screen.getByLabelText(/mã đợt thu/i), { target: { value: '7' } });
  fireEvent.change(screen.getByLabelText(/mã loại phí/i), { target: { value: '4' } });
  fireEvent.change(screen.getByLabelText(/số tiền/i), { target: { value: overrides.amount || '300000' } });
}

describe('PaymentForm (single payment)', () => {
  it('shows remaining for the seeded obligation', () => {
    renderWithProviders(<PaymentForm obligations={[billing.obligation]} onSubmit={jest.fn()} />);
    expect(screen.getByText(/còn lại/i)).toBeInTheDocument();
  });

  it('client validation blocks missing/invalid fields without submitting', async () => {
    const onSubmit = jest.fn();
    renderWithProviders(<PaymentForm obligations={[billing.obligation]} onSubmit={onSubmit} />);
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(await screen.findByText(/số tiền phải là số nguyên/i)).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('client overpayment feedback blocks submit', async () => {
    const onSubmit = jest.fn();
    renderWithProviders(<PaymentForm obligations={[billing.obligation]} onSubmit={onSubmit} />);
    fillValid({ amount: '9999999' });
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(await screen.findByText(/nộp thừa/i)).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('submits flat payload and shows created detail', async () => {
    const onSubmit = jest.fn().mockResolvedValue(billing.paymentDetail);
    const onCreated = jest.fn();
    renderWithProviders(<PaymentForm obligations={[]} onSubmit={onSubmit} onCreated={onCreated} />);
    fillValid();
    fireEvent.change(screen.getByLabelText(/người nộp tiền/i), { target: { value: 'Nguyễn Văn A' } });
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    await waitFor(() => expect(onSubmit).toHaveBeenCalledWith({
      apartmentId: 2, method: 'CASH', periodId: 7, feeTypeId: 4, amount: 300000, payerName: 'Nguyễn Văn A',
    }));
    expect(onCreated).toHaveBeenCalledWith(billing.paymentDetail);
    expect(await screen.findByText(/đã ghi nhận thanh toán/i)).toBeInTheDocument();
    // Form reset after success: amount cleared, cannot resubmit same payment.
    expect(screen.getByLabelText(/số tiền/i)).toHaveValue(null);
  });

  it('voluntary: empty obligationId is omitted from payload', async () => {
    const onSubmit = jest.fn().mockResolvedValue({ id: 1002 });
    renderWithProviders(<PaymentForm obligations={[]} onSubmit={onSubmit} />);
    fillValid();
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    await waitFor(() => expect(onSubmit).toHaveBeenCalled());
    const body = onSubmit.mock.calls[0][0];
    expect(body).not.toHaveProperty('obligationId');
    expect(body).not.toHaveProperty('householdId');
  });

  it.each([
    [422, errors.overpaymentError],
    [409, errors.periodNotOpenError],
    [409, errors.conflictPaymentError],
  ])('surfaces server error %s keeping the form', async (status, fixture) => {
    const onSubmit = jest.fn().mockRejectedValue(errors.axiosError(status, fixture));
    renderWithProviders(<PaymentForm obligations={[billing.obligation]} onSubmit={onSubmit} />);
    fillValid({ amount: '100000' });
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(await screen.findByText(new RegExp(fixture.message.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')))).toBeInTheDocument();
    // Form values retained.
    expect(screen.getByLabelText(/mã căn hộ/i)).toHaveValue(2);
  });
});
