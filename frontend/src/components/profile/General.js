// Chakra imports
import {
  Box,
  SimpleGrid,
  Text,
  useColorModeValue,
  useDisclosure,
} from '@chakra-ui/react';
import { useQueryClient } from '@tanstack/react-query';
// Custom components
import Card from 'components/card/Card.js';
import React from 'react';
import { useToast } from '@chakra-ui/react';
import Information from 'components/profile/Information';
import ChangePassModal from './ChangePassModal';
import ActionButton from 'components/buttons/ActionButton';
import FormInput from 'components/fields/FormInput';
import FormErrors from 'components/errors/FormErrors';
import {
  changePassword,
  parsePasswordError,
  storeFreshSession,
  updateMe,
  validateNewPassword,
} from 'services/identityApi';
import { parseApiError } from 'services/apiErrors';
import { ME_QUERY_KEY } from 'hooks/useMe';
import { getStoredUser, setStoredUser } from 'services/session';
import { ROLE_LABELS } from 'constants/roles';

// Assets
export default function GeneralInformation({ user = {}, ...rest }) {
  const toast = useToast();
  const queryClient = useQueryClient();
  const [error, setError] = React.useState('');
  const [profileFieldErrors, setProfileFieldErrors] = React.useState({});
  const [profileErrors, setProfileErrors] = React.useState([]);
  const [passwordFieldErrors, setPasswordFieldErrors] = React.useState({});
  const [profileSubmitting, setProfileSubmitting] = React.useState(false);
  const [passwordSubmitting, setPasswordSubmitting] = React.useState(false);
  const [isEditing, setIsEditing] = React.useState(false);
  const [editForm, setEditForm] = React.useState({
    fullName: '',
    email: '',
    phone: '',
  });
  const { isOpen, onOpen, onClose } = useDisclosure();

  React.useEffect(() => {
    if (isEditing) {
      setEditForm({
        fullName: user.fullName || '',
        email: user.email || '',
        phone: user.phone || '',
      });
    }
  }, [isEditing, user.fullName, user.email, user.phone]);

  const handleEditChange = (e) => {
    const { name, value } = e.target;
    setEditForm((prev) => ({ ...prev, [name]: value }));
  };

  const handleSaveProfile = async () => {
    if (profileSubmitting) return;
    const fullName = editForm.fullName.trim();
    if (!fullName) {
      setProfileFieldErrors({ fullName: 'Họ tên là bắt buộc.' });
      setProfileErrors([]);
      return;
    }
    const payload = {
      fullName,
      email: editForm.email.trim() || null,
      phone: editForm.phone.trim() || null,
    };
    setProfileSubmitting(true);
    try {
      const updated = await updateMe(payload);
      const nextUser =
        updated &&
        typeof updated === 'object' &&
        Object.keys(updated).length > 0
          ? { ...user, ...updated }
          : { ...user, ...payload };
      queryClient.setQueryData(ME_QUERY_KEY, nextUser);
      setStoredUser(nextUser);
      setProfileFieldErrors({});
      setProfileErrors([]);
      setIsEditing(false);
      toast({
        title: 'Cập nhật hồ sơ thành công!',
        status: 'success',
        duration: 4000,
        isClosable: true,
      });
    } catch (err) {
      const parsed = parseApiError(err);
      setProfileFieldErrors(parsed.fieldErrors);
      // Field errors already render under their inputs; the summary line is
      // only for general (non-field) errors, so the message is not duplicated.
      setProfileErrors(
        Object.keys(parsed.fieldErrors).length > 0 ? [] : parsed.message,
      );
      console.error('Error updating profile:', err);
    } finally {
      setProfileSubmitting(false);
    }
  };

  const handleCancelEdit = () => {
    setIsEditing(false);
    setProfileFieldErrors({});
    setProfileErrors([]);
  };

  const handleSubmit = async (formData = {}) => {
    if (passwordSubmitting) return;
    const {
      currentPassword = '',
      newPassword = '',
      confirmNewPassword,
    } = formData;
    const clientErrors = {};
    if (!currentPassword)
      clientErrors.currentPassword = 'Mật khẩu hiện tại là bắt buộc.';
    if (!newPassword) {
      clientErrors.newPassword = 'Mật khẩu mới là bắt buộc.';
    } else {
      const pwError = validateNewPassword(newPassword);
      if (pwError) clientErrors.newPassword = pwError;
    }
    if (confirmNewPassword === undefined || confirmNewPassword === '') {
      clientErrors.confirmNewPassword = 'Vui lòng xác nhận mật khẩu mới.';
    } else if (confirmNewPassword !== newPassword) {
      clientErrors.confirmNewPassword = 'Mật khẩu không khớp.';
    }
    if (Object.keys(clientErrors).length > 0) {
      setPasswordFieldErrors(clientErrors);
      setError('');
      return;
    }
    setPasswordFieldErrors({});
    setPasswordSubmitting(true);
    try {
      const data = await changePassword({ currentPassword, newPassword });

      // PUT /me/password revokes tokens issued before the change, so store
      // the fresh token from the response BEFORE any further request.
      const fresh = storeFreshSession(data);
      if (fresh) {
        // storeFreshSession persisted fresh.user as-is; patch the stored
        // user explicitly so a stale mustChangePassword:true in the response
        // cannot trip AuthGuard's 60s stored-user check back to this screen.
        setStoredUser({ ...fresh.user, mustChangePassword: false });
        queryClient.setQueryData(ME_QUERY_KEY, (prev) =>
          prev
            ? { ...prev, ...fresh.user, mustChangePassword: false }
            : { ...fresh.user, mustChangePassword: false },
        );
      } else {
        // Legacy/empty body only (on a real backend the old token is already
        // revoked): no fresh token to store — refetch /me with the existing
        // token instead of crashing.
        const stored = getStoredUser();
        if (stored && stored.mustChangePassword) {
          setStoredUser({ ...stored, mustChangePassword: false });
        }
        queryClient.invalidateQueries({ queryKey: ME_QUERY_KEY });
      }

      onClose();
      setError('');

      toast({
        title: 'Đổi mật khẩu thành công!',
        status: 'success',
        duration: 4000,
        isClosable: true,
      });
    } catch (err) {
      const mapped = parsePasswordError(err);
      setPasswordFieldErrors(mapped.fieldErrors);
      setError(mapped.message || '');
      console.error('Error changing password:', err);
    } finally {
      setPasswordSubmitting(false);
    }
  };

  const textColorPrimary = useColorModeValue('secondaryGray.900', 'white');
  const cardShadow = useColorModeValue(
    '0px 18px 40px rgba(112, 144, 176, 0.12)',
    'unset',
  );
  return (
    <Card mb={{ base: '0px', '2xl': '20px' }} {...rest}>
      <Text
        color={textColorPrimary}
        fontWeight="bold"
        fontSize="2xl"
        mt="10px"
        mb="4px"
      >
        Thông tin của bạn
      </Text>
      {isEditing ? (
        <Box>
          <FormInput
            label="Họ tên"
            name="fullName"
            value={editForm.fullName}
            onChange={handleEditChange}
            errorText={profileFieldErrors.fullName}
          />
          <FormInput
            label="Email"
            name="email"
            type="email"
            value={editForm.email}
            onChange={handleEditChange}
            errorText={profileFieldErrors.email}
          />
          <FormInput
            label="Số điện thoại"
            name="phone"
            value={editForm.phone}
            onChange={handleEditChange}
            errorText={profileFieldErrors.phone}
          />
          <FormErrors errors={profileErrors} />
          <SimpleGrid columns="2" gap="20px">
            <ActionButton
              isDisabled={profileSubmitting}
              onClick={handleSaveProfile}
            >
              Lưu
            </ActionButton>
            <ActionButton variant="whiteBrand" onClick={handleCancelEdit}>
              Hủy
            </ActionButton>
          </SimpleGrid>
        </Box>
      ) : (
        <SimpleGrid columns="2" gap="20px">
          <Information
            boxShadow={cardShadow}
            title="Họ tên"
            value={user.fullName}
          />
          <Information
            boxShadow={cardShadow}
            title="Email"
            value={user.email}
          />
          <Information
            boxShadow={cardShadow}
            title="Số điện thoại"
            value={user.phone}
          />
          <Information
            boxShadow={cardShadow}
            title="Tên đăng nhập"
            value={user.username}
          />
          <Information
            boxShadow={cardShadow}
            title="Vai trò"
            value={ROLE_LABELS[user.role] ?? user.role}
          />
          <Box></Box>
          <ActionButton onClick={() => setIsEditing(true)}>
            Sửa hồ sơ
          </ActionButton>
          <ActionButton onClick={onOpen}>Đổi mật khẩu</ActionButton>
        </SimpleGrid>
      )}
      <ChangePassModal
        isOpen={isOpen}
        onClose={onClose}
        onSubmit={handleSubmit}
        error={error}
        fieldErrors={passwordFieldErrors}
        isSubmitting={passwordSubmitting}
      />
    </Card>
  );
}
