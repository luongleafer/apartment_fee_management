import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import Profile from './Profile';
import { renderWithProviders } from 'test/renderWithProviders';
import { changePassword, getMe, updateMe } from 'services/identityApi';
import { identity } from 'test/fixtures';
import { axiosError } from 'test/fixtures/errors';

jest.mock('services/identityApi', () => {
  const actual = jest.requireActual('services/identityApi');
  return { ...actual, getMe: jest.fn(), updateMe: jest.fn(), changePassword: jest.fn() };
});

describe('Profile (GET /me)', () => {
  beforeEach(() => {
    localStorage.clear();
    jest.clearAllMocks();
    jest.spyOn(console, 'error').mockImplementation(() => {});
    localStorage.setItem('token', 'dummy-token');
    localStorage.setItem('expiresAt', new Date(Date.now() + 3600000).toISOString());
    localStorage.setItem('user', JSON.stringify(identity.meResponse));
    getMe.mockResolvedValue(identity.meResponse);
  });

  afterEach(() => {
    jest.restoreAllMocks();
    localStorage.clear();
  });

  it('renders GET /me data (fullName/email/phone, no Age row)', async () => {
    renderWithProviders(<Profile job="Bạn là quản trị viên" />);

    expect((await screen.findAllByText(identity.meResponse.fullName)).length).toBeGreaterThan(0);
    expect(screen.getByText(identity.meResponse.email)).toBeInTheDocument();
    expect(screen.getByText(identity.meResponse.phone)).toBeInTheDocument();
    expect(screen.queryByText('Tuổi')).not.toBeInTheDocument();
    expect(getMe).toHaveBeenCalledTimes(1);
  });

  it('renders an error state (not fake data) when GET /me fails', async () => {
    getMe.mockRejectedValue(
      axiosError(500, { code: 'INTERNAL_ERROR', message: 'Failed to load profile', errors: [] }),
    );
    renderWithProviders(<Profile />);

    expect(await screen.findByText('Failed to load profile')).toBeInTheDocument();
    expect(screen.queryByText(identity.meResponse.email)).not.toBeInTheDocument();
  });

  it('shows a role-aware subtitle instead of "You are admin" for non-admins', async () => {
    getMe.mockResolvedValue({ ...identity.meResponse, role: 'ACCOUNTANT' });
    renderWithProviders(<Profile />);

    expect(await screen.findByText('Bạn là kế toán')).toBeInTheDocument();
    expect(screen.queryByText('Bạn là quản trị viên')).not.toBeInTheDocument();
    // No fake social counts are rendered.
    expect(screen.queryByText('9.7k')).not.toBeInTheDocument();
    expect(screen.queryByText('274')).not.toBeInTheDocument();
  });

  it('edits via PUT /me with only {fullName,email,phone} and updates the UI', async () => {
    const updated = {
      ...identity.meResponse,
      fullName: 'Trần Thị B',
      email: 'b@example.com',
      phone: '0987654321',
    };
    updateMe.mockResolvedValue(updated);
    renderWithProviders(<Profile job="Bạn là quản trị viên" />);
    await screen.findByText(identity.meResponse.email);

    fireEvent.click(screen.getByRole('button', { name: /Sửa hồ sơ/i }));
    fireEvent.change(screen.getByLabelText(/Họ tên/), {
      target: { value: '  Trần Thị B  ' },
    });
    fireEvent.change(screen.getByLabelText(/Email/), {
      target: { value: '  b@example.com ' },
    });
    fireEvent.change(screen.getByLabelText(/Số điện thoại/), {
      target: { value: '   ' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(updateMe).toHaveBeenCalledTimes(1));
    expect(updateMe).toHaveBeenCalledWith({
      fullName: 'Trần Thị B',
      email: 'b@example.com',
      phone: null,
    });
    expect(
      (await screen.findAllByText('Trần Thị B')).length,
    ).toBeGreaterThan(0);
    expect(JSON.parse(localStorage.getItem('user')).email).toBe('b@example.com');
  });

  it('surfaces a field error on email and retains the edit form', async () => {
    updateMe.mockRejectedValue(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Dữ liệu không hợp lệ',
        errors: [{ field: 'email', message: 'Email không hợp lệ' }],
      }),
    );
    renderWithProviders(<Profile job="Bạn là quản trị viên" />);
    await screen.findByText(identity.meResponse.email);

    fireEvent.click(screen.getByRole('button', { name: /Sửa hồ sơ/i }));
    fireEvent.change(screen.getByLabelText(/Email/), {
      target: { value: 'not-an-email' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    // Field error renders once under the email input (no duplicated summary).
    expect(await screen.findByText('Email không hợp lệ')).toBeInTheDocument();
    expect(screen.queryByText('email: Email không hợp lệ')).not.toBeInTheDocument();
    expect(screen.getByLabelText(/Email/)).toHaveValue('not-an-email');

    // Cancel clears the field errors.
    fireEvent.click(screen.getByRole('button', { name: 'Hủy' }));
    fireEvent.click(screen.getByRole('button', { name: /Sửa hồ sơ/i }));
    expect(screen.queryByText('Email không hợp lệ')).not.toBeInTheDocument();
  });

  it('blocks saving with an empty full name and does not call PUT /me', async () => {
    renderWithProviders(<Profile job="Bạn là quản trị viên" />);
    await screen.findByText(identity.meResponse.email);

    fireEvent.click(screen.getByRole('button', { name: /Sửa hồ sơ/i }));
    fireEvent.change(screen.getByLabelText(/Họ tên/), {
      target: { value: '   ' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(await screen.findByText('Họ tên là bắt buộc.')).toBeInTheDocument();
    expect(updateMe).not.toHaveBeenCalled();
  });

  it('requires password confirmation in the change-password modal', async () => {
    renderWithProviders(<Profile job="Bạn là quản trị viên" />);
    await screen.findByText(identity.meResponse.email);

    fireEvent.click(screen.getByRole('button', { name: /Đổi mật khẩu/i }));
    fireEvent.change(await screen.findByLabelText(/Mật khẩu hiện tại/), {
      target: { value: 'oldpass1' },
    });
    fireEvent.change(screen.getByLabelText(/^Mật khẩu mới/), {
      target: { value: 'newpass123' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(
      await screen.findByText('Vui lòng xác nhận mật khẩu mới.'),
    ).toBeInTheDocument();
    expect(changePassword).not.toHaveBeenCalled();
  });

  it('changes password voluntarily via PUT /me/password {currentPassword,newPassword}', async () => {
    changePassword.mockResolvedValue(undefined);
    renderWithProviders(<Profile job="Bạn là quản trị viên" />);
    await screen.findByText(identity.meResponse.email);

    fireEvent.click(screen.getByRole('button', { name: /Đổi mật khẩu/i }));
    fireEvent.change(await screen.findByLabelText(/Mật khẩu hiện tại/), {
      target: { value: 'oldpass1' },
    });
    fireEvent.change(screen.getByLabelText(/^Mật khẩu mới/), {
      target: { value: 'newpass123' },
    });
    fireEvent.change(screen.getByLabelText(/Xác nhận mật khẩu mới/), {
      target: { value: 'newpass123' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(changePassword).toHaveBeenCalledTimes(1));
    expect(changePassword).toHaveBeenCalledWith({
      currentPassword: 'oldpass1',
      newPassword: 'newpass123',
    });
    const body = changePassword.mock.calls[0][0];
    expect(body).not.toHaveProperty('userId');
  });

  it('stores the fresh token from PUT /me/password and clears the stored mustChangePassword flag', async () => {
    // Response user deliberately still carries mustChangePassword:true; the
    // stored user must be patched to false regardless (AuthGuard interval).
    const fresh = {
      token: 'fresh-token',
      expiresAt: '2999-01-01T00:00:00',
      user: { ...identity.meResponse, mustChangePassword: true },
    };
    changePassword.mockResolvedValue(fresh);
    renderWithProviders(<Profile job="Bạn là quản trị viên" />);
    await screen.findByText(identity.meResponse.email);

    fireEvent.click(screen.getByRole('button', { name: /Đổi mật khẩu/i }));
    fireEvent.change(await screen.findByLabelText(/Mật khẩu hiện tại/), {
      target: { value: 'oldpass1' },
    });
    fireEvent.change(screen.getByLabelText(/^Mật khẩu mới/), {
      target: { value: 'newpass123' },
    });
    fireEvent.change(screen.getByLabelText(/Xác nhận mật khẩu mới/), {
      target: { value: 'newpass123' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(changePassword).toHaveBeenCalledTimes(1));
    await waitFor(() =>
      expect(localStorage.getItem('token')).toBe('fresh-token'),
    );
    expect(localStorage.getItem('expiresAt')).toBe('2999-01-01T00:00:00');
    expect(JSON.parse(localStorage.getItem('user')).mustChangePassword).toBe(
      false,
    );
  });

  it('maps WRONG_CURRENT_PASSWORD to the currentPassword field and keeps the modal open', async () => {
    changePassword.mockRejectedValue(
      axiosError(422, {
        code: 'WRONG_CURRENT_PASSWORD',
        message: 'Mật khẩu hiện tại không đúng',
        errors: [],
      }),
    );
    renderWithProviders(<Profile job="Bạn là quản trị viên" />);
    await screen.findByText(identity.meResponse.email);

    fireEvent.click(screen.getByRole('button', { name: /Đổi mật khẩu/i }));
    fireEvent.change(await screen.findByLabelText(/Mật khẩu hiện tại/), {
      target: { value: 'wrongpass1' },
    });
    fireEvent.change(screen.getByLabelText(/^Mật khẩu mới/), {
      target: { value: 'newpass123' },
    });
    fireEvent.change(screen.getByLabelText(/Xác nhận mật khẩu mới/), {
      target: { value: 'newpass123' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(await screen.findByText('Mật khẩu hiện tại không đúng')).toBeInTheDocument();
    expect(screen.getByLabelText(/Mật khẩu hiện tại/)).toHaveValue('wrongpass1');
    expect(screen.getByLabelText(/^Mật khẩu mới/)).toHaveValue('newpass123');
  });
});
