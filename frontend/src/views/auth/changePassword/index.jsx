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
  storeFreshSession,
  validateNewPassword,
} from 'services/identityApi';
import { getStoredUser, getToken, setStoredUser } from 'services/session';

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
      errors.currentPassword = 'Mật khẩu hiện tại là bắt buộc.';
    if (!formData.newPassword) {
      errors.newPassword = 'Mật khẩu mới là bắt buộc.';
    } else {
      const pwError = validateNewPassword(formData.newPassword);
      if (pwError) errors.newPassword = pwError;
    }
    if (!formData.confirmPassword) {
      errors.confirmPassword = 'Xác nhận mật khẩu là bắt buộc.';
    } else if (formData.confirmPassword !== formData.newPassword) {
      errors.confirmPassword = 'Mật khẩu không khớp.';
    }
    return errors;
  };

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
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
      // PUT /me/password returns a fresh LoginResponse and revokes tokens
      // issued before the change (401 UNAUTHORIZED); store the new token
      // BEFORE refetching /me. An empty/malformed body (legacy mocks/stubs
      // only — on a real backend the old token is already revoked, so the
      // fallback refetch 401s and the interceptor clears the session) falls
      // back to refetching with the existing token.
      const fresh = storeFreshSession(response);

      let freshUser = fresh ? fresh.user : null;
      // TanStack Query v5 refetch() resolves with {data, error} (it rejects
      // only under throwOnError, not configured here), so inspect
      // result.error rather than relying on catch. The .catch is a cheap
      // guard for any other refetch implementation.
      const result = await refetch().catch((err) => ({ error: err }));
      if (result?.error) {
        // Keep the freshly stored session; do not surface a refetch failure
        // as a password-change failure. Without a fresh session, surface it
        // instead of patching the cache and navigating on a failed /me.
        if (!fresh) throw result.error;
      } else if (result?.data) {
        freshUser = result.data;
      }
      if (freshUser) {
        setStoredUser({ ...freshUser, mustChangePassword: false });
      }
      // A successful PUT clears the flag even if a stale /me still reports it;
      // patch the cache before navigating so the guard cannot bounce back.
      queryClient.setQueryData(ME_QUERY_KEY, (prev) =>
        prev ? { ...prev, mustChangePassword: false } : prev,
      );
      toast({
        title: 'Đổi mật khẩu thành công!',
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
            Không thể tải tài khoản của bạn. Vui lòng thử lại.
          </Text>
          <Button variant="brand" onClick={() => refetch()}>
            Thử lại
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
            Đổi mật khẩu
          </Heading>
          <Text
            mb="36px"
            ms="4px"
            color={textColorSecondary}
            fontWeight="400"
            fontSize="md"
          >
            Bạn phải đổi mật khẩu trước khi sử dụng hệ thống.
          </Text>
        </Box>
        <Flex
          as="form"
          onSubmit={handleSubmit}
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
            label="Mật khẩu hiện tại"
            isRequired
            type="password"
            name="currentPassword"
            placeholder="Mật khẩu hiện tại"
            value={formData.currentPassword}
            onChange={handleChange}
            errorText={fieldErrors.currentPassword}
          />
          <FormInput
            label="Mật khẩu mới"
            isRequired
            type="password"
            name="newPassword"
            placeholder="Tối thiểu 8 ký tự"
            value={formData.newPassword}
            onChange={handleChange}
            errorText={fieldErrors.newPassword}
          />
          <FormInput
            label="Xác nhận mật khẩu mới"
            isRequired
            type="password"
            name="confirmPassword"
            placeholder="Xác nhận mật khẩu mới"
            value={formData.confirmPassword}
            onChange={handleChange}
            errorText={fieldErrors.confirmPassword}
          />
          <FormErrors errors={formError} />
          <Button
            type="submit"
            fontSize="sm"
            variant="brand"
            fontWeight="500"
            w="100%"
            h="50"
            mb="24px"
            isDisabled={submitting}
          >
            Đổi mật khẩu
          </Button>
        </Flex>
      </Flex>
    </DefaultAuth>
  );
}

export default ChangePassword;
