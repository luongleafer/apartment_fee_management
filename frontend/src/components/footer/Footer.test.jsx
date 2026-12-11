import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import Footer from './Footer';

describe('Footer', () => {
  it('renders the current-year copyright by default', () => {
    renderWithProviders(<Footer />);

    const year = new Date().getFullYear();
    expect(
      screen.getByText(new RegExp(`© ${year} BlueMoon\\. All Rights Reserved\\.`)),
    ).toBeInTheDocument();
  });

  // The variant prop only changes responsive padding (not asserted under jsdom);
  // the copyright text itself renders the same for the auth variant.
  it('also renders the copyright text for the auth variant', () => {
    renderWithProviders(<Footer variant="auth" />);

    expect(screen.getByText(/BlueMoon\. All Rights Reserved\./)).toBeInTheDocument();
  });
});
