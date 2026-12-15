import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { Route, Routes } from 'react-router-dom';
import { renderWithProviders } from 'test/renderWithProviders';
import Dashboard, { contentWidthFor } from './index';

jest.mock('hooks/useMe', () => ({
  useMeQuery: () => ({ data: { role: 'ADMIN' } }),
}));

jest.mock('services/session', () => ({
  getStoredUser: () => null,
}));

jest.mock('components/navbar/Navbar.js', () => {
  const React = require('react');
  return function StubNavbar(props) {
    return React.createElement(
      'span',
      null,
      props.collapsed ? 'navbar-collapsed' : 'navbar-expanded',
    );
  };
});

jest.mock('components/sidebar/Sidebar.js', () => {
  const React = require('react');
  const { useContext } = React;
  const { SidebarContext } = require('contexts/SidebarContext');
  return function StubSidebar() {
    const { toggleSidebar, setToggleSidebar } = useContext(SidebarContext);
    return React.createElement(
      'div',
      null,
      React.createElement(
        'span',
        null,
        toggleSidebar ? 'collapsed' : 'expanded',
      ),
      React.createElement(
        'button',
        {
          type: 'button',
          onClick: () => setToggleSidebar((prev) => !prev),
        },
        'stub-toggle',
      ),
    );
  };
});

jest.mock('routes.js', () => {
  const React = require('react');
  const Dummy = () => React.createElement('div', null, 'Dummy route content');
  return {
    adminRoutes: [
      {
        name: 'Dashboard',
        layout: '/admin',
        path: '/dashboard',
        component: React.createElement(Dummy),
      },
    ],
  };
});

describe('Admin layout SidebarContext plumbing', () => {
  it('flips the shared collapse state via the stub sidebar and keeps rendering the route', () => {
    renderWithProviders(
      <Routes>
        <Route path="/admin/*" element={<Dashboard />} />
      </Routes>,
      { initialEntries: ['/admin/dashboard'] },
    );

    expect(screen.getByText('Dummy route content')).toBeInTheDocument();
    expect(screen.getByText('expanded')).toBeInTheDocument();
    expect(screen.getByText('navbar-expanded')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'stub-toggle' }));

    expect(screen.getByText('collapsed')).toBeInTheDocument();
    expect(screen.getByText('navbar-collapsed')).toBeInTheDocument();
    expect(screen.getByText('Dummy route content')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'stub-toggle' }));

    expect(screen.getByText('expanded')).toBeInTheDocument();
    expect(screen.getByText('navbar-expanded')).toBeInTheDocument();
    expect(screen.getByText('Dummy route content')).toBeInTheDocument();
  });
});

describe('contentWidthFor', () => {
  it('maps collapsed to the 80px offset and expanded to the 300px offset', () => {
    expect(contentWidthFor(true)).toBe('calc( 100% - 80px )');
    expect(contentWidthFor(false)).toBe('calc( 100% - 300px )');
  });
});
