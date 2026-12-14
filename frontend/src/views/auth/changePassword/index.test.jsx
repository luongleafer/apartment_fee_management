import React from 'react';
import { Route, Routes } from 'react-router-dom';
import { fireEvent, screen } from '@testing-library/react';
import ChangePassword from './index';
import { createTestQueryClient, renderWithProviders } from 'test/renderWithProviders';
import { changePassword, getMe } from 'services/identityApi';
import { identity } from 'test/fixtures';
import { axiosError } from 'test/fixtures/errors';

jest.mock('services/identityApi', () => {
  const actual = jest.requireActual('services/identityApi');
  return { ...actual, getMe: jest.fn(), updateMe: jest.fn(), changePassword: jest.fn() };
});

const DASHBOARD = 'DASHBOARD MARKER';
const SIGNIN = 'SIGNIN MARKER';

const mustChangeUser = { ...identity.meResponse, mustChangePassword: true };

function renderScreen(options = {}) {
  return renderWithProviders(
    <Routes>
      <Route path="/auth/change-password" element={<ChangePassword />} />
      <Route path="/admin/dashboard" element={<div>{DASHBOARD}</div>} />
      <Route path="/auth/sign-in" element={<div>{SIGNIN}</div>} />
    </Routes>,
    { initialEntries: ['/auth/change-password'], ...options },
  );
}

function seedSession(user = mustChangeUser) {
  localStorage.setItem('token', 'dummy-token');
  localStorage.setItem('expiresAt', new Date(Date.now() + 3600000).toISOString());
  localStorage.setItem('user', JSON.stringify(user));
}

async function fillForm({ current = 'oldpass1', next = 'newpass123', confirm } = {}) {
  fireEvent.change(await screen.findByLabelText(/Mật khẩu hiện tại/), {
    target: { value: current },
  });
  fireEvent.change(screen.getByLabelText(/^Mật khẩu mới/), {
    target: { value: next },
  });
  fireEvent.change(screen.getByLabelText(/Xác nhận mật khẩu mới/), {
    target: { value: confirm ?? next },
  });
}

function submit() {
  fireEvent.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }));
}

