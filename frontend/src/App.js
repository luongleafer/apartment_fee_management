import './assets/css/App.css';
import { Routes, Route, Navigate } from 'react-router-dom';
import AuthLayout from './layouts/auth';
import AdminLayout from './layouts/admin';
import UserLayout from './layouts/user';
import { ChakraProvider, useToast } from '@chakra-ui/react';
import initialTheme from './theme/theme';
import { useEffect, useState } from 'react';
import AuthGuard from './authguard/AuthGuard'; // Import AuthGuard

import { useLocation } from 'react-router-dom';

// The apiConfig interceptor dispatches this event for 403s that are not
// PASSWORD_CHANGE_REQUIRED; show exactly one permission toast per event.
function ForbiddenToastListener() {
  const toast = useToast();
  useEffect(() => {
    const handler = () => {
      toast({
        id: 'forbidden',
        title: "You don't have permission to perform this action.",
        status: 'error',
        duration: 3000,
        isClosable: true,
      });
    };
    window.addEventListener('bluemoon:forbidden', handler);
    return () => window.removeEventListener('bluemoon:forbidden', handler);
  }, [toast]);
  return null;
}

export default function Main() {
  const [currentTheme, setCurrentTheme] = useState(initialTheme);
  const location = useLocation();

  return (
    <ChakraProvider theme={currentTheme}>
      <ForbiddenToastListener />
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
