import api from 'services/apiConfig';
import { identity } from 'test/fixtures';
import {
  changeAdminUserRole,
  changeAdminUserStatus,
  changePassword,
  createAdminUser,
  getAdminUser,
  getMe,
  listAdminUsers,
  resetAdminUserPassword,
  updateAdminUser,
  readFreshSession,
  storeFreshSession,
  updateMe,
  validateNewPassword,
} from './identityApi';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), put: jest.fn() },
}));

describe('identityApi', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('getMe calls GET /me and returns response.data', async () => {
    api.get.mockResolvedValue({ data: identity.meResponse });

    await expect(getMe()).resolves.toEqual(identity.meResponse);
    expect(api.get).toHaveBeenCalledWith('/me');
  });

  it('updateMe sends exactly {fullName,email,phone} to PUT /me', async () => {
    api.put.mockResolvedValue({ data: { ...identity.meResponse, fullName: 'New Name' } });

    await updateMe({ ...identity.updateAccountRequest, role: 'ADMIN', userId: 99 });

    expect(api.put).toHaveBeenCalledTimes(1);
    expect(api.put).toHaveBeenCalledWith('/me', {
      fullName: identity.updateAccountRequest.fullName,
      email: identity.updateAccountRequest.email,
      phone: identity.updateAccountRequest.phone,
    });
  });

  it('changePassword returns the fresh LoginResponse body on 200', async () => {
    const fresh = {
      ...identity.loginResponse,
      user: { ...identity.loginResponse.user, mustChangePassword: false },
    };
    api.put.mockResolvedValue({ data: fresh, status: 200 });

    await expect(
      changePassword(identity.changePasswordRequest),
    ).resolves.toEqual(fresh);
  });

  it('changePassword sends exactly {currentPassword,newPassword} to PUT /me/password (no userId)', async () => {
    api.put.mockResolvedValue({ data: undefined, status: 204 });

    await expect(
      changePassword({ ...identity.changePasswordRequest, userId: 3, confirmPassword: 'x' }),
    ).resolves.toBeUndefined();

    expect(api.put).toHaveBeenCalledTimes(1);
    expect(api.put).toHaveBeenCalledWith('/me/password', {
      currentPassword: identity.changePasswordRequest.currentPassword,
      newPassword: identity.changePasswordRequest.newPassword,
    });
    const body = api.put.mock.calls[0][1];
    expect(body).not.toHaveProperty('userId');
  });
});

describe('identityApi account administration', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('listAdminUsers sends page/size/sort/filters as query params and normalizes the page', async () => {
    api.get.mockResolvedValue({ data: identity.accountPage });

    await expect(
      listAdminUsers({ keyword: ' an ', role: 'ACCOUNTANT', status: 'ACTIVE', page: 1, size: 20, sort: 'createdAt,desc', extra: 'drop' }),
    ).resolves.toEqual(identity.accountPage);

    expect(api.get).toHaveBeenCalledWith('/admin/users', {
      params: {
        page: 1,
        size: 20,
        sort: 'createdAt,desc',
        keyword: 'an',
        role: 'ACCOUNTANT',
        status: 'ACTIVE',
      },
    });
  });

  it('listAdminUsers drops blank filters and defaults paging', async () => {
    api.get.mockResolvedValue({ data: identity.accountPage });

    await listAdminUsers({ keyword: '', role: undefined, status: null });

    expect(api.get).toHaveBeenCalledWith('/admin/users', {
      params: { page: 0, size: 20 },
    });
  });

  it('getAdminUser calls GET /admin/users/{id}', async () => {
    api.get.mockResolvedValue({ data: identity.account });

    await expect(getAdminUser(3)).resolves.toEqual(identity.account);
    expect(api.get).toHaveBeenCalledWith('/admin/users/3');
  });

  it('createAdminUser with an admin-entered password sends it and returns the 201 body (null temporaryPassword)', async () => {
    api.post.mockResolvedValue({ data: identity.createdAccountResponseAdminSet, status: 201 });

    await expect(
      createAdminUser({ ...identity.createAccountRequest, id: 9, status: 'ACTIVE' }),
    ).resolves.toEqual(identity.createdAccountResponseAdminSet);

    expect(api.post).toHaveBeenCalledTimes(1);
    expect(api.post).toHaveBeenCalledWith('/admin/users', identity.createAccountRequest);
  });

  it.each([
    ['omitted', {}],
    ['null', { temporaryPassword: null }],
    ['empty string', { temporaryPassword: '' }],
  ])('createAdminUser omits temporaryPassword when %s (server generates)', async (_label, extra) => {
    api.post.mockResolvedValue({ data: identity.createdAccountResponse, status: 201 });

    await expect(
      createAdminUser({ ...identity.createAccountRequestGenerated, ...extra }),
    ).resolves.toEqual(identity.createdAccountResponse);

    expect(api.post).toHaveBeenCalledTimes(1);
    expect(api.post).toHaveBeenCalledWith('/admin/users', identity.createAccountRequestGenerated);
    const body = api.post.mock.calls[0][1];
    expect(body).not.toHaveProperty('temporaryPassword');
    expect(Object.keys(body).sort()).toEqual(
      Object.keys(identity.createAccountRequestGenerated).sort(),
    );
  });

  it('updateAdminUser sends exactly {fullName,email,phone} to PUT /admin/users/{id}', async () => {
    api.put.mockResolvedValue({ data: identity.account });

    await updateAdminUser(3, { ...identity.updateAccountRequest, role: 'ADMIN', status: 'LOCKED', username: 'x' });

    expect(api.put).toHaveBeenCalledWith('/admin/users/3', identity.updateAccountRequest);
  });

  it('changeAdminUserRole sends exactly {role} to PUT /admin/users/{id}/role', async () => {
    api.put.mockResolvedValue({ data: { ...identity.account, role: 'STAFF' } });

    await changeAdminUserRole(3, { role: 'STAFF', status: 'LOCKED' });
    await changeAdminUserRole(3, 'ADMIN');

    expect(api.put).toHaveBeenCalledWith('/admin/users/3/role', { role: 'STAFF' });
    expect(api.put).toHaveBeenLastCalledWith('/admin/users/3/role', { role: 'ADMIN' });
  });

  it('changeAdminUserStatus sends exactly {status} to PUT /admin/users/{id}/status', async () => {
    api.put.mockResolvedValue({ data: { ...identity.account, status: 'LOCKED' } });

    await changeAdminUserStatus(3, { status: 'LOCKED', role: 'ADMIN' });
    await changeAdminUserStatus(3, 'ACTIVE');

    expect(api.put).toHaveBeenCalledWith('/admin/users/3/status', { status: 'LOCKED' });
    expect(api.put).toHaveBeenLastCalledWith('/admin/users/3/status', { status: 'ACTIVE' });
  });

  it('resetAdminUserPassword(id) posts with no body and resolves the generated password on 200', async () => {
    api.post.mockResolvedValue({ data: identity.resetPasswordResponse, status: 200 });

    await expect(resetAdminUserPassword(3)).resolves.toEqual(
      identity.resetPasswordResponse,
    );
    await expect(resetAdminUserPassword(3, '')).resolves.toEqual(
      identity.resetPasswordResponse,
    );
    await expect(resetAdminUserPassword(3, { temporaryPassword: null })).resolves.toEqual(
      identity.resetPasswordResponse,
    );

    expect(api.post).toHaveBeenCalledTimes(3);
    expect(api.post).toHaveBeenCalledWith('/admin/users/3/reset-password');
    api.post.mock.calls.forEach((call) => expect(call).toHaveLength(1));
  });

  it.each([
    ['string password', (pw) => resetAdminUserPassword(3, pw)],
    ['object password', (pw) => resetAdminUserPassword(3, { temporaryPassword: pw, role: 'ADMIN' })],
  ])('resetAdminUserPassword with %s posts {temporaryPassword} and resolves null on 200', async (_label, run) => {
    api.post.mockResolvedValue({ data: identity.resetPasswordResponseAdminSet, status: 200 });

    await expect(run('dummy-password')).resolves.toEqual(
      identity.resetPasswordResponseAdminSet,
    );

    expect(api.post).toHaveBeenCalledTimes(1);
    expect(api.post).toHaveBeenCalledWith('/admin/users/3/reset-password', {
      temporaryPassword: 'dummy-password',
    });
  });
});

