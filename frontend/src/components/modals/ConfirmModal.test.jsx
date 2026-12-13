import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import ConfirmModal from './ConfirmModal';

function renderModal(props = {}) {
  const onClose = jest.fn();
  const onConfirm = jest.fn();

  const { value } = renderWithProviders(
    <ConfirmModal
      isOpen
      onClose={onClose}
      title="Remove account"
      message="Remove this account?"
      onConfirm={onConfirm}
      {...props}
    />,
  );

  return { ...value, onClose, onConfirm };
}

describe('ConfirmModal', () => {
  it('renders no title or message while closed', () => {
    renderModal({ isOpen: false });

    expect(screen.queryByText('Remove account')).not.toBeInTheDocument();
    expect(screen.queryByText('Remove this account?')).not.toBeInTheDocument();
  });

  it('renders the title and the message as the body fallback', () => {
    renderModal();

    expect(screen.getByText('Remove account')).toBeInTheDocument();
    expect(screen.getByText('Remove this account?')).toBeInTheDocument();
  });

  it('lets children override the message body', () => {
    renderModal({ children: <p>Custom body</p> });

    expect(screen.getByText('Custom body')).toBeInTheDocument();
    expect(screen.queryByText('Remove this account?')).not.toBeInTheDocument();
  });

  it('calls onConfirm when the confirm button is clicked', () => {
    const { onConfirm } = renderModal();

    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));

    expect(onConfirm).toHaveBeenCalledTimes(1);
  });

  it('calls onClose when the cancel button is clicked', () => {
    const { onClose } = renderModal();

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('uses custom confirm and cancel labels', () => {
    renderModal({ confirmLabel: 'Delete', cancelLabel: 'Keep' });

    expect(screen.getByRole('button', { name: 'Delete' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Keep' })).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Confirm' }),
    ).not.toBeInTheDocument();
  });

  it('disables the confirm button and marks it as loading while confirming', () => {
    renderModal({ isConfirming: true });

    // Chakra's ButtonSpinner also renders "Loading..." inside the button, so
    // the accessible name is "Loading... Confirm" while confirming.
    const confirmButton = screen.getByRole('button', { name: /Confirm/ });

    expect(confirmButton).toBeDisabled();
    expect(confirmButton).toHaveAttribute('data-loading');
  });

  it('forwards confirmProps and cancelProps to the buttons', () => {
    renderModal({
      confirmProps: { isDisabled: true },
      cancelProps: { isDisabled: true },
    });

    expect(screen.getByRole('button', { name: 'Confirm' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Cancel' })).toBeDisabled();
  });
});
