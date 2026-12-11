import api from 'services/apiConfig';
import { identity } from 'test/fixtures';
import {
  changePassword,
  getMe,
  updateMe,
  validateNewPassword,
} from './identityApi';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn(), put: jest.fn() },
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
