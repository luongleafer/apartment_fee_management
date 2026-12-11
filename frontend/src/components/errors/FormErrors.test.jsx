import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import FormErrors from './FormErrors';

describe('FormErrors', () => {
  it.each([
    ['undefined', undefined],
    ['null', null],
    ['an empty string', ''],
    ['an empty array', []],
  ])('renders nothing for %s', (_label, errors) => {
    // Chakra injects its hidden #__chakra_env span, so assert on content.
    expect(screen.queryByRole('presentation')).toBeNull();
  });

  it('renders a single string once', () => {
    renderWithProviders(<FormErrors errors="Something went wrong" />);

    expect(screen.getByText('Something went wrong')).toBeInTheDocument();
  });

  it('renders every item of an array', () => {
    const errors = ['Full name is required', 'Apartment is required'];

    renderWithProviders(<FormErrors errors={errors} />);

    errors.forEach((message) => {
      expect(screen.getByText(message)).toBeInTheDocument();
    });
    expect(screen.getAllByText(/is required$/)).toHaveLength(2);
  });
});
