import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing, errors } from 'test/fixtures';
import PaymentForm from './PaymentForm';

describe('PaymentForm staged state', () => {
  it('keeps validation visible but does not submit while billing decision 7 is unresolved', () => {
    const onSubmit = jest.fn();
    renderWithProviders(
      <PaymentForm obligations={[billing.obligation]} onSubmit={onSubmit} />,
    );
    expect(screen.getByText(/chưa thể ghi nhận thanh toán/i)).toBeInTheDocument();
    expect(screen.getByText(/còn lại/i)).toBeInTheDocument();
    const submit = screen.getByRole('button', { name: /^ghi nhận thanh toán$/i });
    expect(submit).toBeDisabled();
    fireEvent.click(submit);
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('shows client overpayment feedback without issuing a request', () => {
    const onSubmit = jest.fn();
    renderWithProviders(
      <PaymentForm obligations={[billing.obligation]} onSubmit={onSubmit} />,
    );
    fireEvent.change(screen.getByLabelText(/số tiền 1/i), { target: { value: '9999999' } });
    expect(screen.getByText(/nộp thừa/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('shows the server OVERPAYMENT code without enabling submission', () => {
    const onSubmit = jest.fn();
    renderWithProviders(
      <PaymentForm
        obligations={[billing.obligation]}
        onSubmit={onSubmit}
        serverError={errors.axiosError(422, errors.overpaymentError)}
      />,
    );
    expect(screen.getByText(/nộp thừa/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i })).toBeDisabled();
    expect(onSubmit).not.toHaveBeenCalled();
  });
});
