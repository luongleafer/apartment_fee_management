import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import HeaderLinks from './NavbarLinksAdmin';

jest.mock('components/sidebar/Sidebar', () => ({
  SidebarResponsive: ({ routes }) => (
    <div data-testid="mobile-routes">
      {(routes || [])
        .map((route) => `${route.name}:${route.layout || ''}${route.path || ''}`)
        .join('|')}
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
      expect(names).not.toContain('Quản lý tài khoản');
      expect(names).not.toContain('/admin/users');
      expect(names).toContain('Bảng điều khiển');
    },
  );

  it('passes the Account Management route to SidebarResponsive for ADMIN', () => {
    seedStoredUser('ADMIN');
    renderWithProviders(<HeaderLinks />);

    const text = screen.getByTestId('mobile-routes').textContent;
    expect(text).toContain('Quản lý tài khoản');
    expect(text).toContain('/admin/users');
  });

  it('clears the session immediately on logout (no delayed clear)', async () => {
    seedStoredUser('ADMIN');
    localStorage.setItem('expiresAt', new Date(Date.now() + 3600000).toISOString());
    localStorage.setItem('unrelated', 'keep-me');
    renderWithProviders(<HeaderLinks />);

    fireEvent.click(screen.getByText('Đăng xuất'));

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
      { name: 'Bảng điều khiển', layout: '/admin', path: '/dashboard' },
    ];
    renderWithProviders(<HeaderLinks routes={authorized} />);

    expect(screen.getByTestId('mobile-routes').textContent).toContain(
      'Bảng điều khiển:/admin/dashboard',
    );
  });
});
