import api from 'services/apiConfig';
import { parseApiError } from 'services/apiErrors';

// Transport for the identity self-service endpoints in
// docs/knowledge-base/modules/identity.md: GET /me, PUT /me, PUT /me/password.
// The user is taken from the JWT by the backend, so no userId is ever sent.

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
