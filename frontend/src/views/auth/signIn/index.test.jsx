import React from 'react';
import { Route, Routes } from 'react-router-dom';
import { fireEvent, screen } from '@testing-library/react';
import api from 'services/apiConfig';
import { identity } from 'test/fixtures';
import { renderWithProviders } from 'test/renderWithProviders';
import SignIn from './index';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { post: jest.fn() },
}));

const DASHBOARD_MARKER = 'DASHBOARD MARKER';
const CHANGE_PASSWORD_MARKER = 'CHANGE PASSWORD MARKER';

const password = identity.loginRequest.password;

function loginResponse(role, overrides = {}) {
  return {
    ...identity.loginResponse,
    // Override the fixture's past expiresAt with a valid future one so login
    // success exercises a still-valid expiry.
    expiresAt: new Date(Date.now() + 3600e3).toISOString(),
    user: {
      ...identity.loginResponse.user,
      role,
      mustChangePassword: false,
      ...overrides,
    },
  };
}

function futureExpiresAt() {
  return new Date(Date.now() + 60 * 60 * 1000).toISOString();
}

function renderSignIn() {
  return renderWithProviders(
    <Routes>
      <Route path="/auth/sign-in" element={<SignIn />} />
      <Route path="/admin/dashboard" element={<div>{DASHBOARD_MARKER}</div>} />
      <Route path="/auth/change-password" element={<div>{CHANGE_PASSWORD_MARKER}</div>} />
    </Routes>,
    { initialEntries: ['/auth/sign-in'] },
  );
}

function typeCredentials(
  username = identity.loginRequest.username,
  secret = password,
) {
  fireEvent.change(screen.getByPlaceholderText('Tên đăng nhập'), {
    target: { value: username },
  });
  fireEvent.change(screen.getByPlaceholderText('Tối thiểu 8 ký tự'), {
    target: { value: secret },
  });
}

