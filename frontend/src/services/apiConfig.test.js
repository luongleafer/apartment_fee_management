import api, { parseApiError } from './apiConfig';
import * as apiErrors from './apiErrors';
import queryClient from 'queryClient';
import {
  forbiddenError,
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

function httpError(status, data) {
  const error = new Error(`Request failed with status code ${status}`);
  error.isAxiosError = true;
  error.response = { status, data };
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
    localStorage.setItem('user', JSON.stringify({ id: 3, role: 'ACCOUNTANT' }));
    const clearCache = jest.spyOn(queryClient, 'clear');
    const error = httpError(401, unauthorizedError);
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.get('/me')).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('user')).toBeNull();
    expect(clearCache).toHaveBeenCalledTimes(1);
    expect(window.location.href).toBe('/auth/sign-in');
  });

  it('clears the session on 401 without redirecting away from sign-in', async () => {
    stubLocation('/auth/sign-in');
    localStorage.setItem('token', 'expired-token');
    jest.spyOn(queryClient, 'clear');
    const error = httpError(401, unauthorizedError);
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.post('/auth/login', {})).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBeNull();
    expect(window.location.href).toBe('http://localhost:3000/auth/sign-in');
  });

  it('keeps the session and logs on 403', async () => {
    localStorage.setItem('token', 'valid-token');
    const error = httpError(403, forbiddenError);
    api.defaults.adapter = () => Promise.reject(error);

    await expect(api.get('/admin/users')).rejects.toBe(error);

    expect(localStorage.getItem('token')).toBe('valid-token');
    expect(window.location.href).toBe('http://localhost:3000/admin/bill');
    expect(consoleError).toHaveBeenCalledWith(
      'Authentication Error: Access forbidden',
      forbiddenError,
    );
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
