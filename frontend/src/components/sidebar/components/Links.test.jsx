import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import Links, { isActivePath } from './Links';

const icon = <span aria-hidden="true">icon</span>;

const routes = [
  { name: 'Dashboard', layout: '/admin', path: '/dashboard', icon },
  { name: 'Users', layout: '/admin', path: '/users', icon },
  { name: 'Sign In', layout: '/auth', path: '/sign-in', icon },
  { name: 'Hidden Admin', layout: '/admin', path: '/hidden' },
  { name: 'Other Layout', layout: '/public', path: '/about', icon },
  {
    name: 'Main Pages',
    category: true,
    items: [
      { name: 'Nested One', layout: '/admin', path: '/nested-one', icon },
      { name: 'Nested Hidden', layout: '/admin', path: '/nested-hidden' },
    ],
  },
];

function renderLinks() {
  return renderWithProviders(
    <Links key={routes.map((r) => r.path)} routes={routes} />,
    {
      initialEntries: ['/admin/dashboard'],
    },
  );
}

describe('isActivePath (segment-exact matching)', () => {
  it('matches the exact path and nested paths only', () => {
    expect(isActivePath('/admin/users', '/admin/users')).toBe(true);
    expect(isActivePath('/admin/users/42', '/admin/users')).toBe(true);
    // Prefix collisions must not match: '/admin/residence' is not under
    // '/admin/users'.
    expect(isActivePath('/admin/residence', '/admin/users')).toBe(false);
    expect(isActivePath('/admin/residence-extra', '/admin/residence')).toBe(
      false,
    );
    expect(isActivePath('/admin/dashboard', '/admin/users')).toBe(false);
  });
});

describe('Links (SidebarLinks)', () => {
  it('renders icon-bearing entries for /admin and /auth layouts with layout+path hrefs', () => {
    renderLinks();

    expect(screen.getByRole('link', { name: /Dashboard/ })).toHaveAttribute(
      'href',
      '/admin/dashboard',
    );
    expect(screen.getByRole('link', { name: /Users/ })).toHaveAttribute(
      'href',
      '/admin/users',
    );
    expect(screen.getByRole('link', { name: /Sign In/ })).toHaveAttribute(
      'href',
      '/auth/sign-in',
    );
  });

  it('omits iconless entries and entries with other layouts', () => {
    renderLinks();

    expect(screen.queryByText('Hidden Admin')).not.toBeInTheDocument();
    expect(screen.queryByText('Other Layout')).not.toBeInTheDocument();
    expect(
      screen.queryByRole('link', { name: /Hidden Admin/ }),
    ).not.toBeInTheDocument();
  });

  it('when collapsed, hides labels and category heading but keeps links accessible by route name', () => {
    renderWithProviders(<Links routes={routes} collapsed />, {
      initialEntries: ['/admin/dashboard'],
    });

    expect(screen.queryByText('Dashboard')).not.toBeInTheDocument();
    expect(screen.queryByText('Main Pages')).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Dashboard' })).toHaveAttribute(
      'href',
      '/admin/dashboard',
    );
    expect(screen.getByRole('link', { name: 'Nested One' })).toHaveAttribute(
      'href',
      '/admin/nested-one',
    );
  });

  it('renders a category name as heading and recurses into its items', () => {
    renderLinks();

    expect(screen.getByText('Main Pages')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Nested One/ })).toHaveAttribute(
      'href',
      '/admin/nested-one',
    );
    expect(screen.queryByText('Nested Hidden')).not.toBeInTheDocument();
  });
});
