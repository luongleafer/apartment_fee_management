import {
  Box,
  Checkbox,
  Flex,
  Text,
  useClipboard,
  useColorModeValue,
} from '@chakra-ui/react';
import * as React from 'react';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from 'components/modals/BaseModal';
import FormErrors from 'components/errors/FormErrors';
import { validateNewPassword } from 'services/identityApi';
import { ROLE_VALUES } from 'constants/roles';
import { formatDateTime, formatEnumLabel } from 'utils/formatters';

const emptyCreate = {
  username: '',
  fullName: '',
  email: '',
  phone: '',
  role: 'STAFF',
  temporaryPassword: '',
};

function isFormError(result) {
  return (
    result &&
    typeof result === 'object' &&
    ('fieldErrors' in result || 'message' in result)
  );
}

function TemporaryPasswordReveal({ temporaryPassword, missingNotice, onDone }) {
  const { hasCopied, onCopy } = useClipboard(temporaryPassword || '');
  const [copied, setCopied] = React.useState(false);
  const boxBg = useColorModeValue('gray.50', 'gray.700');

  React.useEffect(() => {
    if (!copied) return undefined;
    const timer = window.setTimeout(() => setCopied(false), 1500);
    return () => window.clearTimeout(timer);
  }, [copied]);

  const handleCopy = async () => {
    if (navigator.clipboard?.writeText) {
      try {
        await navigator.clipboard.writeText(temporaryPassword);
        setCopied(true);
        return;
      } catch {
        onCopy();
        return;
      }
    }
    onCopy();
  };
  if (!temporaryPassword) {
    return (
      <Flex direction="column" gap="12px">
        <Text fontSize="sm">{missingNotice}</Text>
        <Flex gap="8px" flexWrap="wrap">
          <ActionButton type="button" onClick={onDone}>
            Xong
          </ActionButton>
        </Flex>
      </Flex>
    );
  }
  return (
    <Flex direction="column" gap="12px">
      <Text fontSize="sm">
        Hãy lưu mật khẩu tạm thời này ngay — mật khẩu chỉ hiển thị một lần và không thể xem lại. Nếu bị mất, hãy đặt lại mật khẩu.
      </Text>
      <Box
        borderWidth="1px"
        borderRadius="8px"
        px="12px"
        py="8px"
        bg={boxBg}
      >
        <Text fontSize="md" fontWeight="700" userSelect="all">
          {temporaryPassword}
        </Text>
      </Box>
      <Flex gap="8px" flexWrap="wrap">
        <ActionButton type="button" variant="whiteBrand" onClick={handleCopy}>
          {copied || hasCopied ? 'Đã sao chép' : 'Sao chép'}
        </ActionButton>
        <ActionButton type="button" onClick={onDone}>
          Xong
        </ActionButton>
      </Flex>
    </Flex>
  );
}

/**
 * Create / edit-profile / view account form.
 * - create submits {username,fullName,email,phone,role}, plus
 *   temporaryPassword only when "Generate random password" is unchecked
 *   and an admin-entered password passes validateNewPassword
 * - edit submits exactly {fullName,email,phone} (built by the parent)
 * Email is optional (nullable UNIQUE in identity.md): empty sends null
 * (converted by the parent submit handler); format is checked only when
 * a non-empty value is entered.
 * Result branching (create): {fieldErrors,message} -> form errors, stay
 * open; temporaryPassword non-empty string -> one-time reveal; key present
 * with null (admin-entered password) -> success close; any other non-error
 * result without the key -> missing-password notice (contract drift).
 * Edit success (null/true) still closes.
 */
