import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import PaymentCancelModal from './PaymentCancelModal';

describe('PaymentCancelModal (boilerplate)', () => {
  it('canCancel=false renders nothing', () => {
    renderWithProviders(
      <PaymentCancelModal isOpen canCancel={false} payment={{ id: 1 }} onConfirm={jest.fn()} onClose={jest.fn()} />,
    );
    expect(screen.queryByText(/cancel payment/i)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/cancel reason/i)).not.toBeInTheDocument();
  });

  it('confirm disabled until reason typed; submits trimmed reason', () => {
    const onConfirm = jest.fn();
    renderWithProviders(
      <PaymentCancelModal isOpen canCancel payment={{ id: 1 }} onConfirm={onConfirm} onClose={jest.fn()} />,
    );
    const confirm = screen.getByRole('button', { name: /confirm cancel/i });
    expect(confirm).toBeDisabled();
    fireEvent.change(screen.getByLabelText(/cancel reason/i), { target: { value: '  sai số tiền  ' } });
    expect(confirm).not.toBeDisabled();
    fireEvent.click(confirm);
    expect(onConfirm).toHaveBeenCalledWith({ cancelReason: 'sai số tiền' });
  });

  it('resets reason on close/reopen and on payment change', () => {
    const onClose = jest.fn();
    const onConfirm = jest.fn();
    const { rerender } = renderWithProviders(
      <PaymentCancelModal isOpen canCancel payment={{ id: 1 }} onConfirm={onConfirm} onClose={onClose} />,
    );
    fireEvent.change(screen.getByLabelText(/cancel reason/i), { target: { value: 'first reason' } });
    expect(screen.getByRole('button', { name: /confirm cancel/i })).not.toBeDisabled();

    rerender(
      <PaymentCancelModal isOpen={false} canCancel payment={{ id: 1 }} onConfirm={onConfirm} onClose={onClose} />,
    );
    rerender(
      <PaymentCancelModal isOpen canCancel payment={{ id: 1 }} onConfirm={onConfirm} onClose={onClose} />,
    );
    expect(screen.getByLabelText(/cancel reason/i)).toHaveValue('');
    expect(screen.getByRole('button', { name: /confirm cancel/i })).toBeDisabled();

    // Switching to a different payment also resets.
    fireEvent.change(screen.getByLabelText(/cancel reason/i), { target: { value: 'second reason' } });
    rerender(
      <PaymentCancelModal isOpen canCancel payment={{ id: 2 }} onConfirm={onConfirm} onClose={onClose} />,
    );
    expect(screen.getByLabelText(/cancel reason/i)).toHaveValue('');
    expect(screen.getByRole('button', { name: /confirm cancel/i })).toBeDisabled();
  });
});
