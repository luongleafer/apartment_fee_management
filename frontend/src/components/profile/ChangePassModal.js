import { Box, useColorModeValue } from '@chakra-ui/react';
import { useEffect, useState } from 'react';
import FormInput from 'components/fields/FormInput';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from 'components/modals/BaseModal';
import FormErrors from 'components/errors/FormErrors';

const emptyForm = { currentPassword: '', newPassword: '', confirmNewPassword: '' };

const ChangePassModal = ({ isOpen, onClose, onSubmit, error, fieldErrors = {}, isSubmitting = false }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = useState(emptyForm);

  // Reset only when the modal closes (e.g. after a successful submit), so a
  // failed submit keeps the typed input for correction.
  useEffect(() => {
    if (!isOpen) setFormData(emptyForm);
  }, [isOpen]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
  };

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      size="xl"
      title="Change your password"
      footer={
        <>
          <ActionButton isDisabled={isSubmitting} onClick={() => onSubmit(formData)}>Save</ActionButton>
          <ActionButton variant="whiteBrand" onClick={onClose}>
            Close
          </ActionButton>
        </>
      }
    >
      <Box flex="1">
        <FormInput
          label="Current Password"
          labelColor={textColor}
          showRequired
          type="password"
          name="currentPassword"
          value={formData.currentPassword}
          onChange={handleChange}
          errorText={fieldErrors.currentPassword}
        />
        <FormInput
          label="New Password"
          labelColor={textColor}
          showRequired
          type="password"
          name="newPassword"
          value={formData.newPassword}
          onChange={handleChange}
          errorText={fieldErrors.newPassword}
        />
        <FormInput
          label="Confirm New Password"
          labelColor={textColor}
          showRequired
          type="password"
          name="confirmNewPassword"
          value={formData.confirmNewPassword}
          onChange={handleChange}
          errorText={fieldErrors.confirmNewPassword}
        />
        <FormErrors errors={error} />
      </Box>
    </BaseModal>
  );
};

export default ChangePassModal;
