import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import Sidebar from './Sidebar';
import { SidebarContext } from 'contexts/SidebarContext';

const icon = <span aria-hidden="true">icon</span>;

const routes = [
  { name: 'Dashboard', layout: '/admin', path: '/dashboard', icon },
  { name: 'Users', layout: '/admin', path: '/users', icon },
];

describe('Sidebar collapse toggle', () => {
  it('starts expanded, collapses on click, and keeps link accessible names', () => {
    renderWithProviders(<Sidebar routes={routes} />, {
      initialEntries: ['/admin/dashboard'],
    });

    const toggle = screen.getByRole('button', {
      name: 'Thu gọn thanh bên',
    });
    expect(toggle).toHaveAttribute('aria-expanded', 'true');

    fireEvent.click(toggle);

    const flippedToggle = screen.getByRole('button', {
      name: 'Mở rộng thanh bên',
    });
    expect(flippedToggle).toHaveAttribute('aria-expanded', 'false');

    expect(screen.getByRole('link', { name: 'Dashboard' })).toHaveAttribute(
      'href',
      '/admin/dashboard',
    );
    expect(screen.getByRole('link', { name: 'Users' })).toHaveAttribute(
      'href',
      '/admin/users',
    );
    // Brand and link labels are hidden when collapsed.
    expect(screen.queryByText('BlueMoon')).not.toBeInTheDocument();

    fireEvent.click(flippedToggle);

    expect(
      screen.getByRole('button', { name: 'Thu gọn thanh bên' }),
    ).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByText('BlueMoon')).toBeInTheDocument();
  });

  it('starts collapsed and dispatches an updater to the provider when toggleSidebar is true', () => {
    const setToggleSidebar = jest.fn();

    renderWithProviders(
      <SidebarContext.Provider
        value={{ toggleSidebar: true, setToggleSidebar }}
      >
        <Sidebar routes={routes} />
      </SidebarContext.Provider>,
      { initialEntries: ['/admin/dashboard'] },
    );

    const toggle = screen.getByRole('button', {
      name: 'Mở rộng thanh bên',
    });
    expect(toggle).toHaveAttribute('aria-expanded', 'false');
    expect(screen.queryByText('BlueMoon')).not.toBeInTheDocument();

    fireEvent.click(toggle);

    expect(setToggleSidebar).toHaveBeenCalledTimes(1);
    const updater = setToggleSidebar.mock.calls[0][0];
    expect(typeof updater).toBe('function');
    expect(updater(true)).toBe(false);
  });

  it('starts expanded when the provider toggleSidebar is false', () => {
    const setToggleSidebar = jest.fn();

    renderWithProviders(
      <SidebarContext.Provider
        value={{ toggleSidebar: false, setToggleSidebar }}
      >
        <Sidebar routes={routes} />
      </SidebarContext.Provider>,
      { initialEntries: ['/admin/dashboard'] },
    );

    const toggle = screen.getByRole('button', {
      name: 'Thu gọn thanh bên',
    });
    expect(toggle).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByText('BlueMoon')).toBeInTheDocument();

    fireEvent.click(toggle);

    expect(setToggleSidebar).toHaveBeenCalledTimes(1);
    const updater = setToggleSidebar.mock.calls[0][0];
    expect(typeof updater).toBe('function');
    expect(updater(false)).toBe(true);
  });
});
