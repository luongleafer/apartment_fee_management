import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import Links from './Links';

const icon = <span aria-hidden="true">icon</span>;

const routes = [
  { name: 'Dashboard', layout: '/admin', path: '/dashboard', icon },
  { name: 'Profile', layout: '/user', path: '/profile', icon },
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

describe('Links (SidebarLinks)', () => {
  it('renders icon-bearing entries for /admin, /user and /auth layouts with layout+path hrefs', () => {
    renderLinks();

    expect(screen.getByRole('link', { name: /Dashboard/ })).toHaveAttribute(
      'href',
      '/admin/dashboard',
    );
    expect(screen.getByRole('link', { name: /Profile/ })).toHaveAttribute(
      'href',
      '/user/profile',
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
