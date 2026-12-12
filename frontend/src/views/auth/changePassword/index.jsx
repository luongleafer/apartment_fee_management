import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import {
  useToast,
  Box,
  Button,
  Flex,
  Heading,
  Spinner,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';
import DefaultAuth from 'layouts/auth/Default';
import FormInput from 'components/fields/FormInput';
import FormErrors from 'components/errors/FormErrors';
import illustration from 'assets/img/auth/auth.png';
import { ME_QUERY_KEY, useMeQuery } from 'hooks/useMe';
import {
  changePassword,
  parsePasswordError,
  validateNewPassword,
} from 'services/identityApi';
import { getStoredUser, getToken, setStoredUser } from 'services/session';
import { clearSession } from 'services/session';
import { setSession } from 'services/session';
import { parseExpiresAt } from 'services/session';
import { isRole } from 'constants/roles';

const readLoginResponse = (data) => {
  if (!data || typeof data !== 'object') return null;

  const { token, expiresAt, user } = data;
  if (typeof token !== 'string' || token.trim().length === 0) return null;
  if (typeof expiresAt !== 'string' || parseExpiresAt(expiresAt) === null)
    return null;
  if (!user || typeof user !== 'object' || !isRole(user.role)) return null;

  return { token, expiresAt, user };
};

function ChangePassword() {
  const navigate = useNavigate();
  const toast = useToast();
  const textColor = useColorModeValue('navy.700', 'white');
  const textColorSecondary = 'gray.400';
  const queryClient = useQueryClient();
  const { data: me, isLoading, isError, refetch } = useMeQuery();
  const [formData, setFormData] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!getToken()) {
      navigate('/auth/sign-in', { replace: true });
    }
  }, [navigate]);

  // The screen is for a forced change only: a user who does not have to
  // change their password belongs on the dashboard. While /me is loading we
  // render a spinner instead of flashing a redirect.
  useEffect(() => {
    if (isLoading || isError) return;
    const user = me ?? getStoredUser();
    if (user && user.mustChangePassword === false) {
      navigate('/admin/dashboard', { replace: true });
    }
  }, [isLoading, isError, me, navigate]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
  };

  const validate = () => {
    const errors = {};
    if (!formData.currentPassword)
      errors.currentPassword = 'Current password is required.';
    if (!formData.newPassword) {
      errors.newPassword = 'New password is required.';
    } else {
      const pwError = validateNewPassword(formData.newPassword);
      if (pwError) errors.newPassword = pwError;
    }
    if (!formData.confirmPassword) {
      errors.confirmPassword = 'Confirm password is required.';
    } else if (formData.confirmPassword !== formData.newPassword) {
      errors.confirmPassword = 'Passwords do not match.';
    }
    return errors;
  };

  const handleSubmit = async () => {
    if (submitting) return;
    const errors = validate();
    setFormError('');
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }
    setFieldErrors({});
    setSubmitting(true);

    try {
      const response = await changePassword({
        currentPassword: formData.currentPassword,
        newPassword: formData.newPassword,
      });
      const session = readLoginResponse(response.data);
      setSession({ ...session });

      const result = await refetch();
      const freshUser = result?.data;
      const stored = getStoredUser();
      if (freshUser) {
        setStoredUser({ ...freshUser, mustChangePassword: false });
      } else if (stored) {
        setStoredUser({ ...stored, mustChangePassword: false });
      }
      // A successful PUT clears the flag even if a stale /me still reports it
      // (old tokens stay valid); patch the cache before navigating so the
      // guard cannot bounce back to this screen.
      queryClient.setQueryData(ME_QUERY_KEY, (prev) =>
        prev ? { ...prev, mustChangePassword: false } : prev,
      );
      toast({
        title: 'Password changed successfully!',
        status: 'success',
        duration: 3000,
        isClosable: true,
      });
      navigate('/admin/dashboard', { replace: true });
    } catch (err) {
      // Never clear the form: the typed input stays for correction.
      const mapped = parsePasswordError(err);
      setFieldErrors(mapped.fieldErrors);
      setFormError(mapped.message || '');
      console.error('Change password error:', err);
    } finally {
      setSubmitting(false);
    }
  };

  if (!getToken()) return null;
  if (isLoading) {
    return (
      <DefaultAuth illustrationBackground={illustration} image={illustration}>
        <Flex alignItems="center" justifyContent="center" minH="50vh">
          <Spinner />
        </Flex>
      </DefaultAuth>
    );
  }

  // Without a stored user we cannot know whether a change is required, so a
  // failed /me must not render the form as if all is well.
  if (isError && !getStoredUser()) {
    return (
      <DefaultAuth illustrationBackground={illustration} image={illustration}>
        <Flex
          alignItems="center"
          justifyContent="center"
          minH="50vh"
          flexDirection="column"
          gap="16px"
        >
          <Text color={textColorSecondary} fontSize="md">
            Could not load your account. Please try again.
          </Text>
          <Button variant="brand" onClick={() => refetch()}>
            Try again
          </Button>
        </Flex>
      </DefaultAuth>
    );
  }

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
            Change Password
          </Heading>
          <Text
            mb="36px"
            ms="4px"
            color={textColorSecondary}
            fontWeight="400"
            fontSize="md"
          >
            You must change your password before using the system.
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
          <FormInput
            label="Current password"
            isRequired
            type="password"
            name="currentPassword"
            placeholder="Current password"
            value={formData.currentPassword}
            onChange={handleChange}
            errorText={fieldErrors.currentPassword}
          />
          <FormInput
            label="New Password"
            isRequired
            type="password"
            name="newPassword"
            placeholder="Min. 8 characters"
            value={formData.newPassword}
            onChange={handleChange}
            errorText={fieldErrors.newPassword}
          />
          <FormInput
            label="Confirm new password"
            isRequired
            type="password"
            name="confirmPassword"
            placeholder="Confirm new password"
            value={formData.confirmPassword}
            onChange={handleChange}
            errorText={fieldErrors.confirmPassword}
          />
          <FormErrors errors={formError} />
          <Button
            fontSize="sm"
            variant="brand"
            fontWeight="500"
            w="100%"
            h="50"
            mb="24px"
            isDisabled={submitting}
            onClick={handleSubmit}
          >
            Change Password
          </Button>
        </Flex>
      </Flex>
    </DefaultAuth>
  );
}

export default ChangePassword;
