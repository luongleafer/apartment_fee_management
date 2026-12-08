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

// Normalize an axios error into a single human-readable message.
// FormErrors/Chakra toasts accept this string directly.
export const getApiErrorMessage = (error) => {
  const data = error?.response?.data;

  if (typeof data === 'string' && data.trim()) {
    return data;
  }

  if (Array.isArray(data)) {
    const messages = data.filter(
      (value) => typeof value === 'string' && value.trim(),
    );
    if (messages.length > 0) {
      return messages.join(' | ');
    }
  }

  if (data && typeof data === 'object') {
    if (typeof data.message === 'string' && data.message.trim()) {
      return data.message;
    }
    if (typeof data.error === 'string' && data.error.trim()) {
      return data.error;
    }

    const messages = Object.values(data).flatMap((value) => {
      if (typeof value === 'string' && value.trim()) {
        return [value];
      }
      if (Array.isArray(value)) {
        return value.filter(
          (item) => typeof item === 'string' && item.trim(),
        );
      }
      return [];
    });
    if (messages.length > 0) {
      return messages.join(' | ');
    }
  }

  if (error?.message?.includes('Network Error')) {
    return 'Cannot reach the server. Please try again later.';
  }

  if (typeof error?.message === 'string' && error.message.trim()) {
    return error.message;
  }

  return 'An unexpected error occurred.';
};

export default api;
