import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import PaymentCancelModal from './PaymentCancelModal';

describe('PaymentCancelModal (boilerplate)', () => {
  it('canCancel=false renders nothing', () => {
    renderWithProviders(
      <PaymentCancelModal isOpen canCancel={false} payment={{ id: 1 }} onConfirm={jest.fn()} onClose={jest.fn()} />,
    );
    expect(screen.queryByText(/hủy thanh toán/i)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/lý do hủy/i)).not.toBeInTheDocument();
  });

  it('confirm disabled until reason typed; submits trimmed reason', () => {
    const onConfirm = jest.fn();
    renderWithProviders(
      <PaymentCancelModal isOpen canCancel payment={{ id: 1 }} onConfirm={onConfirm} onClose={jest.fn()} />,
    );
    const confirm = screen.getByRole('button', { name: /^xác nhận hủy$/i });
    expect(confirm).toBeDisabled();
    fireEvent.change(screen.getByLabelText(/lý do hủy/i), { target: { value: '  sai số tiền  ' } });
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
    fireEvent.change(screen.getByLabelText(/lý do hủy/i), { target: { value: 'first reason' } });
    expect(screen.getByRole('button', { name: /^xác nhận hủy$/i })).not.toBeDisabled();

    rerender(
      <PaymentCancelModal isOpen={false} canCancel payment={{ id: 1 }} onConfirm={onConfirm} onClose={onClose} />,
    );
    rerender(
      <PaymentCancelModal isOpen canCancel payment={{ id: 1 }} onConfirm={onConfirm} onClose={onClose} />,
    );
    expect(screen.getByLabelText(/lý do hủy/i)).toHaveValue('');
    expect(screen.getByRole('button', { name: /^xác nhận hủy$/i })).toBeDisabled();

    // Switching to a different payment also resets.
    fireEvent.change(screen.getByLabelText(/lý do hủy/i), { target: { value: 'second reason' } });
    rerender(
      <PaymentCancelModal isOpen canCancel payment={{ id: 2 }} onConfirm={onConfirm} onClose={onClose} />,
    );
    expect(screen.getByLabelText(/lý do hủy/i)).toHaveValue('');
    expect(screen.getByRole('button', { name: /^xác nhận hủy$/i })).toBeDisabled();
  });
});