function submit() {
  fireEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }));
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

    expect(screen.getByText(/không được để trống/i)).toBeInTheDocument();
    expect(api.post).not.toHaveBeenCalled();
  });

  it('renders the username field as text (not email) inside a form', () => {
    renderSignIn();

    const username = screen.getByPlaceholderText('Tên đăng nhập');
    expect(username).toHaveAttribute('type', 'text');
    expect(username.closest('form')).not.toBeNull();
    expect(screen.getByRole('button', { name: 'Đăng nhập' })).toHaveAttribute(
      'type',
      'submit',
    );
  });

  it('renders no decorative remember-login checkbox', () => {
    renderSignIn();

    expect(screen.queryByLabelText(/Ghi nhớ đăng nhập/i)).not.toBeInTheDocument();
    expect(screen.queryByText('Ghi nhớ đăng nhập')).not.toBeInTheDocument();
  });

  it('submits via form submission (Enter key path)', async () => {
    const data = loginResponse('ADMIN');
    api.post.mockResolvedValue({ data });
    renderSignIn();

    typeCredentials();
    fireEvent.submit(screen.getByPlaceholderText('Tên đăng nhập').closest('form'));

    await screen.findByText(DASHBOARD_MARKER);
    expect(api.post).toHaveBeenCalledTimes(1);
  });

  it('treats whitespace-only credentials as empty', () => {
    renderSignIn();

    typeCredentials('   ', '   ');
    submit();

    expect(screen.getByText(/không được để trống/i)).toBeInTheDocument();
    expect(api.post).not.toHaveBeenCalled();
  });

  it.each(['ADMIN', 'ACCOUNTANT', 'STAFF'])(
    'posts {username,password} for a %s user, stores token+expiresAt+user and lands on the dashboard',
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
      expect(localStorage.getItem('expiresAt')).toBe(data.expiresAt);
      expect(localStorage.getItem('user')).toBe(JSON.stringify(data.user));
    },
  );

  it('navigates to change-password when mustChangePassword login succeeds', async () => {
    const data = loginResponse('ACCOUNTANT', { mustChangePassword: true });
    api.post.mockResolvedValue({ data });
    renderSignIn();

    typeCredentials();
    submit();

    expect(await screen.findByText(CHANGE_PASSWORD_MARKER)).toBeInTheDocument();
    expect(localStorage.getItem('token')).toBe(data.token);
    expect(localStorage.getItem('expiresAt')).toBe(data.expiresAt);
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
      expect(screen.getByRole('button', { name: 'Đăng nhập' })).toBeInTheDocument();
      expect(screen.queryByText(DASHBOARD_MARKER)).not.toBeInTheDocument();
      expect(localStorage.getItem('token')).toBeNull();
      expect(localStorage.getItem('user')).toBeNull();
    },
  );

  it.each([
    ['missing token', { expiresAt: identity.loginResponse.expiresAt, user: loginResponse('ADMIN').user }],
    ['missing user', { token: identity.loginResponse.token, expiresAt: identity.loginResponse.expiresAt }],
    ['missing expiresAt', { token: identity.loginResponse.token, user: loginResponse('ADMIN').user }],
    [
      'legacy ROLE_ prefixed role',
      {
        token: identity.loginResponse.token,
        expiresAt: identity.loginResponse.expiresAt,
        user: { ...loginResponse('ADMIN').user, role: 'ROLE_ADMIN' },
      },
    ],
  ])('rejects a response with %s', async (_case, data) => {
    api.post.mockResolvedValue({ data });
    renderSignIn();

    typeCredentials();
    submit();

    expect(await screen.findByText(/phản hồi đăng nhập không hợp lệ/i)).toBeInTheDocument();
    expect(screen.queryByText(DASHBOARD_MARKER)).not.toBeInTheDocument();
    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('user')).toBeNull();
    expect(localStorage.getItem('expiresAt')).toBeNull();
  });

  it('rejects a response with malformed expiresAt', async () => {
    const data = { ...loginResponse('ADMIN'), expiresAt: 'not-a-date' };
    api.post.mockResolvedValue({ data });
    renderSignIn();

    typeCredentials();
    submit();

    expect(await screen.findByText(/phản hồi đăng nhập không hợp lệ/i)).toBeInTheDocument();
    expect(screen.queryByText(DASHBOARD_MARKER)).not.toBeInTheDocument();
    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('expiresAt')).toBeNull();
  });

  it('redirects an already signed-in session based on stored expiresAt', async () => {
    localStorage.setItem('token', 'dummy-token');
    localStorage.setItem('expiresAt', futureExpiresAt());
    localStorage.setItem(
      'user',
      JSON.stringify({ ...identity.loginResponse.user, mustChangePassword: false }),
    );
    renderSignIn();

    await screen.findByText(DASHBOARD_MARKER);

    expect(api.post).not.toHaveBeenCalled();
    expect(localStorage.getItem('token')).not.toBeNull();
  });

  it('does not redirect to the dashboard on mount with expired expiresAt', () => {
    localStorage.setItem('token', 'dummy-token');
    localStorage.setItem('expiresAt', new Date(Date.now() - 60000).toISOString());
    localStorage.setItem(
      'user',
      JSON.stringify({ ...identity.loginResponse.user, mustChangePassword: false }),
    );
    renderSignIn();

    expect(screen.getByRole('button', { name: 'Đăng nhập' })).toBeInTheDocument();
    expect(screen.queryByText(DASHBOARD_MARKER)).not.toBeInTheDocument();
    expect(localStorage.getItem('token')).toBeNull();
  });

  it('navigates to change-password on mount when the stored user must change password', async () => {
    localStorage.setItem('token', 'dummy-token');
    localStorage.setItem('expiresAt', futureExpiresAt());
    localStorage.setItem(
      'user',
      JSON.stringify({
        ...identity.loginResponse.user,
        role: 'ADMIN',
        mustChangePassword: true,
      }),
    );
    renderSignIn();

    expect(await screen.findByText(CHANGE_PASSWORD_MARKER)).toBeInTheDocument();
    expect(screen.queryByText(DASHBOARD_MARKER)).not.toBeInTheDocument();
    expect(localStorage.getItem('token')).not.toBeNull();
  });

  it('does not drop a token without expiresAt on mount (bootstrap/401 decides)', async () => {
    localStorage.setItem('token', 'dummy-token');
    localStorage.setItem(
      'user',
      JSON.stringify({ ...identity.loginResponse.user, mustChangePassword: false }),
    );
    renderSignIn();

    await screen.findByText(DASHBOARD_MARKER);
    expect(localStorage.getItem('token')).not.toBeNull();
  });
});
