import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing } from 'test/fixtures';
import PaymentForm from './PaymentForm';

describe('PaymentForm (boilerplate)', () => {
  it('renders obligation row with remaining', () => {
    renderWithProviders(
      <PaymentForm apartmentId={2} obligations={[billing.obligation]} onSubmit={jest.fn()} />,
    );
    expect(screen.getByText(/còn lại/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/mã khoản phải nộp 1/i)).toHaveValue(billing.obligation.id);
  });

  it('amount > remaining shows overpayment and does NOT call onSubmit', () => {
    const onSubmit = jest.fn();
    renderWithProviders(
      <PaymentForm apartmentId={2} obligations={[billing.obligation]} onSubmit={onSubmit} />,
    );
    fireEvent.change(screen.getByLabelText(/số tiền 1/i), { target: { value: '9999999' } });
    expect(screen.getByText(/nộp thừa/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('valid partial amount calls onSubmit with whitelisted items', () => {
    const onSubmit = jest.fn();
    renderWithProviders(
      <PaymentForm apartmentId={2} obligations={[billing.obligation]} onSubmit={onSubmit} />,
    );
    fireEvent.change(screen.getByLabelText(/số tiền 1/i), { target: { value: '300000' } });
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(onSubmit).toHaveBeenCalledTimes(1);
    const payload = onSubmit.mock.calls[0][0];
    expect(payload.apartmentId).toBe(2);
    expect(payload).not.toHaveProperty('householdId');
    expect(payload.items).toEqual([{ obligationId: 501, amount: 300000 }]);
  });

  it('reseeds untouched default row when obligations arrive async after mount', () => {
    const onSubmit = jest.fn();
    const { rerender } = renderWithProviders(
      <PaymentForm apartmentId={2} obligations={[]} onSubmit={onSubmit} />,
    );
    expect(screen.getByLabelText(/mã khoản phải nộp 1/i)).toHaveValue(null);

    rerender(
      <PaymentForm apartmentId={2} obligations={[billing.obligation]} onSubmit={onSubmit} />,
    );
    expect(screen.getByLabelText(/mã khoản phải nộp 1/i)).toHaveValue(billing.obligation.id);
    expect(screen.getByText(/còn lại/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/số tiền 1/i), { target: { value: '9999999' } });
    expect(screen.getByText(/nộp thừa/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('voluntary row submits periodId+feeTypeId without obligationId', () => {
    const onSubmit = jest.fn();
    renderWithProviders(
      <PaymentForm apartmentId={2} obligations={[billing.obligation]} onSubmit={onSubmit} />,
    );
    fireEvent.change(screen.getByLabelText(/loại mục 1/i), { target: { value: 'voluntary' } });
    fireEvent.change(screen.getByLabelText(/mã đợt thu 1/i), { target: { value: '7' } });
    fireEvent.change(screen.getByLabelText(/mã loại phí 1/i), { target: { value: '4' } });
    fireEvent.change(screen.getByLabelText(/số tiền 1/i), { target: { value: '100000' } });
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    const payload = onSubmit.mock.calls[0][0];
    expect(payload.items).toEqual([{ periodId: 7, feeTypeId: 4, amount: 100000 }]);
    expect(payload.items[0]).not.toHaveProperty('obligationId');
  });
});
