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
      title="Đổi mật khẩu"
      footer={
        <>
          <ActionButton isDisabled={isSubmitting} onClick={() => onSubmit(formData)}>Lưu</ActionButton>
          <ActionButton variant="whiteBrand" onClick={onClose}>
            Đóng
          </ActionButton>
        </>
      }
    >
      <Box flex="1">
        <FormInput
          label="Mật khẩu hiện tại"
          labelColor={textColor}
          showRequired
          type="password"
          name="currentPassword"
          value={formData.currentPassword}
          onChange={handleChange}
          errorText={fieldErrors.currentPassword}
        />
        <FormInput
          label="Mật khẩu mới"
          labelColor={textColor}
          showRequired
          type="password"
          name="newPassword"
          value={formData.newPassword}
          onChange={handleChange}
          errorText={fieldErrors.newPassword}
        />
        <FormInput
          label="Xác nhận mật khẩu mới"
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