const UserModal = ({ isOpen, onClose, mode, userData, onSubmit }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = React.useState(emptyCreate);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);
  const [revealedPassword, setRevealedPassword] = React.useState(null);
  const [showMissingNotice, setShowMissingNotice] = React.useState(false);
  const [generateRandom, setGenerateRandom] = React.useState(true);

  React.useEffect(() => {
    if (!isOpen) {
      setRevealedPassword(null);
      setShowMissingNotice(false);
      setGenerateRandom(true);
      return;
    }
    setFieldErrors({});
    setSummary(null);
    setIsSubmitting(false);
    setRevealedPassword(null);
    setShowMissingNotice(false);
    setGenerateRandom(true);
    if (mode === 'create') {
      setFormData(emptyCreate);
    } else {
      setFormData({
        username: userData?.username || '',
        fullName: userData?.fullName || '',
        email: userData?.email || '',
        phone: userData?.phone || '',
        role: userData?.role || 'STAFF',
        temporaryPassword: '',
        status: userData?.status || '',
        lastLoginAt: userData?.lastLoginAt || '',
        createdAt: userData?.createdAt || '',
      });
    }
  }, [isOpen, mode, userData]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const validate = () => {
    const errors = {};
    if (mode === 'create') {
      if (!formData.username.trim()) errors.username = 'Tên đăng nhập là bắt buộc.';
      if (!generateRandom) {
        const pwError = validateNewPassword(formData.temporaryPassword);
        if (pwError) errors.temporaryPassword = pwError;
      }
    }
    if (!formData.fullName.trim()) errors.fullName = 'Họ và tên là bắt buộc.';
    // Email is optional (nullable); only validate format when non-empty.
    if (formData.email.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formData.email.trim())) {
      errors.email = 'Định dạng email không hợp lệ.';
    }
    return errors;
  };

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
    const errors = validate();
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }
    setIsSubmitting(true);
    try {
      const payload =
        mode === 'create' && generateRandom
          ? (({ temporaryPassword, ...rest }) => rest)(formData)
          : formData;
      const result = await onSubmit(payload);
      if (isFormError(result)) {
        setFieldErrors(result.fieldErrors || {});
        setSummary(result.message || null);
      } else if (
        mode === 'create' &&
        typeof result?.temporaryPassword === 'string' &&
        result.temporaryPassword !== ''
      ) {
        setRevealedPassword(result.temporaryPassword);
      } else if (
        mode === 'create' &&
        result &&
        typeof result === 'object' &&
        'temporaryPassword' in result &&
        result.temporaryPassword === null
      ) {
        onClose();
      } else if (mode === 'create') {
        setShowMissingNotice(true);
      } else {
        onClose();
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const title =
    mode === 'create' ? 'Tạo tài khoản' : mode === 'edit' ? 'Sửa tài khoản' : 'Chi tiết tài khoản';
  const readOnly = mode === 'view';

  const handleRevealDone = () => {
    setRevealedPassword(null);
    setShowMissingNotice(false);
    onClose();
  };

  if (revealedPassword || showMissingNotice) {
    return (
      <BaseModal isOpen={isOpen} onClose={onClose} title={title} size="md">
        <TemporaryPasswordReveal
          temporaryPassword={revealedPassword}
          missingNotice="Tài khoản đã được tạo, nhưng máy chủ không trả về mật khẩu tạm thời. Hãy đặt lại mật khẩu cho tài khoản này để nhận mật khẩu mới."
          onDone={handleRevealDone}
        />
      </BaseModal>
    );
  }

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title={title}
      size="3xl"
      formProps={{ onSubmit: handleSubmit }}
      footer={
        <>
          {!readOnly && (
            <ActionButton type="submit" isLoading={isSubmitting} isDisabled={isSubmitting}>
              Lưu
            </ActionButton>
          )}
          <ActionButton variant="whiteBrand" onClick={onClose} ml={3}>
            Đóng
          </ActionButton>
        </>
      }
    >
      <Flex direction="column" gap="4px">
        {summary && <FormErrors errors={summary} />}
        {mode === 'create' && (
          <>
            <FormInput
              label="Tên đăng nhập"
              labelColor={textColor}
              showRequired
              name="username"
              value={formData.username}
              onChange={handleChange}
              errorText={fieldErrors.username}
            />
            <Checkbox
              isChecked={generateRandom}
              onChange={(e) => {
                const checked = e.target.checked;
                setGenerateRandom(checked);
                setFieldErrors((prev) => ({
                  ...prev,
                  temporaryPassword: undefined,
                }));
                if (checked) {
                  setFormData((prev) => ({ ...prev, temporaryPassword: '' }));
                }
              }}
              mb="12px"
            >
              Tạo mật khẩu ngẫu nhiên
            </Checkbox>
            <FormInput
              label="Mật khẩu tạm thời"
              labelColor={textColor}
              showRequired={!generateRandom}
              type="password"
              name="temporaryPassword"
              value={formData.temporaryPassword}
              onChange={handleChange}
              isDisabled={generateRandom}
              errorText={fieldErrors.temporaryPassword}
            />
          </>
        )}
        {(mode === 'edit' || mode === 'view') && (
          <FormInput
            label="Tên đăng nhập"
            labelColor={textColor}
            name="username"
            value={formData.username}
            isReadOnly
          />
        )}
        <FormInput
          label="Họ và tên"
          labelColor={textColor}
          showRequired={!readOnly}
          name="fullName"
          value={formData.fullName}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.fullName}
        />
        <FormInput
          label="Email"
          labelColor={textColor}
          type="email"
          name="email"
          value={formData.email}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.email}
        />
        <FormInput
          label="Số điện thoại"
          labelColor={textColor}
          type="tel"
          name="phone"
          value={formData.phone || ''}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.phone}
        />
        {mode === 'create' && (
          <FormSelect
            label="Vai trò"
            labelColor={textColor}
            showRequired
            name="role"
            value={formData.role}
            onChange={handleChange}
            errorText={fieldErrors.role}
          >
            {ROLE_VALUES.map((role) => (
              <option key={role} value={role}>
                {formatEnumLabel(role)}
              </option>
            ))}
          </FormSelect>
        )}
        {readOnly && (
          <Box>
            <Text fontSize="sm">Vai trò: {formatEnumLabel(userData?.role)}</Text>
            <Text fontSize="sm">Trạng thái: {formatEnumLabel(userData?.status)}</Text>
            <Text fontSize="sm">
              Đăng nhập cuối: {userData?.lastLoginAt ? formatDateTime(userData.lastLoginAt) : ''}
            </Text>
            <Text fontSize="sm">
              Ngày tạo: {userData?.createdAt ? formatDateTime(userData.createdAt) : ''}
            </Text>
          </Box>
        )}
      </Flex>
    </BaseModal>
  );
};

