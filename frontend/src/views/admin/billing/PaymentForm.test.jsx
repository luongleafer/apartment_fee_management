import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing, errors } from 'test/fixtures';
import PaymentForm from './PaymentForm';

describe('PaymentForm staged state', () => {
  it('keeps validation visible but does not submit while the submit path is not yet implemented', () => {
    renderWithProviders(
      <PaymentForm obligations={[billing.obligation]} />,
    );
    expect(screen.getByText(/chưa thể ghi nhận thanh toán/i)).toBeInTheDocument();
    expect(screen.getByText(/còn lại/i)).toBeInTheDocument();
    const submit = screen.getByRole('button', { name: /^ghi nhận thanh toán$/i });
    expect(submit).toBeDisabled();
  });

  it('shows client overpayment feedback without issuing a request', () => {
    renderWithProviders(
      <PaymentForm obligations={[billing.obligation]} />,
    );
    fireEvent.change(screen.getByLabelText(/số tiền 1/i), { target: { value: '9999999' } });
    expect(screen.getByText(/nộp thừa/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i })).toBeDisabled();
  });

  it('shows the server OVERPAYMENT code without enabling submission', () => {
    renderWithProviders(
      <PaymentForm
        obligations={[billing.obligation]}
        serverError={errors.axiosError(422, errors.overpaymentError)}
      />,
    );
    expect(screen.getByText(/nộp thừa/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i })).toBeDisabled();
  });
});