describe('storeFreshSession / readFreshSession', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  const freshBody = {
    token: 'fresh-token',
    expiresAt: '2999-01-01T00:00:00',
    user: { ...identity.meResponse, mustChangePassword: false },
  };

  it('stores a valid fresh {token,expiresAt,user} via the session keys', () => {
    expect(storeFreshSession(freshBody)).toEqual(freshBody);
    expect(localStorage.getItem('token')).toBe('fresh-token');
    expect(localStorage.getItem('expiresAt')).toBe('2999-01-01T00:00:00');
    expect(JSON.parse(localStorage.getItem('user')).username).toBe(
      identity.meResponse.username,
    );
  });

  it.each([
    ['undefined body', undefined],
    ['null body', null],
    ['empty object', {}],
    ['missing token', { expiresAt: freshBody.expiresAt, user: freshBody.user }],
    ['blank token', { ...freshBody, token: '  ' }],
    ['unparseable expiresAt', { ...freshBody, expiresAt: 'not-a-date' }],
    ['unknown role', { ...freshBody, user: { ...freshBody.user, role: 'ROOT' } }],
    ['missing user', { token: freshBody.token, expiresAt: freshBody.expiresAt }],
  ])('returns null and stores nothing for %s', (_label, body) => {
    localStorage.setItem('token', 'old-token');
    expect(readFreshSession(body)).toBeNull();
    expect(storeFreshSession(body)).toBeNull();
    // Existing session is left untouched so callers can fall back to /me.
    expect(localStorage.getItem('token')).toBe('old-token');
  });
});

describe('validateNewPassword', () => {
  it('accepts a valid password', () => {
    expect(validateNewPassword('abcd1234')).toBeNull();
  });

  it.each([
    ['empty', ''],
    ['too short', 'abc1'],
    ['no digit', 'abcdefgh'],
    ['no letter', '12345678'],
  ])('rejects %s', (_label, value) => {
    expect(validateNewPassword(value)).toMatch(/password/i);
  });

  it('rejects a password over 72 UTF-8 bytes (multibyte chars)', () => {
    // 37 x 2-byte chars + 'a1' = 76 bytes, 39 characters.
    expect(validateNewPassword(`${'é'.repeat(37)}a1`)).toMatch(/72 bytes/);
  });

  it('accepts a password of exactly 72 UTF-8 bytes', () => {
    // 'a1' + 35 x 2-byte chars = 72 bytes.
    expect(validateNewPassword(`a1${'é'.repeat(35)}`)).toBeNull();
  });
});
