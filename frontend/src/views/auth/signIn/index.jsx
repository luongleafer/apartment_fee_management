/* eslint-disable */
import React, { useState, useEffect } from 'react';
import { useToast } from '@chakra-ui/react';
import { useNavigate } from 'react-router-dom';
import { WarningIcon } from '@chakra-ui/icons'; // Import icon from Chakra UI
import api from 'services/apiConfig';
import { parseApiError } from 'services/apiErrors';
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

const PASSWORD_CHANGE_NOTICE =
  'Password change required: you must change your password before using the system.';

// 🔹 Function to check if token is expired
const isTokenExpired = (token) => {
  try {
    const payload = JSON.parse(atob(token.split('.')[1])); // Decode payload from JWT
    return payload.exp * 1000 < Date.now(); // Compare expiration time with current time
  } catch (e) {
    return true; // Invalid token => consider as expired
  }
};

// The role is read from the response `user`, never decoded from the JWT
// (docs/knowledge-base/04-api-conventions.md, "Xác thực").
const readLoginResponse = (data) => {
  if (!data || typeof data !== 'object') return null;

  const { token, user } = data;
  if (typeof token !== 'string' || token.trim().length === 0) return null;
  if (!user || typeof user !== 'object' || !isRole(user.role)) return null;

  return { token, user };
};

// Stored session user, or null when absent/unreadable. Tokens are never decoded.
const readStoredUser = () => {
  try {
    const raw = localStorage.getItem('user');
    return raw ? JSON.parse(raw) : null;
  } catch (e) {
    return null;
  }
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
  const [notice, setNotice] = useState('');

  useEffect(() => {
    const token = localStorage.getItem('token');
    if (!token) return;

    // Expiry check only: the role is never decoded from the JWT.
    if (isTokenExpired(token)) {
      localStorage.removeItem('token');
      return;
    }

    // Honour the forced-password-change hold across reloads: a stored session
    // that still needs a new password must not be sent to the dashboard.
    const storedUser = readStoredUser();
    if (storedUser && storedUser.mustChangePassword === true) {
      setNotice(PASSWORD_CHANGE_NOTICE);
      return;
    }

    try {
      toast({
        title: 'You are logged in before!',
        description: 'You will be redirected shortly...',
        status: 'info',
        duration: 2000,
        isClosable: true,
      });

      navigate(LANDING_PATH);
    } catch (error) {
      console.error('Token check error:', error);
      localStorage.removeItem('token'); // Remove token if error
    }
  }, [navigate, toast]);

  const handleLogin = async () => {
    setError('');
    setNotice('');

    // Check if name and password have values
    if (!name.trim() || !password.trim()) {
      setError('Username and password must not be empty.');
      return;
    }

    const requestBody = { username: name.trim(), password };

    try {
      const response = await api.post('/auth/login', requestBody);
      const session = readLoginResponse(response.data);

      if (!session) {
        setError(
          'Login response is invalid: the server did not return a token and a user with a known role.',
        );
        return;
      }

      const { token, user } = session;

      localStorage.setItem('token', token);
      localStorage.setItem('user', JSON.stringify(user));

      toast({
        title: 'Login succesful!',
        description: 'You will be redirected shortly...',
        status: 'success',
        duration: 2000, // 2 giây
        isClosable: true,
      });

      // Forced password change has no screen yet (M1-05/M1-10): keep the
      // session, surface the requirement inline and stay off the dashboard. The
      // mount effect applies the same hold on reload.
      if (user.mustChangePassword) {
        setNotice(PASSWORD_CHANGE_NOTICE);
        return;
      }

      navigate(LANDING_PATH);
    } catch (err) {
      // `BAD_CREDENTIALS`/`ACCOUNT_LOCKED` stay on the form; the interceptor
      // already exempts sign-in from the 401 redirect.
      setError(parseApiError(err).message);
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
            Sign In
          </Heading>
          <Text
            mb="36px"
            ms="4px"
            color={textColorSecondary}
            fontWeight="400"
            fontSize="md"
          >
            Enter your username and password to sign in!
          </Text>
        </Box>
        <Flex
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
              label="Username"
              isRequired
              type="email"
              placeholder="Username"
              value={name}
              onChange={(e) => setName(e.target.value)}
            />
            <AuthInput
              label="Password"
              isRequired
              secure
              placeholder="Min. 8 characters"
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
                  Keep me logged in
                </FormLabel>
              </FormControl>
            </Flex>
            <Button
              fontSize="sm"
              variant="brand"
              fontWeight="500"
              w="100%"
              h="50"
              mb="24px"
              onClick={handleLogin}
            >
              Sign In
            </Button>
          {error && (
            <Text color="red.500" mt="10px" fontSize="md" fontWeight="bold">
              <WarningIcon boxSize={4} color="red.500" mr={2} />{' '}
              {/* Icon cảnh báo */}
              {error}
            </Text>
          )}
          {notice && (
            <Text color="orange.500" mt="10px" fontSize="md" fontWeight="bold">
              {notice}
            </Text>
          )}
        </Flex>
      </Flex>
    </DefaultAuth>
  );
}

export default SignIn;
