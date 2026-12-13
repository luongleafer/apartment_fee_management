import api, { parseApiError } from './apiConfig';
import * as apiErrors from './apiErrors';
import queryClient from 'queryClient';
import {
  forbiddenError,
  passwordChangeRequiredError,
  unauthorizedError,
} from '../test/fixtures/errors';

const originalLocation = window.location;
const originalAdapter = api.defaults.adapter;

// jsdom keeps `location` read-only, so replace it with a writable stub and put
// the real one back when the test finishes.
function stubLocation(pathname, href = `http://localhost:3000${pathname}`) {
  delete window.location;
  window.location = { pathname, href };
}

function httpError(status, data, url) {
  const error = new Error(`Request failed with status code ${status}`);
  error.isAxiosError = true;
  error.response = { status, data, config: url ? { url } : undefined };
  if (url) error.config = { url };
  return error;
}

function okResponse(config, data = { ok: true }) {
  return { data, status: 200, statusText: 'OK', headers: {}, config };
}

describe('apiConfig', () => {
  let requests;
  let consoleError;

  beforeEach(() => {
    requests = [];
    localStorage.clear();
    stubLocation('/admin/bill');
    consoleError = jest.spyOn(console, 'error').mockImplementation(() => {});
  });

  afterEach(() => {
    jest.restoreAllMocks();
    api.defaults.adapter = originalAdapter;
    window.location = originalLocation;
    localStorage.clear();
  });

  it('creates the single axios instance under the /api base URL', () => {
    expect(api.defaults.baseURL).toBe('http://localhost:9090/api');
  });

  it('re-exports the shared error parser', () => {
    expect(parseApiError).toBe(apiErrors.parseApiError);
  });

  it('attaches the bearer token from localStorage', async () => {
    localStorage.setItem('token', 'jwt-token');
    api.defaults.adapter = async (config) => {
      requests.push(config);
      return okResponse(config);
    };

    await api.get('/me');

    expect(requests).toHaveLength(1);
    expect(requests[0].headers.Authorization).toBe('Bearer jwt-token');
    expect(requests[0].headers['Content-Type']).toBe('application/json');
  });

  it('sends no Authorization header without a token', async () => {
    api.defaults.adapter = async (config) => {
      requests.push(config);
      return okResponse(config);
    };

    await api.get('/me');

    expect(requests[0].headers.Authorization).toBeUndefined();
  });

  it('passes successful responses through untouched', async () => {
    api.defaults.adapter = async (config) => okResponse(config, { id: 3 });

    const response = await api.get('/me');

    expect(response.data).toEqual({ id: 3 });
    expect(response.status).toBe(200);
  });

  it('clears the session, cache and redirects on 401', async () => {
    localStorage.setItem('token', 'expired-token');
    localStorage.setItem('expiresAt', '2026-12-08T11:30:00');
    localStorage.setItem('user', JSON.stringify({ id: 3, role: 'ACCOUNTANT' }));
    const clearCache = jest.spyOn(queryClient, 'clear');
    const error = httpError(401, unauthorizedError);
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.get('/me')).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('expiresAt')).toBeNull();
    expect(localStorage.getItem('user')).toBeNull();
    expect(clearCache).toHaveBeenCalledTimes(1);
    expect(window.location.href).toBe('/auth/sign-in');
  });

  it('leaves a 401 from the login request itself untouched (no clear, no redirect)', async () => {
    stubLocation('/auth/sign-in');
    localStorage.setItem('token', 'expired-token');
    localStorage.setItem('expiresAt', '2026-12-08T11:30:00');
    const clearCache = jest.spyOn(queryClient, 'clear');
    const error = httpError(401, unauthorizedError, '/auth/login');
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.post('/auth/login', {})).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBe('expired-token');
    expect(localStorage.getItem('expiresAt')).toBe('2026-12-08T11:30:00');
    expect(clearCache).not.toHaveBeenCalled();
    expect(window.location.href).toBe('http://localhost:3000/auth/sign-in');
  });

  it('redirects to change-password on 403 PASSWORD_CHANGE_REQUIRED without clearing the session', async () => {
    localStorage.setItem('token', 'valid-token');
    const error = httpError(403, passwordChangeRequiredError);
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.get('/admin/users')).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBe('valid-token');
    expect(window.location.href).toBe('/auth/change-password');
  });

  it('does not redirect to change-password for a PASSWORD_CHANGE_REQUIRED from /me/password', async () => {
    localStorage.setItem('token', 'valid-token');
    const error = httpError(403, passwordChangeRequiredError, '/me/password');
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.put('/me/password', {})).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBe('valid-token');
    expect(window.location.href).toBe('http://localhost:3000/admin/bill');
  });

  it('does not redirect on 403 PASSWORD_CHANGE_REQUIRED while already on /auth/change-password', async () => {
    stubLocation('/auth/change-password');
    localStorage.setItem('token', 'valid-token');
    const error = httpError(403, passwordChangeRequiredError);
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.get('/admin/users')).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBe('valid-token');
    expect(window.location.href).toBe('http://localhost:3000/auth/change-password');
  });

  it('does not redirect on 403 PASSWORD_CHANGE_REQUIRED from an /auth/* url', async () => {
    localStorage.setItem('token', 'valid-token');
    const error = httpError(403, passwordChangeRequiredError, '/auth/dummy');
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.post('/auth/dummy', {})).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBe('valid-token');
    expect(window.location.href).toBe('http://localhost:3000/admin/bill');
  });

  it('still redirects on 403 PASSWORD_CHANGE_REQUIRED from a look-alike non-exempt url', async () => {
    localStorage.setItem('token', 'valid-token');
    const error = httpError(403, passwordChangeRequiredError, '/me/password-history?x=1');
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.get('/me/password-history', { params: { x: 1 } })).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBe('valid-token');
    expect(window.location.href).toBe('/auth/change-password');
  });

  it('keeps the session, logs and dispatches bluemoon:forbidden on other 403', async () => {
    localStorage.setItem('token', 'valid-token');
    const onForbidden = jest.fn();
    window.addEventListener('bluemoon:forbidden', onForbidden);
    const error = httpError(403, forbiddenError);
    api.defaults.adapter = () => Promise.reject(error);

    try {
      await expect(api.get('/admin/users')).rejects.toBe(error);
    } finally {
      window.removeEventListener('bluemoon:forbidden', onForbidden);
    }

    expect(localStorage.getItem('token')).toBe('valid-token');
    expect(window.location.href).toBe('http://localhost:3000/admin/bill');
    expect(consoleError).toHaveBeenCalledWith(
      'Authentication Error: Access forbidden',
      forbiddenError,
    );
    expect(onForbidden).toHaveBeenCalledTimes(1);
    expect(onForbidden.mock.calls[0][0].detail.message).toBe(forbiddenError.message);
  });

  it('keeps the session and logs on 500', async () => {
    localStorage.setItem('token', 'valid-token');
    const error = httpError(500, { message: 'boom' });
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.get('/me')).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBe('valid-token');
    expect(consoleError).toHaveBeenCalledWith('Server Error:', {
      message: 'boom',
    });
  });

  it('logs network failures without touching the session', async () => {
    localStorage.setItem('token', 'valid-token');
    const error = new Error('Network Error');
    error.request = {};
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.get('/me')).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBe('valid-token');
    expect(consoleError).toHaveBeenCalledWith(
      'Network Error: No response received',
      error.request,
    );
  });

  it('logs request setup failures that never reached the network', async () => {
    localStorage.setItem('token', 'valid-token');
    const error = new Error('bad config');
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.get('/me')).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBe('valid-token');
    expect(consoleError).toHaveBeenCalledWith(
      'Error during request setup:',
      'bad config',
    );
  });
});
