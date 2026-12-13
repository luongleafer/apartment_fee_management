// Session persistence helpers. The JWT itself is never decoded here:
// expiry comes only from the `expiresAt` returned by POST /auth/login.

const TOKEN_KEY = 'token';
const USER_KEY = 'user';
const EXPIRES_AT_KEY = 'expiresAt';

export function setSession({ token, expiresAt, user } = {}) {
  if (token) localStorage.setItem(TOKEN_KEY, token);
  if (expiresAt) localStorage.setItem(EXPIRES_AT_KEY, expiresAt);
  if (user) localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function getStoredUser() {
  try {
    const raw = localStorage.getItem(USER_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch (e) {
    return null;
  }
}

export function setStoredUser(user) {
  if (user) localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function getTokenExpiresAt() {
  return localStorage.getItem(EXPIRES_AT_KEY);
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
  localStorage.removeItem(EXPIRES_AT_KEY);
}

// Backend instants carry no offset and are Vietnam time (04#chung), so a
// naive ISO-like datetime is parsed as UTC+7 rather than the browser zone.
const NAIVE_DATETIME = /^\d{4}-\d{2}-\d{2}[T ]\d{2}:\d{2}(:\d{2}(\.\d+)?)?$/;

export function parseExpiresAt(value) {
  if (typeof value !== 'string' || value.trim().length === 0) return null;
  const trimmed = value.trim();
  const candidate = NAIVE_DATETIME.test(trimmed)
    ? `${trimmed.replace(' ', 'T')}+07:00`
    : trimmed;
  const time = Date.parse(candidate);
  return Number.isNaN(time) ? null : time;
}

export function isSessionExpired(now = Date.now()) {
  const time = parseExpiresAt(getTokenExpiresAt());
  if (time === null) return false;
  return time <= now;
}
