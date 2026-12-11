import React from 'react';
import { Route, Routes } from 'react-router-dom';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import api from 'services/apiConfig';
import { identity } from 'test/fixtures';
import { renderWithProviders } from 'test/renderWithProviders';
import SignIn from './index';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { post: jest.fn() },
}));

const DASHBOARD_MARKER = 'DASHBOARD MARKER';

const password = identity.loginRequest.password;

function loginResponse(role, overrides = {}) {
  return {
    ...identity.loginResponse,
    user: {
      ...identity.loginResponse.user,
      role,
      mustChangePassword: false,
      ...overrides,
    },
  };
}

function makeToken(expSeconds) {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const payload = btoa(
    JSON.stringify({ sub: 'ketoan01', role: 'ACCOUNTANT', exp: expSeconds }),
  );
  return `${header}.${payload}.signature`;
}

function renderSignIn() {
  return renderWithProviders(
    <Routes>
      <Route path="/auth/sign-in" element={<SignIn />} />
      <Route path="/admin/dashboard" element={<div>{DASHBOARD_MARKER}</div>} />
    </Routes>,
    { initialEntries: ['/auth/sign-in'] },
  );
}

function typeCredentials(
  username = identity.loginRequest.username,
  secret = password,
) {
  fireEvent.change(screen.getByPlaceholderText('Username'), {
    target: { value: username },
  });
  fireEvent.change(screen.getByPlaceholderText('Min. 8 characters'), {
    target: { value: secret },
  });
}

function submit() {
  fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
}

describe('SignIn', () => {
  beforeEach(() => {
    api.post.mockReset();
    localStorage.clear();
    jest.spyOn(console, 'error').mockImplementation(() => {});
  });

  afterEach(() => {
    jest.restoreAllMocks();
    localStorage.clear();
  });

  it('requires both fields before calling the API', () => {
    renderSignIn();

    submit();

    expect(screen.getByText(/must not be empty/i)).toBeInTheDocument();
    expect(api.post).not.toHaveBeenCalled();
  });

  it('treats whitespace-only credentials as empty', () => {
    renderSignIn();

    typeCredentials('   ', '   ');
    submit();

    expect(screen.getByText(/must not be empty/i)).toBeInTheDocument();
    expect(api.post).not.toHaveBeenCalled();
  });

  it.each(['ADMIN', 'ACCOUNTANT', 'STAFF'])(
    'posts {username,password} for a %s user, stores the session and lands on the dashboard',
    async (role) => {
      const data = loginResponse(role);
      api.post.mockResolvedValue({ data });
      renderSignIn();

      typeCredentials(`  ${identity.loginRequest.username}  `);
      submit();

      await screen.findByText(DASHBOARD_MARKER);

      expect(api.post).toHaveBeenCalledTimes(1);
      expect(api.post).toHaveBeenCalledWith('/auth/login', {
        username: identity.loginRequest.username,
        password,
      });
      expect(localStorage.getItem('token')).toBe(data.token);
      expect(localStorage.getItem('user')).toBe(JSON.stringify(data.user));
    },
  );

  it('keeps the session but does not reach the dashboard when a password change is required', async () => {
    const data = loginResponse('ACCOUNTANT', { mustChangePassword: true });
    api.post.mockResolvedValue({ data });
    renderSignIn();

    typeCredentials();
    submit();

    expect(
      await screen.findByText(/password change required/i),
    ).toBeInTheDocument();
    expect(localStorage.getItem('token')).toBe(data.token);
    expect(localStorage.getItem('user')).toBe(JSON.stringify(data.user));
    expect(screen.queryByText(DASHBOARD_MARKER)).not.toBeInTheDocument();
  });

  it.each([
    ['BAD_CREDENTIALS', 'Sai tên đăng nhập hoặc mật khẩu'],
    ['ACCOUNT_LOCKED', 'Tài khoản đã bị khóa'],
  ])(
    'shows the server message for 401 %s and stays on the form',
    async (code, message) => {
      api.post.mockRejectedValue({
        response: { status: 401, data: { code, message } },
      });
      renderSignIn();

      typeCredentials();
      submit();

      expect(await screen.findByText(message)).toBeInTheDocument();
      expect(
        screen.getByRole('button', { name: 'Sign In' }),
      ).toBeInTheDocument();
      expect(screen.queryByText(DASHBOARD_MARKER)).not.toBeInTheDocument();
      expect(localStorage.getItem('token')).toBeNull();
      expect(localStorage.getItem('user')).toBeNull();
    },
  );

  it.each([
    ['missing token', { user: loginResponse('ADMIN').user }],
    ['missing user', { token: identity.loginResponse.token }],
    [
      'legacy ROLE_ prefixed role',
      {
        token: identity.loginResponse.token,
        user: { ...loginResponse('ADMIN').user, role: 'ROLE_ADMIN' },
      },
    ],
  ])('rejects a response with %s', async (_case, data) => {
    api.post.mockResolvedValue({ data });
    renderSignIn();

    typeCredentials();
    submit();

    expect(
      await screen.findByText(/login response is invalid/i),
    ).toBeInTheDocument();
    expect(screen.queryByText(DASHBOARD_MARKER)).not.toBeInTheDocument();
    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('user')).toBeNull();
  });

  it('redirects an already signed-in session without decoding its role', async () => {
    const exp = Math.floor(Date.now() / 1000) + 60 * 60;
    localStorage.setItem('token', makeToken(exp));
    renderSignIn();

    await screen.findByText(DASHBOARD_MARKER);

    expect(api.post).not.toHaveBeenCalled();
    expect(localStorage.getItem('token')).not.toBeNull();
  });

  it('does not redirect on reload while the stored user needs a password change', () => {
    const exp = Math.floor(Date.now() / 1000) + 60 * 60;
    localStorage.setItem('token', makeToken(exp));
    localStorage.setItem(
      'user',
      JSON.stringify({
        ...identity.loginResponse.user,
        role: 'ADMIN',
        mustChangePassword: true,
      }),
    );
    renderSignIn();

    expect(screen.queryByText(DASHBOARD_MARKER)).not.toBeInTheDocument();
    expect(screen.getByText(/password change required/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Sign In' })).toBeInTheDocument();
    expect(localStorage.getItem('token')).not.toBeNull();
  });

  it('drops an unreadable stored token and stays on the form', () => {
    localStorage.setItem('token', 'not-a-jwt');
    renderSignIn();

    expect(localStorage.getItem('token')).toBeNull();
    expect(screen.getByRole('button', { name: 'Sign In' })).toBeInTheDocument();
    expect(screen.queryByText(DASHBOARD_MARKER)).not.toBeInTheDocument();
  });
});