export function ChangeRoleModal({ isOpen, onClose, userData, onSubmit }) {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [role, setRole] = React.useState('STAFF');
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) return;
    setRole(userData?.role || 'STAFF');
    setFieldErrors({});
    setSummary(null);
  }, [isOpen, userData]);

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
    setIsSubmitting(true);
    try {
      const result = await onSubmit({ role });
      if (result && typeof result === 'object') {
        setFieldErrors(result.fieldErrors || {});
        setSummary(result.message || null);
      } else {
        onClose();
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title="Đổi vai trò"
      size="md"
      formProps={{ onSubmit: handleSubmit }}
      footer={
        <>
          <ActionButton type="submit" isLoading={isSubmitting} isDisabled={isSubmitting}>
            Lưu
          </ActionButton>
          <ActionButton variant="whiteBrand" onClick={onClose} ml={3}>
            Đóng
          </ActionButton>
        </>
      }
    >
      {summary && <FormErrors errors={summary} />}
      <FormSelect
        label="Vai trò"
        labelColor={textColor}
        showRequired
        name="role"
        value={role}
        onChange={(e) => setRole(e.target.value)}
        errorText={fieldErrors.role}
      >
        {ROLE_VALUES.map((value) => (
          <option key={value} value={value}>
            {formatEnumLabel(value)}
          </option>
        ))}
      </FormSelect>
    </BaseModal>
  );
}

