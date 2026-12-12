import { Box, Flex, Text, useClipboard, useColorModeValue } from '@chakra-ui/react';
import * as React from 'react';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from 'components/modals/BaseModal';
import FormErrors from 'components/errors/FormErrors';
import { ROLE_VALUES } from 'constants/roles';
import { formatDateTime, formatEnumLabel } from 'utils/formatters';

const emptyCreate = {
  username: '',
  fullName: '',
  email: '',
  phone: '',
  role: 'STAFF',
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
            Done
          </ActionButton>
        </Flex>
      </Flex>
    );
  }
  return (
    <Flex direction="column" gap="12px">
      <Text fontSize="sm">
        Save this temporary password now — it is shown only once and cannot be
        viewed again. If lost, reset the password again.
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
          {copied || hasCopied ? 'Copied' : 'Copy'}
        </ActionButton>
        <ActionButton type="button" onClick={onDone}>
          Done
        </ActionButton>
      </Flex>
    </Flex>
  );
}

/**
 * Create / edit-profile / view account form.
 * - create submits exactly {username,fullName,email,phone,role}
 * - edit submits exactly {fullName,email,phone} (built by the parent)
 * Email is optional (nullable UNIQUE in identity.md): empty sends null
 * (converted by the parent submit handler); format is checked only when
 * a non-empty value is entered.
 * `onSubmit(formData)` resolves to an error object {fieldErrors,message}
 * to keep the modal open, a created account (carrying a one-time
 * temporaryPassword to reveal), or — for create, a non-error result
 * without a temporaryPassword — a notice view instead of closing silently.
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

  React.useEffect(() => {
    if (!isOpen) {
      setRevealedPassword(null);
      setShowMissingNotice(false);
      return;
    }
    setFieldErrors({});
    setSummary(null);
    setIsSubmitting(false);
    setRevealedPassword(null);
    setShowMissingNotice(false);
    if (mode === 'create') {
      setFormData(emptyCreate);
    } else {
      setFormData({
        username: userData?.username || '',
        fullName: userData?.fullName || '',
        email: userData?.email || '',
        phone: userData?.phone || '',
        role: userData?.role || 'STAFF',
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
      if (!formData.username.trim()) errors.username = 'Username is required.';
    }
    if (!formData.fullName.trim()) errors.fullName = 'Full name is required.';
    // Email is optional (nullable); only validate format when non-empty.
    if (formData.email.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formData.email.trim())) {
      errors.email = 'Email format is invalid.';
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
      const result = await onSubmit(formData);
      if (mode === 'create' && result?.temporaryPassword) {
        setRevealedPassword(result.temporaryPassword);
      } else if (isFormError(result)) {
        setFieldErrors(result.fieldErrors || {});
        setSummary(result.message || null);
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
    mode === 'create' ? 'Create Account' : mode === 'edit' ? 'Edit Account' : 'Account Details';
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
          missingNotice="The account was created, but the server did not return a temporary password. Reset the password for this account to get a new one."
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
              Save
            </ActionButton>
          )}
          <ActionButton variant="whiteBrand" onClick={onClose} ml={3}>
            Close
          </ActionButton>
        </>
      }
    >
      <Flex direction="column" gap="4px">
        {summary && <FormErrors errors={summary} />}
        {mode === 'create' && (
          <FormInput
            label="Username"
            labelColor={textColor}
            showRequired
            name="username"
            value={formData.username}
            onChange={handleChange}
            errorText={fieldErrors.username}
          />
        )}
        {(mode === 'edit' || mode === 'view') && (
          <FormInput
            label="Username"
            labelColor={textColor}
            name="username"
            value={formData.username}
            isReadOnly
          />
        )}
        <FormInput
          label="Full Name"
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
          label="Phone"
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
            label="Role"
            labelColor={textColor}
            showRequired
            name="role"
            value={formData.role}
            onChange={handleChange}
            errorText={fieldErrors.role}
          >
            {ROLE_VALUES.map((role) => (
              <option key={role} value={role}>
                {role}
              </option>
            ))}
          </FormSelect>
        )}
        {readOnly && (
          <Box>
            <Text fontSize="sm">Role: {formatEnumLabel(userData?.role)}</Text>
            <Text fontSize="sm">Status: {formatEnumLabel(userData?.status)}</Text>
            <Text fontSize="sm">
              Last Login: {userData?.lastLoginAt ? formatDateTime(userData.lastLoginAt) : ''}
            </Text>
            <Text fontSize="sm">
              Created At: {userData?.createdAt ? formatDateTime(userData.createdAt) : ''}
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
      title="Change Role"
      size="md"
      formProps={{ onSubmit: handleSubmit }}
      footer={
        <>
          <ActionButton type="submit" isLoading={isSubmitting} isDisabled={isSubmitting}>
            Save
          </ActionButton>
          <ActionButton variant="whiteBrand" onClick={onClose} ml={3}>
            Close
          </ActionButton>
        </>
      }
    >
      {summary && <FormErrors errors={summary} />}
      <FormSelect
        label="Role"
        labelColor={textColor}
        showRequired
        name="role"
        value={role}
        onChange={(e) => setRole(e.target.value)}
        errorText={fieldErrors.role}
      >
        {ROLE_VALUES.map((value) => (
          <option key={value} value={value}>
            {value}
          </option>
        ))}
      </FormSelect>
    </BaseModal>
  );
}

export function ResetPasswordModal({ isOpen, onClose, userData, onSubmit }) {
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);
  const [revealedPassword, setRevealedPassword] = React.useState(null);
  const [showMissingNotice, setShowMissingNotice] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) {
      setRevealedPassword(null);
      setShowMissingNotice(false);
      return;
    }
    setFieldErrors({});
    setSummary(null);
    setRevealedPassword(null);
    setShowMissingNotice(false);
  }, [isOpen, userData]);

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
    setIsSubmitting(true);
    try {
      const result = await onSubmit({});
      if (result?.temporaryPassword) {
        setRevealedPassword(result.temporaryPassword);
      } else if (isFormError(result)) {
        setFieldErrors(result.fieldErrors || {});
        setSummary(result.message || null);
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
      <BaseModal isOpen={isOpen} onClose={onClose} title="Reset Password" size="md">
        <TemporaryPasswordReveal
          temporaryPassword={revealedPassword}
          missingNotice="The password was reset, but the server did not return a temporary password. Reset the password again to get a new one."
          onDone={handleRevealDone}
        />
      </BaseModal>
    );
  }

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title="Reset Password"
      size="md"
      formProps={{ onSubmit: handleSubmit }}
      footer={
        <>
          <ActionButton type="submit" isLoading={isSubmitting} isDisabled={isSubmitting}>
            Reset password
          </ActionButton>
          <ActionButton variant="whiteBrand" onClick={onClose} ml={3}>
            Close
          </ActionButton>
        </>
      }
    >
      <Text fontSize="sm" mb="12px">
        The server will generate a one-time temporary password for this
        account. The account must change it at next login
        (mustChangePassword), and existing sessions and tokens are revoked.
      </Text>
      {summary && <FormErrors errors={summary} />}
      {Object.keys(fieldErrors).length > 0 && (
        <FormErrors errors={fieldErrors} />
      )}
    </BaseModal>
  );
}

export default UserModal;