describe('ChangePassword screen', () => {
  beforeEach(() => {
    localStorage.clear();
    jest.clearAllMocks();
    jest.spyOn(console, 'error').mockImplementation(() => {});
    getMe.mockResolvedValue(mustChangeUser);
  });

  afterEach(() => {
    jest.restoreAllMocks();
    localStorage.clear();
  });

  it('navigates to sign-in without a token and never calls GET /me', async () => {
    renderScreen();

    expect(await screen.findByText(SIGNIN)).toBeInTheDocument();
    expect(getMe).not.toHaveBeenCalled();
  });

  it('shows an error/retry state when GET /me fails and no user is stored', async () => {
    localStorage.setItem('token', 'dummy-token');
    localStorage.setItem('expiresAt', new Date(Date.now() + 3600000).toISOString());
    getMe
      .mockRejectedValueOnce(axiosError(500, { message: 'boom' }))
      .mockResolvedValue(mustChangeUser);
    renderScreen();

    expect(await screen.findByText(/không thể tải tài khoản/i)).toBeInTheDocument();
    expect(screen.queryByLabelText(/Mật khẩu hiện tại/)).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Thử lại/i }));

    expect(await screen.findByLabelText(/Mật khẩu hiện tại/)).toBeInTheDocument();
    expect(getMe).toHaveBeenCalledTimes(2);
  });

  it('submits via form submission (Enter key path) and button is type=submit', async () => {
    seedSession();
    changePassword.mockResolvedValue(undefined);
    renderScreen();
    await fillForm();

    expect(screen.getByRole('button', { name: 'Đổi mật khẩu' })).toHaveAttribute('type', 'submit');
    fireEvent.submit(screen.getByLabelText(/Mật khẩu hiện tại/).closest('form'));

    expect(await screen.findByText(DASHBOARD)).toBeInTheDocument();
    expect(changePassword).toHaveBeenCalledTimes(1);
  });

  it('patches the me cache flag to false after success even if refetched /me still reports true', async () => {
    seedSession();
    getMe.mockResolvedValue(mustChangeUser);
    changePassword.mockResolvedValue(undefined);
    // gcTime 0 in the test client would drop the unmounted ['me'] query.
    const queryClient = createTestQueryClient();
    queryClient.setDefaultOptions({
      queries: { ...queryClient.getDefaultOptions().queries, gcTime: 60000 },
    });
    renderScreen({ queryClient });
    await fillForm();

    submit();

    expect(await screen.findByText(DASHBOARD)).toBeInTheDocument();
    expect(queryClient.getQueryData(['me']).mustChangePassword).toBe(false);
    expect(JSON.parse(localStorage.getItem('user')).mustChangePassword).toBe(false);
  });

  it('redirects to the dashboard when the user does not have to change password', async () => {
    seedSession({ ...identity.meResponse, mustChangePassword: false });
    getMe.mockResolvedValue({ ...identity.meResponse, mustChangePassword: false });
    renderScreen();

    expect(await screen.findByText(DASHBOARD)).toBeInTheDocument();
    expect(changePassword).not.toHaveBeenCalled();
  });

  it.each([
    ['short new password', { next: 'ab1' }, /ít nhất 8 ký tự/i],
    ['new password without digit', { next: 'abcdefgh' }, /một chữ cái và một chữ số/i],
    ['confirm mismatch', { confirm: 'different1' }, /không khớp/i],
  ])('blocks submit without an API call for %s', async (_label, overrides, pattern) => {
    seedSession();
    renderScreen();
    await fillForm(overrides);

    submit();

    expect(await screen.findByText(pattern)).toBeInTheDocument();
    expect(changePassword).not.toHaveBeenCalled();
  });

  it('blocks a new password over 72 UTF-8 bytes without an API call', async () => {
    seedSession();
    renderScreen();
    const longPassword = `${'é'.repeat(37)}a1`;
    await fillForm({ next: longPassword });

    submit();

    expect(await screen.findByText(/72 byte/i)).toBeInTheDocument();
    expect(changePassword).not.toHaveBeenCalled();
  });

  it('shows required errors and does not call the API when fields are empty', async () => {
    seedSession();
    renderScreen();
    await screen.findByLabelText(/Mật khẩu hiện tại/);

    submit();

    expect((await screen.findAllByText(/là bắt buộc/i)).length).toBeGreaterThan(0);
    expect(changePassword).not.toHaveBeenCalled();
  });

  it('on success refetches /me, clears mustChangePassword and lands on the dashboard', async () => {
    seedSession();
    getMe
      .mockResolvedValueOnce(mustChangeUser)
      .mockResolvedValueOnce({ ...identity.meResponse, mustChangePassword: false });
    changePassword.mockResolvedValue(undefined);
    renderScreen();
    await fillForm();

    submit();

    expect(await screen.findByText(DASHBOARD)).toBeInTheDocument();
    expect(changePassword).toHaveBeenCalledTimes(1);
    expect(changePassword).toHaveBeenCalledWith({
      currentPassword: 'oldpass1',
      newPassword: 'newpass123',
    });
    expect(getMe).toHaveBeenCalledTimes(2);
    expect(JSON.parse(localStorage.getItem('user')).mustChangePassword).toBe(false);
  });

  it('stores the fresh token before refetching /me, then lands on the dashboard', async () => {
    seedSession();
    const fresh = {
      token: 'fresh-token',
      expiresAt: '2999-01-01T00:00:00',
      user: { ...mustChangeUser, mustChangePassword: false },
    };
    changePassword.mockResolvedValue(fresh);
    let tokenAtRefetch = null;
    getMe
      .mockResolvedValueOnce(mustChangeUser)
      .mockImplementationOnce(async () => {
        tokenAtRefetch = localStorage.getItem('token');
        return { ...identity.meResponse, mustChangePassword: false };
      });
    renderScreen();
    await fillForm();

    submit();

    expect(await screen.findByText(DASHBOARD)).toBeInTheDocument();
    expect(tokenAtRefetch).toBe('fresh-token');
    expect(localStorage.getItem('token')).toBe('fresh-token');
    expect(localStorage.getItem('expiresAt')).toBe('2999-01-01T00:00:00');
    expect(JSON.parse(localStorage.getItem('user')).mustChangePassword).toBe(
      false,
    );
  });

  it('keeps the fresh session and lands on the dashboard when the post-change /me refetch fails (result.error)', async () => {
    seedSession();
    const fresh = {
      token: 'fresh-token',
      expiresAt: '2999-01-01T00:00:00',
      user: { ...mustChangeUser, mustChangePassword: false },
    };
    changePassword.mockResolvedValue(fresh);
    getMe
      .mockResolvedValueOnce(mustChangeUser)
      .mockRejectedValueOnce(
        axiosError(500, { code: 'INTERNAL_ERROR', message: 'boom', errors: [] }),
      );
    renderScreen();
    await fillForm();

    submit();

    expect(await screen.findByText(DASHBOARD)).toBeInTheDocument();
    expect(localStorage.getItem('token')).toBe('fresh-token');
    expect(JSON.parse(localStorage.getItem('user')).mustChangePassword).toBe(
      false,
    );
  });

  it('does not navigate when the post-change /me refetch fails and no fresh session was stored', async () => {
    seedSession();
    changePassword.mockResolvedValue(undefined);
    getMe
      .mockResolvedValueOnce(mustChangeUser)
      .mockRejectedValueOnce(
        axiosError(500, { code: 'INTERNAL_ERROR', message: 'boom', errors: [] }),
      );
    renderScreen();
    await fillForm();

    submit();

    // Refetch resolves with result.error (TanStack v5): stay on the form,
    // retain input, and do not patch the stored flag / navigate.
    expect(await screen.findByText('boom')).toBeInTheDocument();
    expect(screen.queryByText(DASHBOARD)).not.toBeInTheDocument();
    expect(screen.getByLabelText(/Mật khẩu hiện tại/)).toHaveValue('oldpass1');
    expect(JSON.parse(localStorage.getItem('user')).mustChangePassword).toBe(
      true,
    );
  });

  it.each([
    [
      'WRONG_CURRENT_PASSWORD',
      axiosError(422, {
        code: 'WRONG_CURRENT_PASSWORD',
        message: 'Mật khẩu hiện tại không đúng',
        errors: [],
      }),
      'Mật khẩu hiện tại không đúng',
    ],
    [
      'PASSWORD_UNCHANGED',
      axiosError(422, {
        code: 'PASSWORD_UNCHANGED',
        message: 'Mật khẩu mới phải khác mật khẩu hiện tại',
        errors: [],
      }),
      'Mật khẩu mới phải khác mật khẩu hiện tại',
    ],
    [
      'VALIDATION_ERROR with errors[]',
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Dữ liệu không hợp lệ',
        errors: [{ field: 'newPassword', message: 'Mật khẩu mới quá yếu' }],
      }),
      'Mật khẩu mới quá yếu',
    ],
  ])(
    'maps %s onto the matching field and retains the form input',
    async (_label, error, message) => {
      seedSession();
      changePassword.mockRejectedValue(error);
      renderScreen();
      await fillForm();

      submit();

      expect(await screen.findByText(message)).toBeInTheDocument();
      expect(screen.getByLabelText(/Mật khẩu hiện tại/)).toHaveValue('oldpass1');
      expect(screen.getByLabelText(/^Mật khẩu mới/)).toHaveValue('newpass123');
      expect(screen.queryByText(DASHBOARD)).not.toBeInTheDocument();
    },
  );
});
