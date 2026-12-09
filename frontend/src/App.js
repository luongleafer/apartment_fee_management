import './assets/css/App.css';
import { Routes, Route, Navigate } from 'react-router-dom';
import AuthLayout from './layouts/auth';
import AdminLayout from './layouts/admin';
import UserLayout from './layouts/user';
import { ChakraProvider } from '@chakra-ui/react';
import initialTheme from './theme/theme';
import { useState } from 'react';
import AuthGuard from './authguard/AuthGuard'; // Import AuthGuard

import { useLocation } from 'react-router-dom';

export default function Main() {
  const [currentTheme, setCurrentTheme] = useState(initialTheme);
  const location = useLocation();

  return (
    <ChakraProvider theme={currentTheme}>
      <Routes>
        <Route path="auth/*" element={<AuthLayout />} />

        {/* Bọc admin và user bằng AuthGuard đúng cách */}
        <Route
          key={location.pathname}
          path="admin/*"
          element={
            <AuthGuard>
              <AdminLayout theme={currentTheme} setTheme={setCurrentTheme} />
            </AuthGuard>
          }
        />
        <Route
          path="user/*"
          element={
            <AuthGuard>
              <UserLayout theme={currentTheme} setTheme={setCurrentTheme} />
            </AuthGuard>
          }
        />

        <Route path="/" element={<Navigate to="/auth/sign-in" replace />} />
      </Routes>
    </ChakraProvider>
  );
}
