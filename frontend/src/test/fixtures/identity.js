// Frozen identity contract examples.
//
// Source: docs/knowledge-base/modules/identity.md (owner: Sơn), baseline
// 2026-12-09. Every payload here is copied from the documented examples; when
// the contract changes, change the doc and this fixture in the same PR.
//
// The createdAccountResponse/resetPasswordResponse shapes (one-time
// temporaryPassword in the response: a generated string, or null when the
// admin entered their own password) and the admin-entered/generated create
// request shapes follow docs/knowledge-base/modules/identity.md rule 11 /
// ADR 0010 (2026-12-13), the contract source for the optional
// temporaryPassword field.
//
// Passwords are dummy values, never real credentials.

export const loginRequest = {
  username: 'ketoan01',
  password: 'dummy-password',
};

export const loginResponse = {
  token: 'eyJhbGciOiJIUzI1NiJ9.dummy.signature',
  expiresAt: '2026-12-08T11:30:00',
  user: {
    id: 3,
    username: 'ketoan01',
    fullName: 'Nguyễn Văn A',
    role: 'ACCOUNTANT',
    mustChangePassword: true,
  },
};

export const meResponse = {
  id: 3,
  username: 'ketoan01',
  fullName: 'Nguyễn Văn A',
  email: 'a@example.com',
  phone: '0912345678',
  role: 'ACCOUNTANT',
  mustChangePassword: false,
  lastLoginAt: '2026-12-08T09:30:00',
};

export const account = {
  id: 3,
  username: 'ketoan01',
  fullName: 'Nguyễn Văn A',
  email: 'a@example.com',
  phone: '0912345678',
  role: 'ACCOUNTANT',
  status: 'ACTIVE',
  lastLoginAt: '2026-12-08T09:30:00',
  createdAt: '2026-12-01T08:00:00',
};

export const adminAccount = {
  id: 1,
  username: 'admin',
  fullName: 'Ban quản trị',
  email: 'bqt@example.com',
  phone: '0900000000',
  role: 'ADMIN',
  status: 'ACTIVE',
  lastLoginAt: '2026-12-08T08:00:00',
  createdAt: '2026-01-01T08:00:00',
};

export const accountPage = {
  content: [account, adminAccount],
  page: 0,
  size: 20,
  totalElements: 2,
  totalPages: 1,
};

export const createAccountRequest = {
  username: 'ketoan01',
  fullName: 'Nguyễn Văn A',
  email: 'a@example.com',
  phone: '0912345678',
  role: 'ACCOUNTANT',
  temporaryPassword: 'dummy-password',
};

export const createAccountRequestGenerated = {
  username: 'ketoan01',
  fullName: 'Nguyễn Văn A',
  email: 'a@example.com',
  phone: '0912345678',
  role: 'ACCOUNTANT',
};

export const createdAccountResponse = {
  ...account,
  temporaryPassword: 'dummy-temp-create',
};

export const createdAccountResponseAdminSet = {
  ...account,
  temporaryPassword: null,
};

export const updateAccountRequest = {
  fullName: 'Nguyễn Văn A',
  email: 'a@example.com',
  phone: '0912345678',
};

export const changeRoleRequest = { role: 'STAFF' };
export const changeStatusRequest = { status: 'LOCKED' };
export const resetPasswordResponse = { temporaryPassword: 'dummy-temp-reset' };
export const resetPasswordResponseAdminSet = { temporaryPassword: null };

export const changePasswordRequest = {
  currentPassword: 'dummy-password',
  newPassword: 'dummy-password-2',
};
