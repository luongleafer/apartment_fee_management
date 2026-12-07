import { Box, useColorModeValue } from '@chakra-ui/react';
import { useState } from 'react';
import FormInput from 'components/fields/FormInput';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from 'components/modals/BaseModal';
import FormErrors from 'components/errors/FormErrors';

const emptyForm = { oldPassword: '', newPassword: '' };

const ChangePassModal = ({ isOpen, onClose, onSubmit, error }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = useState(emptyForm);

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
          <ActionButton onClick={() => onSubmit(formData)}>Save</ActionButton>
          <ActionButton variant="whiteBrand" onClick={onClose}>
            Close
          </ActionButton>
        </>
      }
    >
      <Box flex="1">
        <FormInput
          label="Old Password"
          labelColor={textColor}
          showRequired
          isRequired
          type="password"
          name="oldPassword"
          value={formData.oldPassword}
          onChange={handleChange}
        />
        <FormInput
          label="New Password"
          labelColor={textColor}
          showRequired
          isRequired
          type="password"
          name="newPassword"
          value={formData.newPassword}
          onChange={handleChange}
        />
        <FormErrors errors={error} />
      </Box>
    </BaseModal>
  );
};

export default ChangePassModal;
