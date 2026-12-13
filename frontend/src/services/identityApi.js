import api from 'services/apiConfig';
import { parseApiError } from 'services/apiErrors';
import { buildPageQuery, normalizePageResponse } from 'services/pagination';
import { parseExpiresAt, setSession } from 'services/session';
import { isRole } from 'constants/roles';

// Transport for the identity endpoints in
// docs/knowledge-base/modules/identity.md: self-service GET /me, PUT /me,
// PUT /me/password, plus account administration under /admin/users*
// (planned backend endpoints, built against the frozen contract).
// The user is taken from the JWT by the backend, so no userId is ever sent
// for self-service calls.

export function getMe() {
  return api.get('/me').then((response) => response.data);
}

export function updateMe({ fullName, email, phone } = {}) {
  return api
    .put('/me', { fullName, email, phone })
    .then((response) => response.data);
}

export function changePassword({ currentPassword, newPassword } = {}) {
  return api
    .put('/me/password', { currentPassword, newPassword })
    .then((response) => response.data);
}

/**
 * Validate a LoginResponse-shaped body ({token, expiresAt, user}) exactly as
 * sign-in does (`readLoginResponse` in views/auth/signIn/index.jsx). Returns
 * the session or null when the body is empty/malformed (e.g. legacy mocks).
 * Like sign-in, an already-expired expiresAt is accepted here; expiry is
 * enforced later from the stored value, not at validation time.
 */
export function readFreshSession(data) {
  if (!data || typeof data !== 'object') return null;
  const { token, expiresAt, user } = data;
  if (typeof token !== 'string' || token.trim().length === 0) return null;
  if (typeof expiresAt !== 'string' || parseExpiresAt(expiresAt) === null)
    return null;
  if (!user || typeof user !== 'object' || !isRole(user.role)) return null;
  return { token, expiresAt, user };
}

/**
 * PUT /me/password returns 200 with a fresh LoginResponse; tokens issued
 * before the password change are revoked (401 UNAUTHORIZED), so the new
 * token must be stored immediately, before any further request.
 * Returns the stored session, or null when no valid fresh session was
 * carried (callers then fall back to refetching /me with the old token).
 */
export function storeFreshSession(data) {
  const session = readFreshSession(data);
  if (!session) return null;
  setSession(session);
  return session;
}

/** Client-side mirror of the backend password rule (identity.md, rule 2). */
export function validateNewPassword(newPassword) {
  if (!newPassword) return 'New password is required.';
  if (newPassword.length < 8)
    return 'New password must be at least 8 characters long.';
  if (!/[A-Za-z]/.test(newPassword) || !/[0-9]/.test(newPassword))
    return 'New password must contain at least one letter and one digit.';
  if (new TextEncoder().encode(newPassword).length > 72)
    return 'New password must be at most 72 bytes long.';
  return null;
}

/**
 * Map a parsed PUT /me/password error onto form fields.
 * Returns `{ fieldErrors, message }`; `message` is set when no field applies.
 */
export function passwordErrorToFieldErrors(parsed) {
  if (parsed.code === 'WRONG_CURRENT_PASSWORD') {
    return { fieldErrors: { currentPassword: parsed.message }, message: null };
  }
  if (parsed.code === 'PASSWORD_UNCHANGED') {
    return { fieldErrors: { newPassword: parsed.message }, message: null };
  }
  if (parsed.code === 'VALIDATION_ERROR') {
    const fieldErrors = { ...parsed.fieldErrors };
    if (Object.keys(fieldErrors).length === 0) {
      fieldErrors.newPassword = parsed.message;
    }
    return { fieldErrors, message: null };
  }
  if (parsed.errors && parsed.errors.length > 0) {
    return { fieldErrors: { ...parsed.fieldErrors }, message: parsed.message };
  }
  return { fieldErrors: {}, message: parsed.message };
}

export function parsePasswordError(error) {
  return passwordErrorToFieldErrors(parseApiError(error));
}

// --- Account administration (ADMIN only) ------------------------------------
// Payloads are whitelisted by destructuring so stray form fields (role or
// status piggybacked on an edit, resident fields, ...) are dropped.

export function listAdminUsers({
  keyword,
  role,
  status,
  page,
  size,
  sort,
} = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort,
    filters: { keyword, role, status },
  });
  return api
    .get('/admin/users', { params })
    .then((response) => normalizePageResponse(response.data, params));
}

export function getAdminUser(id) {
  return api.get(`/admin/users/${id}`).then((response) => response.data);
}

export function createAdminUser({
  username,
  fullName,
  email,
  phone,
  role,
  temporaryPassword,
} = {}) {
  const body = { username, fullName, email, phone, role };
  if (typeof temporaryPassword === 'string' && temporaryPassword !== '') {
    body.temporaryPassword = temporaryPassword;
  }
  return api.post('/admin/users', body).then((response) => response.data);
}

export function updateAdminUser(id, { fullName, email, phone } = {}) {
  return api
    .put(`/admin/users/${id}`, { fullName, email, phone })
    .then((response) => response.data);
}

export function changeAdminUserRole(id, roleOrPayload) {
  const role =
    typeof roleOrPayload === 'string' ? roleOrPayload : roleOrPayload?.role;
  return api
    .put(`/admin/users/${id}/role`, { role })
    .then((response) => response.data);
}

export function changeAdminUserStatus(id, statusOrPayload) {
  const status =
    typeof statusOrPayload === 'string'
      ? statusOrPayload
      : statusOrPayload?.status;
  return api
    .put(`/admin/users/${id}/status`, { status })
    .then((response) => response.data);
}

export function resetAdminUserPassword(id, passwordOrPayload) {
  const temporaryPassword =
    typeof passwordOrPayload === 'string'
      ? passwordOrPayload
      : passwordOrPayload?.temporaryPassword;
  if (typeof temporaryPassword === 'string' && temporaryPassword !== '') {
    return api
      .post(`/admin/users/${id}/reset-password`, { temporaryPassword })
      .then((response) => response.data);
  }
  return api
    .post(`/admin/users/${id}/reset-password`)
    .then((response) => response.data);
}
