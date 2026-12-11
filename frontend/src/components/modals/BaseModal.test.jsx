import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import BaseModal from './BaseModal';

function renderBaseModal(props = {}) {
  const onClose = jest.fn();
  const result = renderWithProviders(
    <BaseModal isOpen onClose={onClose} title="Details" {...props}>
      <p>Body content</p>
    </BaseModal>,
  );
  return { ...result, onClose };
}

describe('BaseModal', () => {
  it('renders title and children when open', () => {
    renderBaseModal();

    expect(screen.getByText('Details')).toBeInTheDocument();
    expect(screen.getByText('Body content')).toBeInTheDocument();
  });

  it('renders nothing visible when closed', () => {
    renderBaseModal({ isOpen: false });

    expect(screen.queryByText('Details')).not.toBeInTheDocument();
    expect(screen.queryByText('Body content')).not.toBeInTheDocument();
  });

  it('renders footer content when the footer prop is provided', () => {
    renderBaseModal({ footer: <button type="button">Save footer</button> });

    expect(screen.getByRole('button', { name: 'Save footer' })).toBeInTheDocument();
    expect(screen.getByText('Body content')).toBeInTheDocument();
  });

  it('renders no footer content when footer is undefined', () => {
    const { container } = renderBaseModal();

    // No ModalFooter element is rendered at all.
    expect(container.querySelector('.chakra-modal__footer')).toBeNull();
    expect(screen.getByText('Body content')).toBeInTheDocument();
  });

  it('wraps body and footer in a form carrying formProps and submits', () => {
    const onSubmit = jest.fn((event) => event.preventDefault());
    renderBaseModal({
      formProps: { onSubmit, 'data-testid': 'modal-form' },
      footer: <button type="submit">Submit form</button>,
    });

    const form = screen.getByTestId('modal-form');
    expect(form.tagName).toBe('FORM');
    expect(form).toContainElement(screen.getByText('Body content'));
    expect(form).toContainElement(screen.getByRole('button', { name: 'Submit form' }));

    fireEvent.click(screen.getByRole('button', { name: 'Submit form' }));
    expect(onSubmit).toHaveBeenCalledTimes(1);
  });

  it('without formProps renders no form element', () => {
    const { container } = renderBaseModal({ footer: <span>Footer note</span> });

    expect(container.querySelector('form')).toBeNull();
    expect(screen.getByText('Details')).toBeInTheDocument();
  });

  it('shows the close button by default and calls onClose when clicked', () => {
    const { onClose } = renderBaseModal();

    const closeButton = screen.getByRole('button', { name: 'Close' });
    expect(closeButton).not.toBeDisabled();

    fireEvent.click(closeButton);
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('hides the close button when showCloseButton is false', () => {
    renderBaseModal({ showCloseButton: false });

    expect(screen.queryByRole('button', { name: 'Close' })).not.toBeInTheDocument();
    expect(screen.getByText('Body content')).toBeInTheDocument();
  });

  it('disables the close button when isCloseButtonDisabled is set', () => {
    const { onClose } = renderBaseModal({ isCloseButtonDisabled: true });

    const closeButton = screen.getByRole('button', { name: 'Close' });
    expect(closeButton).toBeDisabled();

    fireEvent.click(closeButton);
    expect(onClose).not.toHaveBeenCalled();
  });
});
