import React from 'react';
import { Route, Routes } from 'react-router-dom';
import { act, screen, waitFor } from '@testing-library/react';
import AuthGuard from './AuthGuard';
import { renderWithProviders } from 'test/renderWithProviders';
import { getMe } from 'services/identityApi';
import { identity } from 'test/fixtures';

jest.mock('services/identityApi', () => {
  const actual = jest.requireActual('services/identityApi');
  return { ...actual, getMe: jest.fn(), updateMe: jest.fn(), changePassword: jest.fn() };
});

const PROTECTED = 'PROTECTED';
const SIGNIN = 'SIGNIN';
const CHANGE_PASSWORD = 'CHANGE PASSWORD';

function GuardedApp() {
  return (
    <Routes>
      <Route
        path="/"
        element={
          <AuthGuard>
            <div>{PROTECTED}</div>
          </AuthGuard>
        }
      />
      <Route path="/auth/sign-in" element={<div>{SIGNIN}</div>} />
      <Route path="/auth/change-password" element={<div>{CHANGE_PASSWORD}</div>} />
    </Routes>
  );
}

function futureExpiresAt(ms = 60 * 60 * 1000) {
  return new Date(Date.now() + ms).toISOString();
}

function seedSession({ expiresAt, user } = {}) {
  localStorage.setItem('token', 'dummy-token');
  if (expiresAt) localStorage.setItem('expiresAt', expiresAt);
  if (user) localStorage.setItem('user', JSON.stringify(user));
}

describe('AuthGuard', () => {
  beforeEach(() => {
    localStorage.clear();
    jest.spyOn(console, 'error').mockImplementation(() => {});
    getMe.mockResolvedValue(identity.meResponse);
  });

  afterEach(() => {
    jest.useRealTimers();
    jest.restoreAllMocks();
    localStorage.clear();
  });

  it('redirects to sign-in when no token is stored', async () => {
    renderWithProviders(<GuardedApp />);

    expect(await screen.findByText(SIGNIN)).toBeInTheDocument();
    expect(screen.queryByText(PROTECTED)).not.toBeInTheDocument();
    expect(getMe).not.toHaveBeenCalled();
  });

  it('clears stale session keys in the no-token branch before redirecting', async () => {
    localStorage.setItem('user', JSON.stringify(identity.meResponse));
    localStorage.setItem('expiresAt', futureExpiresAt());
    renderWithProviders(<GuardedApp />);

    expect(await screen.findByText(SIGNIN)).toBeInTheDocument();
    expect(localStorage.getItem('user')).toBeNull();
    expect(localStorage.getItem('expiresAt')).toBeNull();
    expect(localStorage.getItem('token')).toBeNull();
  });

  it('redirects to sign-in and clears the session for a past expiresAt', async () => {
    seedSession({
      expiresAt: new Date(Date.now() - 60000).toISOString(),
      user: identity.meResponse,
    });
    renderWithProviders(<GuardedApp />);

    expect(await screen.findByText(SIGNIN)).toBeInTheDocument();
    expect(screen.queryByText(PROTECTED)).not.toBeInTheDocument();
    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('expiresAt')).toBeNull();
  });

  it('renders the protected content for a future expiresAt and bootstraps via GET /me', async () => {
    seedSession({
      expiresAt: futureExpiresAt(),
      user: { ...identity.meResponse, fullName: 'Stale Name' },
    });
    renderWithProviders(<GuardedApp />);

    expect(screen.getByText(PROTECTED)).toBeInTheDocument();
    expect(getMe).toHaveBeenCalled();
    await waitFor(() =>
      expect(JSON.parse(localStorage.getItem('user'))).toEqual(identity.meResponse),
    );
  });

  it('redirects to change-password when GET /me says mustChangePassword (stored user says false)', async () => {
    getMe.mockResolvedValue({ ...identity.meResponse, mustChangePassword: true });
    seedSession({
      expiresAt: futureExpiresAt(),
      user: { ...identity.meResponse, mustChangePassword: false },
    });
    renderWithProviders(<GuardedApp />);

    expect(await screen.findByText(CHANGE_PASSWORD)).toBeInTheDocument();
    expect(screen.queryByText(PROTECTED)).not.toBeInTheDocument();
  });

  it('redirects to change-password based on the stored user before /me resolves', async () => {
    getMe.mockImplementation(() => new Promise(() => {}));
    seedSession({
      expiresAt: futureExpiresAt(),
      user: { ...identity.meResponse, mustChangePassword: true },
    });
    renderWithProviders(<GuardedApp />);

    expect(await screen.findByText(CHANGE_PASSWORD)).toBeInTheDocument();
  });

  it('redirects as soon as expiresAt passes while mounted (60s interval)', () => {
    jest.useFakeTimers('modern');
    jest.setSystemTime(new Date('2026-12-11T10:00:00Z'));
    seedSession({
      expiresAt: new Date(Date.now() + 90000).toISOString(),
      user: identity.meResponse,
    });

    renderWithProviders(<GuardedApp />);

    expect(screen.getByText(PROTECTED)).toBeInTheDocument();

    act(() => {
      jest.advanceTimersByTime(60000);
    });
    expect(screen.getByText(PROTECTED)).toBeInTheDocument();

    act(() => {
      jest.advanceTimersByTime(60000);
    });
    expect(screen.getByText(SIGNIN)).toBeInTheDocument();
    expect(screen.queryByText(PROTECTED)).not.toBeInTheDocument();
    expect(localStorage.getItem('token')).toBeNull();
  });

  it('clears its expiry interval on unmount', () => {
    jest.useFakeTimers('modern');
    jest.setSystemTime(new Date('2026-12-11T10:00:00Z'));
    const setIntervalSpy = jest.spyOn(global, 'setInterval');
    const clearIntervalSpy = jest.spyOn(global, 'clearInterval');
    seedSession({ expiresAt: futureExpiresAt(), user: identity.meResponse });

    const { unmount } = renderWithProviders(<GuardedApp />);

    const intervalIds = setIntervalSpy.mock.results.map((result) => result.value);
    expect(intervalIds).not.toHaveLength(0);

    unmount();

    const clearedIds = clearIntervalSpy.mock.calls.map(([id]) => id);
    expect(clearedIds.some((id) => intervalIds.includes(id))).toBe(true);
  });
});
