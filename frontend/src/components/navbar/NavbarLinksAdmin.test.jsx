import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import HeaderLinks from './NavbarLinksAdmin';

jest.mock('components/sidebar/Sidebar', () => ({
  SidebarResponsive: ({ routes }) => (
    <div data-testid="mobile-routes">
      {(routes || []).map((route) => route.name).join('|')}
    </div>
  ),
}));

function seedStoredUser(role) {
  localStorage.clear();
  // No token: useMeQuery stays disabled, so NavbarLinksAdmin falls back to
  // the stored user (services/session.js:getStoredUser), never a JWT decode.
  localStorage.setItem('user', JSON.stringify({ id: 1, username: 'u', role }));
}

describe('NavbarLinksAdmin mobile drawer routes', () => {
  afterEach(() => {
    localStorage.clear();
  });

  it.each(['ACCOUNTANT', 'STAFF'])(
    'does not pass the Account Management route to SidebarResponsive for %s',
    (role) => {
      seedStoredUser(role);
      renderWithProviders(<HeaderLinks />);

      const names = screen.getByTestId('mobile-routes').textContent;
      expect(names).not.toContain('Account Management');
      expect(names).not.toContain('/admin/resident');
      expect(names).toContain('Admin Main Dashboard');
    },
  );

  it('passes the Account Management route to SidebarResponsive for ADMIN', () => {
    seedStoredUser('ADMIN');
    renderWithProviders(<HeaderLinks />);

    expect(screen.getByTestId('mobile-routes').textContent).toContain(
      'Account Management',
    );
  });

  it('clears the session immediately on logout (no delayed clear)', async () => {
    seedStoredUser('ADMIN');
    localStorage.setItem('expiresAt', new Date(Date.now() + 3600000).toISOString());
    localStorage.setItem('unrelated', 'keep-me');
    renderWithProviders(<HeaderLinks />);

    fireEvent.click(screen.getByText('Log out'));

    // Session keys are gone synchronously (no 2s token-valid window);
    // unrelated localStorage keys are preserved (no localStorage.clear()).
    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('user')).toBeNull();
    expect(localStorage.getItem('expiresAt')).toBeNull();
    expect(localStorage.getItem('unrelated')).toBe('keep-me');
  });

  it('prefers the authorized routes prop when the layout supplies it', () => {
    seedStoredUser('ADMIN');
    const authorized = [
      { name: 'Admin Main Dashboard', layout: '/admin', path: '/dashboard' },
    ];
    renderWithProviders(<HeaderLinks routes={authorized} />);

    expect(screen.getByTestId('mobile-routes').textContent).toBe(
      'Admin Main Dashboard',
    );
  });
});
