import axios from 'axios';
import queryClient from 'queryClient';
import { parseApiError } from './apiErrors';
import { clearSession } from './session';

const API_URL = process.env.REACT_APP_API_BASE_URL
  ? process.env.REACT_APP_API_BASE_URL + '/api'
  : 'http://localhost:9090/api';

// Cấu hình cơ bản cho axios
const api = axios.create({
  baseURL: API_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Đính kèm token với mỗi request
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error),
);

const requestUrl = (error) =>
  error?.config?.url || error?.response?.config?.url || '';

// Match on the normalized path (no query/hash, no origin or /api prefix) so
// look-alike paths such as /me/password-history are not treated as exempt.
const normalizedPath = (url) => {
  const withoutQuery = (url || '').split('?')[0].split('#')[0];
  return withoutQuery.replace(/^https?:\/\/[^/]+/, '');
};

const isLoginPath = (path) => path.endsWith('/auth/login');
const isPasswordPath = (path) => path.endsWith('/me/password');
const isAuthPath = (path) =>
  path.startsWith('/auth/') ||
  path.startsWith('/api/auth/') ||
  path === '/auth' ||
  path === '/api/auth';

// Xử lý các lỗi phản hồi theo status + code (docs 04, mục Xác thực):
// 401 xóa session và về sign-in (trừ chính request login); 403
// PASSWORD_CHANGE_REQUIRED chuyển sang màn đổi mật khẩu mà không xóa session;
// các 403 khác phát sự kiện bluemoon:forbidden để App hiện toast quyền.
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response) {
      const { status, data } = error.response;
      const path = normalizedPath(requestUrl(error));

      if (status === 401) {
        if (!isLoginPath(path)) {
          clearSession();
          queryClient.clear();
          if (window.location.pathname !== '/auth/sign-in') {
            window.location.href = '/auth/sign-in';
          }
        }
      } else if (status === 403) {
        const parsed = parseApiError(error);
        if (
          parsed.code === 'PASSWORD_CHANGE_REQUIRED' &&
          !isPasswordPath(path) &&
          !isAuthPath(path) &&
          window.location.pathname !== '/auth/change-password'
        ) {
          window.location.href = '/auth/change-password';
        } else if (parsed.code !== 'PASSWORD_CHANGE_REQUIRED') {
          console.error('Authentication Error: Access forbidden', data);
          window.dispatchEvent(
            new CustomEvent('bluemoon:forbidden', {
              detail: { message: parsed.message },
            }),
          );
        }
      } else if (status === 500) {
        console.error('Server Error:', data);
      }
    } else if (error.request) {
      console.error('Network Error: No response received', error.request);
    } else {
      console.error('Error during request setup:', error.message);
    }

    return Promise.reject(error);
  },
);

// Re-export the shared `{ code, message, errors[] }` parser so existing
// imports from `services/apiConfig` keep working.
export {
  API_ERROR_CODES,
  getApiErrorMessage,
  getFieldErrors,
  isApiErrorCode,
  parseApiError,
} from './apiErrors';

export default api;
