import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import Brand from './Brand';

describe('Brand', () => {
  it('renders the BlueMoon text', () => {
    renderWithProviders(<Brand />);

    expect(screen.getByText('BlueMoon')).toBeInTheDocument();
  });

  it('does not render the BlueMoon text when collapsed', () => {
    renderWithProviders(<Brand collapsed />);

    expect(screen.queryByText('BlueMoon')).not.toBeInTheDocument();
  });
});