export function ResetPasswordModal({ isOpen, onClose, userData, onSubmit }) {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [temporaryPassword, setTemporaryPassword] = React.useState('');
  const [generateRandom, setGenerateRandom] = React.useState(true);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);
  const [revealedPassword, setRevealedPassword] = React.useState(null);
  const [showMissingNotice, setShowMissingNotice] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) {
      setRevealedPassword(null);
      setShowMissingNotice(false);
      setGenerateRandom(true);
      setTemporaryPassword('');
      return;
    }
    setFieldErrors({});
    setSummary(null);
    setRevealedPassword(null);
    setShowMissingNotice(false);
    setGenerateRandom(true);
    setTemporaryPassword('');
  }, [isOpen, userData]);

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
    if (!generateRandom) {
      const pwError = validateNewPassword(temporaryPassword);
      if (pwError) {
        setFieldErrors({ temporaryPassword: pwError });
        return;
      }
    }
    setIsSubmitting(true);
    try {
      const result = await onSubmit(
        generateRandom ? {} : { temporaryPassword },
      );
      if (isFormError(result)) {
        setFieldErrors(result.fieldErrors || {});
        setSummary(result.message || null);
      } else if (
        typeof result?.temporaryPassword === 'string' &&
        result.temporaryPassword !== ''
      ) {
        setRevealedPassword(result.temporaryPassword);
      } else if (
        result &&
        typeof result === 'object' &&
        'temporaryPassword' in result &&
        result.temporaryPassword === null
      ) {
        onClose();
      } else {
        setShowMissingNotice(true);
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleRevealDone = () => {
    setRevealedPassword(null);
    setShowMissingNotice(false);
    onClose();
  };

  if (revealedPassword || showMissingNotice) {
    return (
      <BaseModal isOpen={isOpen} onClose={onClose} title="Đặt lại mật khẩu" size="md">
        <TemporaryPasswordReveal
          temporaryPassword={revealedPassword}
          missingNotice="Mật khẩu đã được đặt lại, nhưng máy chủ không trả về mật khẩu tạm thời. Hãy đặt lại mật khẩu để nhận mật khẩu mới."
          onDone={handleRevealDone}
        />
      </BaseModal>
    );
  }

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title="Đặt lại mật khẩu"
      size="md"
      formProps={{ onSubmit: handleSubmit }}
      footer={
        <>
          <ActionButton type="submit" isLoading={isSubmitting} isDisabled={isSubmitting}>
            Đặt lại mật khẩu
          </ActionButton>
          <ActionButton variant="whiteBrand" onClick={onClose} ml={3}>
            Đóng
          </ActionButton>
        </>
      }
    >
      <Text fontSize="sm" mb="12px">
        Mặc định máy chủ sẽ tạo mật khẩu tạm thời dùng một lần cho tài khoản này, hoặc bạn có thể tự nhập mật khẩu. Tài khoản phải đổi mật khẩu ở lần đăng nhập tiếp theo (mustChangePassword), đồng thời các phiên đăng nhập và token hiện có sẽ bị thu hồi.
      </Text>
      {summary && <FormErrors errors={summary} />}
      <Checkbox
        isChecked={generateRandom}
        onChange={(e) => {
          const checked = e.target.checked;
          setGenerateRandom(checked);
          setFieldErrors((prev) => ({
            ...prev,
            temporaryPassword: undefined,
          }));
          if (checked) {
            setTemporaryPassword('');
          }
        }}
        mb="12px"
      >
        Tạo mật khẩu ngẫu nhiên
      </Checkbox>
      <FormInput
        label="Mật khẩu tạm thời"
        labelColor={textColor}
        showRequired={!generateRandom}
        type="password"
        name="temporaryPassword"
        value={temporaryPassword}
        onChange={(e) => {
          setTemporaryPassword(e.target.value);
          setFieldErrors((prev) => ({
            ...prev,
            temporaryPassword: undefined,
          }));
        }}
        isDisabled={generateRandom}
        errorText={fieldErrors.temporaryPassword}
      />
      {Object.keys(fieldErrors).length > 0 &&
        !fieldErrors.temporaryPassword && (
          <FormErrors errors={fieldErrors} />
        )}
    </BaseModal>
  );
}

export default UserModal;
