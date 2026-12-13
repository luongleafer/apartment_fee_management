import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import Settings from './index';
import { renderWithProviders } from 'test/renderWithProviders';
import {
  changeAdminUserRole,
  changeAdminUserStatus,
  createAdminUser,
  getAdminUser,
  getMe,
  listAdminUsers,
  resetAdminUserPassword,
  updateAdminUser,
} from 'services/identityApi';
import { identity } from 'test/fixtures';
import { axiosError } from 'test/fixtures/errors';

jest.mock('services/identityApi', () => {
  const actual = jest.requireActual('services/identityApi');
  return {
    ...actual,
    getMe: jest.fn(),
    listAdminUsers: jest.fn(),
    getAdminUser: jest.fn(),
    createAdminUser: jest.fn(),
    updateAdminUser: jest.fn(),
    changeAdminUserRole: jest.fn(),
    changeAdminUserStatus: jest.fn(),
    resetAdminUserPassword: jest.fn(),
  };
});

const adminMe = {
  id: 99,
  username: 'root',
  fullName: 'Root',
  email: 'root@example.com',
  phone: '0900',
  role: 'ADMIN',
  mustChangePassword: false,
};
const otherAdmin = {
  id: 2,
  username: 'admin2',
  fullName: 'Second Admin',
  email: 'admin2@example.com',
  phone: '0900000002',
  role: 'ADMIN',
  status: 'ACTIVE',
  lastLoginAt: '2026-12-08T08:00:00',
  createdAt: '2026-01-01T08:00:00',
};

function pageOf(content, overrides = {}) {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: 1,
    ...overrides,
  };
}

function seedSession(user = adminMe) {
  localStorage.clear();
  localStorage.setItem('token', 'dummy-token');
  localStorage.setItem(
    'expiresAt',
    new Date(Date.now() + 3600000).toISOString(),
  );
  localStorage.setItem('user', JSON.stringify(user));
  getMe.mockResolvedValue(user);
}

function mockClipboard() {
  const writeText = jest.fn().mockResolvedValue(undefined);
  Object.defineProperty(navigator, 'clipboard', {
    value: { writeText },
    configurable: true,
  });
  return writeText;
}

async function renderScreen(content, overrides) {
  listAdminUsers.mockResolvedValue(pageOf(content, overrides));
  renderWithProviders(<Settings />);
  await screen.findByText(content[0].username);
}

function fillCreateForm() {
  fireEvent.change(screen.getByLabelText(/Tên đăng nhập/), {
    target: { value: 'newuser' },
  });
  fireEvent.change(screen.getByLabelText(/Họ và tên/), {
    target: { value: 'New User' },
  });
  fireEvent.change(screen.getByLabelText(/Email/), {
    target: { value: 'new@example.com' },
  });
  fireEvent.change(screen.getByLabelText(/Số điện thoại/), {
    target: { value: '0911111111' },
  });
  fireEvent.change(screen.getByLabelText(/Vai trò/), {
    target: { value: 'STAFF' },
  });
}

