import React, { useState, useEffect } from 'react';
import { useToast } from '@chakra-ui/react';
import { useNavigate } from 'react-router-dom';
import { WarningIcon } from '@chakra-ui/icons'; // Import icon from Chakra UI
import api from 'services/apiConfig';
import { parseApiError } from 'services/apiErrors';
import {
  clearSession,
  getStoredUser,
  getToken,
  isSessionExpired,
  parseExpiresAt,
  setSession,
} from 'services/session';
import queryClient from 'queryClient';
import FormErrors from 'components/errors/FormErrors';
import { isRole } from 'constants/roles';
// Chakra imports
import {
  Box,
  Button,
  Checkbox,
  Flex,
  FormControl,
  FormLabel,
  Heading,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';
// Custom components
import DefaultAuth from 'layouts/auth/Default';
import AuthInput from 'components/fields/AuthInput';
// Assets
import illustration from 'assets/img/auth/auth.png';

// Single landing page for every valid role. The docs define no per-role landing
// page (M1-04), and the only live shell is the board app: the resident `/user/*`
// shell is legacy and scheduled for removal (M5-01). Revisit if a landing-page
// policy lands in docs/knowledge-base.
const LANDING_PATH = '/admin/dashboard';

// The role is read from the response `user`, never decoded from the JWT
// (docs/knowledge-base/04-api-conventions.md, "Xác thực"). Session expiry
// comes only from the response `expiresAt`.
const readLoginResponse = (data) => {
  if (!data || typeof data !== 'object') return null;

  const { token, expiresAt, user } = data;
  if (typeof token !== 'string' || token.trim().length === 0) return null;
  if (typeof expiresAt !== 'string' || parseExpiresAt(expiresAt) === null)
    return null;
  if (!user || typeof user !== 'object' || !isRole(user.role)) return null;

  return { token, expiresAt, user };
};

function SignIn() {
  // Chakra color mode
  const navigate = useNavigate(); // 🔹 Must declare useNavigate() here
  const toast = useToast(); // 🔹 Hook to display notifications
  const textColor = useColorModeValue('navy.700', 'white');
  const textColorSecondary = 'gray.400';
  const [name, setName] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState([]);

  useEffect(() => {
    if (!getToken()) return;

    // Expiry is based only on the stored expiresAt; never decode the JWT.
    if (isSessionExpired()) {
      clearSession();
      queryClient.clear();
      return;
    }

    // Honour the forced-password-change gate across reloads.
    const storedUser = getStoredUser();
    if (storedUser && storedUser.mustChangePassword === true) {
      navigate('/auth/change-password', { replace: true });
      return;
    }

    try {
      toast({
        title: 'Bạn đã đăng nhập trước đó!',
        description: 'Bạn sẽ được chuyển hướng trong giây lát…',
        status: 'info',
        duration: 2000,
        isClosable: true,
      });

      navigate(LANDING_PATH);
    } catch (err) {
      console.error('Token check error:', err);
      clearSession();
    }
  }, [navigate, toast]);

  const handleLogin = async (e) => {
    if (e) e.preventDefault();
    setError('');
    setFieldErrors([]);

    // Check if name and password have values
    if (!name.trim() || !password.trim()) {
      setError('Tên đăng nhập và mật khẩu không được để trống.');
      return;
    }

    const requestBody = { username: name.trim(), password };

    try {
      const response = await api.post('/auth/login', requestBody);
      const session = readLoginResponse(response.data);

      if (!session) {
        setError(
          'Phản hồi đăng nhập không hợp lệ: máy chủ không trả về token, expiresAt hợp lệ và người dùng với vai trò đã biết.',
        );
        return;
      }

      const { token, expiresAt, user } = session;

      setSession({ token, expiresAt, user });

      toast({
        title: 'Đăng nhập thành công!',
        description: 'Bạn sẽ được chuyển hướng trong giây lát…',
        status: 'success',
        duration: 2000, // 2 giây
        isClosable: true,
      });

      if (user.mustChangePassword) {
        navigate('/auth/change-password', { replace: true });
        return;
      }

      navigate(LANDING_PATH);
    } catch (err) {
      // `BAD_CREDENTIALS`/`ACCOUNT_LOCKED` stay on the form; the interceptor
      // already exempts sign-in from the 401 redirect.
      const parsed = parseApiError(err);
      setError(parsed.message);
      if (parsed.errors && parsed.errors.length > 0) {
        setFieldErrors(parsed.errors);
      }
      console.error('Login Error:', err);
    }
  };

  return (
    <DefaultAuth illustrationBackground={illustration} image={illustration}>
      <Flex
        maxW={{ base: '100%', md: 'max-content' }}
        w="100%"
        mx={{ base: 'auto', lg: '0px' }}
        me="auto"
        h="100%"
        alignItems="start"
        justifyContent="center"
        mb={{ base: '30px', md: '60px' }}
        px={{ base: '25px', md: '0px' }}
        mt={{ base: '40px', md: '14vh' }}
        flexDirection="column"
      >
        <Box me="auto">
          <Heading color={textColor} fontSize="36px" mb="10px">
            Đăng nhập
          </Heading>
          <Text
            mb="36px"
            ms="4px"
            color={textColorSecondary}
            fontWeight="400"
            fontSize="md"
          >
            Nhập tên đăng nhập và mật khẩu để đăng nhập!
          </Text>
        </Box>
        <Flex
          as="form"
          onSubmit={handleLogin}
          zIndex="2"
          direction="column"
          w={{ base: '100%', md: '420px' }}
          maxW="100%"
          background="transparent"
          borderRadius="15px"
          mx={{ base: 'auto', lg: 'unset' }}
          me="auto"
          mb={{ base: '20px', md: 'auto' }}
        >
          <AuthInput
            label="Tên đăng nhập"
            isRequired
            type="text"
            placeholder="Tên đăng nhập"
            value={name}
            onChange={(e) => setName(e.target.value)}
          />
          <AuthInput
            label="Mật khẩu"
            isRequired
            secure
            placeholder="Tối thiểu 8 ký tự"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
          <Flex justifyContent="space-between" align="center" mb="24px">
            <FormControl display="flex" alignItems="center">
              <Checkbox
                id="remember-login"
                colorScheme="brandScheme"
                me="10px"
              />
              <FormLabel
                htmlFor="remember-login"
                mb="0"
                fontWeight="normal"
                color={textColor}
                fontSize="sm"
              >
                Ghi nhớ đăng nhập
              </FormLabel>
            </FormControl>
          </Flex>
          <Button
            type="submit"
            fontSize="sm"
            variant="brand"
            fontWeight="500"
            w="100%"
            h="50"
            mb="24px"
          >
            Đăng nhập
          </Button>
          {error && (
            <Text color="red.500" mt="10px" fontSize="md" fontWeight="bold">
              <WarningIcon boxSize={4} color="red.500" mr={2} />{' '}
              {/* Icon cảnh báo */}
              {error}
            </Text>
          )}
          <FormErrors errors={fieldErrors} />
        </Flex>
      </Flex>
    </DefaultAuth>
  );
}

export default SignIn;
