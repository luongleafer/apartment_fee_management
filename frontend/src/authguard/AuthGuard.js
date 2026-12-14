import { useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { useToast } from '@chakra-ui/react';
import { useMeQuery } from 'hooks/useMe';
import {
  clearSession,
  getStoredUser,
  getToken,
  isSessionExpired,
} from 'services/session';
import queryClient from 'queryClient';

const AuthGuard = ({ children }) => {
  const navigate = useNavigate();
  const toast = useToast();
  const { data: me } = useMeQuery();
  const warnedRef = useRef(false);

  // Session expiry comes only from the stored expiresAt; the JWT is never
  // decoded. A missing/unparseable expiresAt is left to GET /me / 401.
  useEffect(() => {
    const token = getToken();
    if (!token) {
      clearSession();
      queryClient.clear();
      if (!warnedRef.current) {
        warnedRef.current = true;
        toast({
          title: 'Phiên đăng nhập của bạn đã hết hạn!',
          description: 'Vui lòng đăng nhập lại!',
          status: 'warning',
          duration: 3000,
          isClosable: true,
        });
      }
      navigate('/auth/sign-in', { replace: true });
      return;
    }

    if (isSessionExpired()) {
      clearSession();
      queryClient.clear();
      toast({
        title: 'Phiên đăng nhập của bạn đã hết hạn!',
        description: 'Vui lòng đăng nhập lại!',
        status: 'warning',
        duration: 3000,
        isClosable: true,
      });
      navigate('/auth/sign-in', { replace: true });
      return;
    }

    const user = me ?? getStoredUser();
    if (user && user.mustChangePassword === true) {
      navigate('/auth/change-password', { replace: true });
    }
  }, [navigate, toast, me]);

  // Periodic re-check for expiry while mounted (stored user is kept in sync
  // with GET /me by useMeQuery).
  useEffect(() => {
    const checkExpiry = () => {
      if (!getToken() || isSessionExpired()) {
        clearSession();
        queryClient.clear();
        navigate('/auth/sign-in', { replace: true });
        return;
      }
      const storedUser = getStoredUser();
      if (storedUser && storedUser.mustChangePassword === true) {
        navigate('/auth/change-password', { replace: true });
      }
    };
    const interval = setInterval(checkExpiry, 60000);
    return () => clearInterval(interval);
  }, [navigate]);

  return children;
};

export default AuthGuard;
