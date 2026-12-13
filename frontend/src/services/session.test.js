import {
  clearSession,
  getStoredUser,
  getTokenExpiresAt,
  isSessionExpired,
  parseExpiresAt,
  setSession,
  setStoredUser,
} from './session';

describe('session storage', () => {
  beforeEach(() => localStorage.clear());
  afterEach(() => localStorage.clear());

  it('stores token, expiresAt and user', () => {
    const user = { id: 3, role: 'ACCOUNTANT' };
    setSession({ token: 'tok', expiresAt: '2999-01-01T00:00:00', user });

    expect(localStorage.getItem('token')).toBe('tok');
    expect(getTokenExpiresAt()).toBe('2999-01-01T00:00:00');
    expect(getStoredUser()).toEqual(user);
  });

  it('isSessionExpired is based only on expiresAt', () => {
    localStorage.setItem('expiresAt', '2026-12-11T10:00:00Z');
    expect(isSessionExpired(Date.parse('2026-12-11T09:00:00Z'))).toBe(false);
    expect(isSessionExpired(Date.parse('2026-12-11T11:00:00Z'))).toBe(true);
  });

  describe('parseExpiresAt', () => {
    it('parses a naive ISO datetime as Vietnam time (UTC+7)', () => {
      expect(parseExpiresAt('2999-01-01T00:00:00')).toBe(
        Date.parse('2999-01-01T00:00:00+07:00'),
      );
      // 2026-12-11T09:00 at +07 is already past at 03:00Z.
      localStorage.setItem('expiresAt', '2026-12-11T09:00:00');
      expect(isSessionExpired(Date.parse('2026-12-11T03:00:00Z'))).toBe(true);
      expect(isSessionExpired(Date.parse('2026-12-11T01:00:00Z'))).toBe(false);
    });

    it('leaves offset/Z strings unchanged', () => {
      expect(parseExpiresAt('2026-12-11T09:00:00Z')).toBe(
        Date.parse('2026-12-11T09:00:00Z'),
      );
      expect(parseExpiresAt('2026-12-11T09:00:00+07:00')).toBe(
        Date.parse('2026-12-11T09:00:00+07:00'),
      );
    });

    it('returns null for garbage and empty values', () => {
      expect(parseExpiresAt('not-a-date')).toBeNull();
      expect(parseExpiresAt('')).toBeNull();
      expect(parseExpiresAt(null)).toBeNull();
      expect(parseExpiresAt(undefined)).toBeNull();
    });
  });

  it('missing or unparseable expiresAt is not expired by this check', () => {
    expect(isSessionExpired()).toBe(false);
    localStorage.setItem('expiresAt', 'not-a-date');
    expect(isSessionExpired()).toBe(false);
  });

  it('clearSession removes token, user and expiresAt', () => {
    setSession({ token: 'tok', expiresAt: '2999-01-01T00:00:00', user: { id: 1 } });
    clearSession();

    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('user')).toBeNull();
    expect(localStorage.getItem('expiresAt')).toBeNull();
  });

  it('setStoredUser ignores unreadable storage on read', () => {
    localStorage.setItem('user', '{bad json');
    expect(getStoredUser()).toBeNull();
    setStoredUser({ id: 9 });
    expect(getStoredUser()).toEqual({ id: 9 });
  });
});
