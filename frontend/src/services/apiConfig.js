import axios from 'axios';
import queryClient from 'queryClient';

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

// Xử lý các lỗi phản hồi (token hết hạn, không có quyền, ...)
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response) {
      const { status, data } = error.response;

      if (status === 401) {
        // Token hết hạn hoặc không hợp lệ: xóa cache và quay về trang đăng nhập
        localStorage.removeItem('token');
        localStorage.removeItem('user');
        queryClient.clear();
        if (window.location.pathname !== '/auth/sign-in') {
          window.location.href = '/auth/sign-in';
        }
      } else if (status === 403) {
        console.error('Authentication Error: Access forbidden', data);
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
