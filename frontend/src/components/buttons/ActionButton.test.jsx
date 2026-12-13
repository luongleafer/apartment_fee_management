import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import ActionButton from './ActionButton';

describe('ActionButton', () => {
  it('renders children and fires onClick', () => {
    const onClick = jest.fn();
    renderWithProviders(<ActionButton onClick={onClick}>Save changes</ActionButton>);

    const button = screen.getByRole('button', { name: 'Save changes' });
    expect(button).toBeInTheDocument();

    fireEvent.click(button);
    expect(onClick).toHaveBeenCalledTimes(1);
  });

  it('does not fire onClick while disabled', () => {
    const onClick = jest.fn();
    renderWithProviders(
      <ActionButton isDisabled onClick={onClick}>
        Save changes
      </ActionButton>,
    );

    const button = screen.getByRole('button', { name: 'Save changes' });
    expect(button).toBeDisabled();

    fireEvent.click(button);
    expect(onClick).not.toHaveBeenCalled();
  });

  it('forwards rest props such as type, aria-label and data attributes', () => {
    renderWithProviders(
      <ActionButton type="submit" aria-label="Persist form" data-testid="save-button">
        Save
      </ActionButton>,
    );

    const button = screen.getByRole('button', { name: 'Persist form' });
    expect(button).toHaveAttribute('type', 'submit');
    expect(screen.getByTestId('save-button')).toBe(button);
  });

  it('renders and is clickable with the whiteBrand variant', () => {
    const onClick = jest.fn();
    renderWithProviders(
      <ActionButton variant="whiteBrand" onClick={onClick}>
        Cancel
      </ActionButton>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(onClick).toHaveBeenCalledTimes(1);
  });

  it('renders and is clickable with an explicit color prop on the default darkBrand variant', () => {
    const onClick = jest.fn();
    renderWithProviders(
      <ActionButton color="red.500" onClick={onClick}>
        Danger
      </ActionButton>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Danger' }));
    expect(onClick).toHaveBeenCalledTimes(1);
  });
});