describe('Account administration screen (contract-mocked)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    jest.spyOn(console, 'error').mockImplementation(() => {});
    seedSession();
    createAdminUser.mockResolvedValue(identity.createdAccountResponse);
    updateAdminUser.mockResolvedValue(identity.account);
    changeAdminUserRole.mockResolvedValue(identity.account);
    changeAdminUserStatus.mockResolvedValue(identity.account);
    resetAdminUserPassword.mockResolvedValue(identity.resetPasswordResponse);
    getAdminUser.mockResolvedValue(identity.account);
  });

  afterEach(() => {
    jest.restoreAllMocks();
    localStorage.clear();
  });

  it('renders the server page and pagination calls with the next page params', async () => {
    listAdminUsers
      .mockResolvedValueOnce(
        pageOf([identity.account, identity.adminAccount], {
          page: 0,
          size: 2,
          totalElements: 3,
          totalPages: 2,
        }),
      )
      .mockResolvedValue(
        pageOf([otherAdmin], {
          page: 1,
          size: 2,
          totalElements: 3,
          totalPages: 2,
        }),
      );
    renderWithProviders(<Settings />);
    expect(await screen.findByText('ketoan01')).toBeInTheDocument();
    expect(screen.getByText('bqt@example.com')).toBeInTheDocument();
    expect(screen.getByText(/1–2 trong 3/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));

    await waitFor(() =>
      expect(listAdminUsers).toHaveBeenCalledWith(
        expect.objectContaining({ page: 1 }),
      ),
    );
    expect(await screen.findByText('admin2')).toBeInTheDocument();
  });

  it('renders no delete or batch-delete controls', async () => {
    await renderScreen([identity.account]);
    expect(
      screen.queryByRole('button', { name: /xóa/i }),
    ).not.toBeInTheDocument();
    expect(screen.queryByText(/hàng loạt/i)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/chọn/i)).not.toBeInTheDocument();
  });

  it('creates (generated, default) with exactly {username,fullName,email,phone,role} and reveals the one-time temporary password', async () => {
    await renderScreen([identity.account]);
    fireEvent.click(screen.getByRole('button', { name: /Tài khoản mới/ }));
    expect(screen.getByLabelText(/Tạo mật khẩu ngẫu nhiên/)).toBeChecked();
    expect(screen.getByLabelText(/Mật khẩu tạm thời/)).toBeDisabled();
    fillCreateForm();
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(createAdminUser).toHaveBeenCalledTimes(1));
    expect(createAdminUser).toHaveBeenCalledWith({
      username: 'newuser',
      fullName: 'New User',
      email: 'new@example.com',
      phone: '0911111111',
      role: 'STAFF',
    });
    expect(createAdminUser.mock.calls[0][0]).not.toHaveProperty('temporaryPassword');

    // Reveal box: password shown once, copy button, warning, stays open until Done.
    expect(
      await screen.findByText(identity.createdAccountResponse.temporaryPassword),
    ).toBeInTheDocument();
    expect(screen.getByText(/chỉ hiển thị một lần/)).toBeInTheDocument();
    const writeText = mockClipboard();
    fireEvent.click(screen.getByRole('button', { name: 'Sao chép' }));
    await waitFor(() =>
      expect(writeText).toHaveBeenCalledWith(
        identity.createdAccountResponse.temporaryPassword,
      ),
    );
    fireEvent.click(screen.getByRole('button', { name: 'Xong' }));
    await waitFor(() =>
      expect(
        screen.queryByText(identity.createdAccountResponse.temporaryPassword),
      ).not.toBeInTheDocument(),
    );

    // Reopening the create modal must not flash the old temporary password,
    // and "Generate random password" defaults back to checked.
    fireEvent.click(screen.getByRole('button', { name: /Tài khoản mới/ }));
    expect(screen.getByLabelText(/Tên đăng nhập/)).toBeInTheDocument();
    expect(screen.getByLabelText(/Tạo mật khẩu ngẫu nhiên/)).toBeChecked();
    expect(screen.getByLabelText(/Mật khẩu tạm thời/)).toBeDisabled();
    expect(
      screen.queryByText(identity.createdAccountResponse.temporaryPassword),
    ).not.toBeInTheDocument();
  });

  it('create with admin-entered password validates it, sends it, and closes on null temporaryPassword response', async () => {
    createAdminUser.mockResolvedValue(identity.createdAccountResponseAdminSet);
    await renderScreen([identity.account]);
    fireEvent.click(screen.getByRole('button', { name: /Tài khoản mới/ }));
    fillCreateForm();
    fireEvent.click(screen.getByLabelText(/Tạo mật khẩu ngẫu nhiên/));
    const pwInput = screen.getByLabelText(/Mật khẩu tạm thời/);
    expect(pwInput).not.toBeDisabled();

    // Empty admin-entered password: client validation, no API call.
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    expect(
      await screen.findByText(/Mật khẩu mới là bắt buộc/),
    ).toBeInTheDocument();
    expect(createAdminUser).not.toHaveBeenCalled();

    fireEvent.change(pwInput, { target: { value: 'newpass123' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(createAdminUser).toHaveBeenCalledTimes(1));
    expect(createAdminUser).toHaveBeenCalledWith({
      username: 'newuser',
      fullName: 'New User',
      email: 'new@example.com',
      phone: '0911111111',
      role: 'STAFF',
      temporaryPassword: 'newpass123',
    });
    // null in the 201 body = admin-set password: success close, no reveal.
    await waitFor(() =>
      expect(screen.queryByLabelText(/Tên đăng nhập/)).not.toBeInTheDocument(),
    );
    expect(screen.queryByText(/chỉ hiển thị một lần/)).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Xong' })).not.toBeInTheDocument();
  });

  it('create re-checking "Generate random password" clears the typed password and sends no temporaryPassword key', async () => {
    await renderScreen([identity.account]);
    fireEvent.click(screen.getByRole('button', { name: /Tài khoản mới/ }));
    fillCreateForm();
    fireEvent.click(screen.getByLabelText(/Tạo mật khẩu ngẫu nhiên/));
    const pwInput = screen.getByLabelText(/Mật khẩu tạm thời/);
    fireEvent.change(pwInput, { target: { value: 'newpass123' } });
    expect(pwInput).toHaveValue('newpass123');

    fireEvent.click(screen.getByLabelText(/Tạo mật khẩu ngẫu nhiên/));
    expect(screen.getByLabelText(/Tạo mật khẩu ngẫu nhiên/)).toBeChecked();
    expect(pwInput).toBeDisabled();
    expect(pwInput).toHaveValue('');

    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    await waitFor(() => expect(createAdminUser).toHaveBeenCalledTimes(1));
    expect(createAdminUser).toHaveBeenCalledWith({
      username: 'newuser',
      fullName: 'New User',
      email: 'new@example.com',
      phone: '0911111111',
      role: 'STAFF',
    });
    expect(createAdminUser.mock.calls[0][0]).not.toHaveProperty('temporaryPassword');
  });

  it('create without a returned temporaryPassword shows a notice instead of closing silently', async () => {
    createAdminUser.mockResolvedValue(identity.account);
    await renderScreen([identity.account]);
    fireEvent.click(screen.getByRole('button', { name: /Tài khoản mới/ }));
    fillCreateForm();
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(
      await screen.findByText(/không trả về mật khẩu tạm thời/),
    ).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Sao chép' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Xong' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Xong' }));
    await waitFor(() =>
      expect(
        screen.queryByText(/không trả về mật khẩu tạm thời/),
      ).not.toBeInTheDocument(),
    );
  });

  it('creates without email, sending email:null', async () => {
    await renderScreen([identity.account]);
    fireEvent.click(screen.getByRole('button', { name: /Tài khoản mới/ }));
    fillCreateForm();
    fireEvent.change(screen.getByLabelText(/Email/), { target: { value: '' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(createAdminUser).toHaveBeenCalledTimes(1));
    expect(createAdminUser).toHaveBeenCalledWith({
      username: 'newuser',
      fullName: 'New User',
      email: null,
      phone: '0911111111',
      role: 'STAFF',
    });
  });

  it('keeps the create form open with the message on 409 CONFLICT', async () => {
    createAdminUser.mockRejectedValue(
      axiosError(409, {
        code: 'CONFLICT',
        message: 'Username đã tồn tại',
        errors: [],
      }),
    );
    await renderScreen([identity.account]);
    fireEvent.click(screen.getByRole('button', { name: /Tài khoản mới/ }));
    fillCreateForm();
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(await screen.findByText('Username đã tồn tại')).toBeInTheDocument();
    expect(screen.getByLabelText(/Tên đăng nhập/)).toHaveValue('newuser');
    expect(screen.getByRole('button', { name: 'Lưu' })).toBeInTheDocument();
  });

  it('maps 400 VALIDATION_ERROR errors[] onto fields and retains input', async () => {
    createAdminUser.mockRejectedValue(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Dữ liệu không hợp lệ',
        errors: [{ field: 'email', message: 'Email không hợp lệ' }],
      }),
    );
    await renderScreen([identity.account]);
    fireEvent.click(screen.getByRole('button', { name: /Tài khoản mới/ }));
    fillCreateForm();
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(await screen.findByText('Email không hợp lệ')).toBeInTheDocument();
    expect(screen.getByLabelText(/Email/)).toHaveValue('new@example.com');
  });

  it('edits with exactly {fullName,email,phone} after fetching detail', async () => {
    await renderScreen([identity.account]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Sửa' })[0]);
    expect(await screen.findByDisplayValue('Nguyễn Văn A')).toBeInTheDocument();
    expect(getAdminUser).toHaveBeenCalledWith(3);

    fireEvent.change(screen.getByLabelText(/Họ và tên/), {
      target: { value: 'Edited Name' },
    });
    fireEvent.change(screen.getByLabelText(/Email/), {
      target: { value: 'edited@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/Số điện thoại/), {
      target: { value: '0922222222' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(updateAdminUser).toHaveBeenCalledTimes(1));
    expect(updateAdminUser).toHaveBeenCalledWith(3, {
      fullName: 'Edited Name',
      email: 'edited@example.com',
      phone: '0922222222',
    });
  });

  it('edits without email, sending email:null', async () => {
    await renderScreen([identity.account]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Sửa' })[0]);
    expect(await screen.findByDisplayValue('Nguyễn Văn A')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Email/), { target: { value: '' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(updateAdminUser).toHaveBeenCalledTimes(1));
    expect(updateAdminUser).toHaveBeenCalledWith(3, {
      fullName: 'Nguyễn Văn A',
      email: null,
      phone: identity.account.phone ?? '',
    });
  });

  it('views account detail via GET /admin/users/{id}', async () => {
    await renderScreen([identity.account]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Xem' })[0]);
    expect(await screen.findByText(/Vai trò:/)).toBeInTheDocument();
    expect(getAdminUser).toHaveBeenCalledWith(3);
  });

  it('changes role via its own modal/action', async () => {
    await renderScreen([identity.account]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Đổi vai trò' })[0]);
    const roleSelects = await screen.findAllByLabelText(/Vai trò/);
    fireEvent.change(roleSelects[roleSelects.length - 1], {
      target: { value: 'STAFF' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(changeAdminUserRole).toHaveBeenCalledTimes(1));
    expect(changeAdminUserRole).toHaveBeenCalledWith(3, { role: 'STAFF' });
  });

  it('locks via PUT status {status:LOCKED} after confirmation', async () => {
    await renderScreen([identity.account]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Khóa' })[0]);
    const locks = await screen.findAllByRole('button', { name: 'Khóa' });
    fireEvent.click(locks[locks.length - 1]);

    await waitFor(() => expect(changeAdminUserStatus).toHaveBeenCalledTimes(1));
    expect(changeAdminUserStatus).toHaveBeenCalledWith(3, { status: 'LOCKED' });
    expect(createAdminUser).not.toHaveBeenCalled();
  });

  it('unlocks a LOCKED account with {status:ACTIVE}', async () => {
    const locked = { ...identity.account, status: 'LOCKED' };
    await renderScreen([locked]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Mở khóa' })[0]);
    const unlocks = await screen.findAllByRole('button', { name: 'Mở khóa' });
    fireEvent.click(unlocks[unlocks.length - 1]);

    await waitFor(() =>
      expect(changeAdminUserStatus).toHaveBeenCalledWith(3, {
        status: 'ACTIVE',
      }),
    );
  });

  it('resets password (generated, default) with no body and reveals the returned temporary password', async () => {
    await renderScreen([identity.account]);
    fireEvent.click(
      screen.getAllByRole('button', { name: 'Đặt lại mật khẩu' })[0],
    );
    expect(await screen.findByText(/mustChangePassword/)).toBeInTheDocument();
    expect(
      screen.getByText(/các phiên đăng nhập và token hiện có sẽ bị thu hồi/),
    ).toBeInTheDocument();
    expect(screen.getByLabelText(/Tạo mật khẩu ngẫu nhiên/)).toBeChecked();
    expect(screen.getByLabelText(/Mật khẩu tạm thời/)).toBeDisabled();

    const resetSubmits = screen.getAllByRole('button', { name: 'Đặt lại mật khẩu' });
    fireEvent.click(resetSubmits[resetSubmits.length - 1]);
    await waitFor(() =>
      expect(resetAdminUserPassword).toHaveBeenCalledTimes(1),
    );
    // No usable password reaches the API layer (it posts with no body).
    expect(resetAdminUserPassword).toHaveBeenCalledWith(3, undefined);

    expect(
      await screen.findByText(identity.resetPasswordResponse.temporaryPassword),
    ).toBeInTheDocument();
    expect(screen.getByText(/chỉ hiển thị một lần/)).toBeInTheDocument();
    const writeText = mockClipboard();
    fireEvent.click(screen.getByRole('button', { name: 'Sao chép' }));
    await waitFor(() =>
      expect(writeText).toHaveBeenCalledWith(
        identity.resetPasswordResponse.temporaryPassword,
      ),
    );
    fireEvent.click(screen.getByRole('button', { name: 'Xong' }));
    await waitFor(() =>
      expect(
        screen.queryByText(identity.resetPasswordResponse.temporaryPassword),
      ).not.toBeInTheDocument(),
    );

    // Reopening the reset modal must not flash the old temporary password,
    // and "Generate random password" defaults back to checked.
    fireEvent.click(screen.getAllByRole('button', { name: 'Đặt lại mật khẩu' })[0]);
    expect(await screen.findByText(/mustChangePassword/)).toBeInTheDocument();
    expect(screen.getByLabelText(/Tạo mật khẩu ngẫu nhiên/)).toBeChecked();
    expect(screen.getByLabelText(/Mật khẩu tạm thời/)).toBeDisabled();
    expect(
      screen.queryByText(identity.resetPasswordResponse.temporaryPassword),
    ).not.toBeInTheDocument();
  });

  it('reset with admin-entered password sends it and closes on null temporaryPassword response', async () => {
    resetAdminUserPassword.mockResolvedValue(identity.resetPasswordResponseAdminSet);
    await renderScreen([identity.account]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Đặt lại mật khẩu' })[0]);
    expect(await screen.findByText(/mustChangePassword/)).toBeInTheDocument();
    fireEvent.click(screen.getByLabelText(/Tạo mật khẩu ngẫu nhiên/));
    const pwInput = screen.getByLabelText(/Mật khẩu tạm thời/);
    expect(pwInput).not.toBeDisabled();

    // Blank admin-entered password: client validation, no API call.
    let submits = screen.getAllByRole('button', { name: 'Đặt lại mật khẩu' });
    fireEvent.click(submits[submits.length - 1]);
    expect(
      await screen.findByText(/Mật khẩu mới là bắt buộc/),
    ).toBeInTheDocument();
    expect(resetAdminUserPassword).not.toHaveBeenCalled();

    // Typing a valid password clears the stale field error.
    fireEvent.change(pwInput, { target: { value: 'newpass123' } });
    await waitFor(() =>
      expect(
        screen.queryByText(/Mật khẩu mới là bắt buộc/),
      ).not.toBeInTheDocument(),
    );

    const resetSubmits = screen.getAllByRole('button', { name: 'Đặt lại mật khẩu' });
    fireEvent.click(resetSubmits[resetSubmits.length - 1]);
    await waitFor(() =>
      expect(resetAdminUserPassword).toHaveBeenCalledTimes(1),
    );
    expect(resetAdminUserPassword).toHaveBeenCalledWith(3, 'newpass123');

    // null in the 200 body = admin-set password: success close, no reveal.
    await waitFor(() =>
      expect(screen.queryByText(/mustChangePassword/)).not.toBeInTheDocument(),
    );
    expect(screen.queryByText(/chỉ hiển thị một lần/)).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Xong' })).not.toBeInTheDocument();
  });

  it('reset without a returned temporaryPassword shows a notice instead of closing silently', async () => {
    resetAdminUserPassword.mockResolvedValue({});
    await renderScreen([identity.account]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Đặt lại mật khẩu' })[0]);
    expect(await screen.findByText(/mustChangePassword/)).toBeInTheDocument();
    const resetSubmits = screen.getAllByRole('button', { name: 'Đặt lại mật khẩu' });
    fireEvent.click(resetSubmits[resetSubmits.length - 1]);

    expect(
      await screen.findByText(/không trả về mật khẩu tạm thời/),
    ).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Sao chép' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Xong' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Xong' }));
    await waitFor(() =>
      expect(
        screen.queryByText(/không trả về mật khẩu tạm thời/),
      ).not.toBeInTheDocument(),
    );
  });

  it('disables lock/demote/reset for the current user row (identity by id)', async () => {
    seedSession({ ...adminMe, id: 3 });
    await renderScreen([identity.account, identity.adminAccount]);
    const lockButtons = screen.getAllByRole('button', { name: 'Khóa' });
    expect(lockButtons[0]).toBeDisabled();
    expect(
      screen.getAllByRole('button', { name: 'Đổi vai trò' })[0],
    ).toBeDisabled();
    const resetButtons = screen.getAllByRole('button', { name: 'Đặt lại mật khẩu' });
    expect(resetButtons[0]).toBeDisabled();
    expect(resetButtons[1]).not.toBeDisabled();
  });

  it('surfaces 422 SELF_MODIFICATION_NOT_ALLOWED without corrupting the table', async () => {
    changeAdminUserStatus.mockRejectedValue(
      axiosError(422, {
        code: 'SELF_MODIFICATION_NOT_ALLOWED',
        message: 'Không thể tự khóa hoặc tự hạ quyền',
        errors: [],
      }),
    );
    await renderScreen([identity.account]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Khóa' })[0]);
    const locks = await screen.findAllByRole('button', { name: 'Khóa' });
    fireEvent.click(locks[locks.length - 1]);

    expect(
      (await screen.findAllByText('Không thể tự khóa hoặc tự hạ quyền')).length,
    ).toBeGreaterThan(0);
    expect(screen.getByText('ketoan01')).toBeInTheDocument();
    expect(screen.getByText('a@example.com')).toBeInTheDocument();
  });

  it('disables lock/demote for the sole ACTIVE ADMIN row', async () => {
    await renderScreen([identity.adminAccount, identity.account]);
    expect(screen.getAllByRole('button', { name: 'Khóa' })[0]).toBeDisabled();
    expect(
      screen.getAllByRole('button', { name: 'Đổi vai trò' })[0],
    ).toBeDisabled();
    // Reset-password has no LAST_ADMIN rule: the caller is another ADMIN.
    expect(
      screen.getAllByRole('button', { name: 'Đặt lại mật khẩu' })[0],
    ).not.toBeDisabled();
  });

  it('surfaces 422 LAST_ADMIN when another active ADMIN exists but the server rejects', async () => {
    changeAdminUserStatus.mockRejectedValue(
      axiosError(422, {
        code: 'LAST_ADMIN',
        message: 'Hệ thống phải còn ít nhất một ADMIN đang hoạt động',
        errors: [],
      }),
    );
    await renderScreen([identity.adminAccount, otherAdmin]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Khóa' })[1]);
    const locks = await screen.findAllByRole('button', { name: 'Khóa' });
    fireEvent.click(locks[locks.length - 1]);

    expect(
      (
        await screen.findAllByText(
          'Hệ thống phải còn ít nhất một ADMIN đang hoạt động',
        )
      ).length,
    ).toBeGreaterThan(0);
    expect(screen.getByText('admin2')).toBeInTheDocument();
  });

  it('hides write actions when the current user cannot manage accounts', async () => {
    seedSession({ ...adminMe, id: 7, role: 'ACCOUNTANT' });
    await renderScreen([identity.account]);
    expect(
      screen.queryByRole('button', { name: /Tài khoản mới/ }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Sửa' }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Khóa' }),
    ).not.toBeInTheDocument();
  });

  it('M3: applying a filter keeps the typed keyword in both query and search box', async () => {
    await renderScreen([identity.account]);
    fireEvent.change(screen.getByLabelText('Tìm kiếm tài khoản'), {
      target: { value: 'abc' },
    });
    await waitFor(() =>
      expect(listAdminUsers).toHaveBeenCalledWith(
        expect.objectContaining({ keyword: 'abc' }),
      ),
    );

    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    // Modal is seeded from the applied search term.
    expect(
      await screen.findByPlaceholderText('Tìm kiếm tên đăng nhập hoặc họ và tên'),
    ).toHaveValue('abc');
    const roleSelects = screen.getAllByLabelText(/Vai trò/);
    fireEvent.change(roleSelects[roleSelects.length - 1], {
      target: { value: 'ADMIN' },
    });
    const filterButtons = screen.getAllByRole('button', { name: 'Lọc' });
    fireEvent.click(filterButtons[filterButtons.length - 1]);

    await waitFor(() =>
      expect(listAdminUsers).toHaveBeenCalledWith(
        expect.objectContaining({ keyword: 'abc', role: 'ADMIN', page: 0 }),
      ),
    );
    expect(screen.getByLabelText('Tìm kiếm tài khoản')).toHaveValue('abc');
  });

  it('M3: reset+apply in the filter modal clears both query and search box', async () => {
    await renderScreen([identity.account]);
    fireEvent.change(screen.getByLabelText('Tìm kiếm tài khoản'), {
      target: { value: 'abc' },
    });
    await waitFor(() =>
      expect(listAdminUsers).toHaveBeenCalledWith(
        expect.objectContaining({ keyword: 'abc' }),
      ),
    );

    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Đặt lại' }));
    const callsBeforeApply = listAdminUsers.mock.calls.length;
    const filterButtons = screen.getAllByRole('button', { name: 'Lọc' });
    fireEvent.click(filterButtons[filterButtons.length - 1]);

    await waitFor(() => {
      expect(listAdminUsers.mock.calls.length).toBeGreaterThan(
        callsBeforeApply,
      );
    });

    await waitFor(() => {
      const lastParams =
        listAdminUsers.mock.calls[listAdminUsers.mock.calls.length - 1][0];
      expect(lastParams).toEqual(
        expect.objectContaining({ keyword: '', role: '', status: '', page: 0 }),
      );
    });

    await waitFor(() => {
      expect(screen.getByLabelText('Tìm kiếm tài khoản')).toHaveValue('');
    });
  });

  it('M4: pagination is windowed for large totalPages and page clicks work', async () => {
    listAdminUsers.mockResolvedValue(
      pageOf([identity.account], {
        page: 0,
        size: 20,
        totalElements: 1000,
        totalPages: 50,
      }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText('ketoan01');

    const pageButtons = screen.getAllByRole('button', { name: /^Trang \d+$/ });
    expect(pageButtons.length).toBeLessThanOrEqual(7);
    expect(screen.getByRole('button', { name: 'Trang 1' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Trang 50' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Trước' })).toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: 'Trang 3' }));
    await waitFor(() =>
      expect(listAdminUsers).toHaveBeenCalledWith(
        expect.objectContaining({ page: 2 }),
      ),
    );
  });

  it('M4: Next is disabled on the last page', async () => {
    listAdminUsers.mockResolvedValue(
      pageOf([identity.account], {
        page: 49,
        size: 20,
        totalElements: 1000,
        totalPages: 50,
      }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText('ketoan01');

    expect(screen.getByRole('button', { name: 'Sau' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Trước' })).not.toBeDisabled();
  });

  it('M4: empty result renders an empty state and no page buttons', async () => {
    listAdminUsers.mockResolvedValue(
      pageOf([], { page: 0, size: 20, totalElements: 0, totalPages: 0 }),
    );
    renderWithProviders(<Settings />);

    expect(await screen.findByText('Không tìm thấy tài khoản nào.')).toBeInTheDocument();
    expect(screen.getByText('0 trong 0')).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: /^Trang \d+$/ }),
    ).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Sau' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Trước' })).toBeDisabled();
  });

  it('L1: detail-fetch failure uses detailError and survives opening the lock modal', async () => {
    getAdminUser.mockRejectedValue(
      axiosError(404, {
        code: 'NOT_FOUND',
        message: 'Account not found',
        errors: [],
      }),
    );
    await renderScreen([identity.account]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Xem' })[0]);

    expect(
      (await screen.findAllByText('Account not found')).length,
    ).toBeGreaterThan(0);

    fireEvent.click(screen.getAllByRole('button', { name: 'Khóa' })[0]);
    expect(await screen.findByText(/Xác nhận khóa/)).toBeInTheDocument();
    expect(screen.getAllByText('Account not found').length).toBeGreaterThan(0);
  });

  it('L2: lock confirmation cannot double-submit while pending', async () => {
    let resolveStatus;
    changeAdminUserStatus.mockImplementation(
      () =>
        new Promise((resolve) => {
          resolveStatus = resolve;
        }),
    );
    await renderScreen([identity.account]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Khóa' })[0]);
    const locks = await screen.findAllByRole('button', { name: 'Khóa' });
    fireEvent.click(locks[locks.length - 1]);
    fireEvent.click(locks[locks.length - 1]);

    await waitFor(() => expect(changeAdminUserStatus).toHaveBeenCalledTimes(1));
    resolveStatus(identity.account);
  });
});
