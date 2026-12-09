import { QueryClient } from '@tanstack/react-query';

// Sử dụng một singleton QueryClient để có thể truy cập từ interceptor của axios
// (ví dụ: xóa cache khi token hết hạn hoặc đăng xuất).
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30 * 1000,
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
});

export default queryClient;
