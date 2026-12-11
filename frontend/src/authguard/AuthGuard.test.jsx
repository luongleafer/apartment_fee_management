import React from 'react';
import { Route, Routes } from 'react-router-dom';
import { act, screen } from '@testing-library/react';
import AuthGuard from './AuthGuard';
import { renderWithProviders } from 'test/renderWithProviders';

const PROTECTED = 'PROTECTED';
const SIGNIN = 'SIGNIN';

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
    </Routes>
  );
}

function makeToken(expSeconds) {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: 'ketoan01', exp: expSeconds }));
  return `${header}.${payload}.signature`;
}

const nowSeconds = () => Math.floor(Date.now() / 1000);

describe('AuthGuard', () => {
  beforeEach(() => {
    localStorage.clear();
    jest.spyOn(console, 'error').mockImplementation(() => {});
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
  });

  it('redirects to sign-in for a malformed token', async () => {
    localStorage.setItem('token', 'not-a-jwt');
    renderWithProviders(<GuardedApp />);

    expect(await screen.findByText(SIGNIN)).toBeInTheDocument();
    expect(screen.queryByText(PROTECTED)).not.toBeInTheDocument();
  });

  it('redirects to sign-in when the token has expired', async () => {
    localStorage.setItem('token', makeToken(nowSeconds() - 60));
    renderWithProviders(<GuardedApp />);

    expect(await screen.findByText(SIGNIN)).toBeInTheDocument();
    expect(screen.queryByText(PROTECTED)).not.toBeInTheDocument();
  });

  it('renders the protected content for a valid token', () => {
    localStorage.setItem('token', makeToken(nowSeconds() + 60 * 60));
    renderWithProviders(<GuardedApp />);

    expect(screen.getByText(PROTECTED)).toBeInTheDocument();
    expect(screen.queryByText(SIGNIN)).not.toBeInTheDocument();
  });

  it('redirects as soon as the token expires while mounted', () => {
    jest.useFakeTimers('modern');
    jest.setSystemTime(new Date('2026-12-11T10:00:00Z'));
    localStorage.setItem('token', makeToken(nowSeconds() + 90));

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
  });

  it('clears its expiry interval on unmount', () => {
    jest.useFakeTimers('modern');
    jest.setSystemTime(new Date('2026-12-11T10:00:00Z'));
    const setIntervalSpy = jest.spyOn(global, 'setInterval');
    const clearIntervalSpy = jest.spyOn(global, 'clearInterval');
    localStorage.setItem('token', makeToken(nowSeconds() + 60 * 60));

    const { unmount } = renderWithProviders(<GuardedApp />);

    const intervalIds = setIntervalSpy.mock.results.map((result) => result.value);
    expect(intervalIds).not.toHaveLength(0);

    unmount();

    const clearedIds = clearIntervalSpy.mock.calls.map(([id]) => id);
    expect(clearedIds.some((id) => intervalIds.includes(id))).toBe(true);
  });
});
