import { Flex, Box, useColorModeValue } from '@chakra-ui/react';
import { useState, useEffect } from 'react';
import FormInput from 'components/fields/FormInput';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from 'components/modals/BaseModal';

const AppartmentModal = ({ isOpen, onClose, userData }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = useState({
    apartmentNumber: '',
    roomNumber: '',
    floor: '',
    area: '',
    dateCreated: '',
  });

  useEffect(() => {
    setFormData(userData);
  }, [userData]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
  };

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title="Your Apartment Detail"
      footer={
        <ActionButton variant="whiteBrand" onClick={onClose}>
          Close
        </ActionButton>
      }
    >
      <Flex direction="row" w="100%" gap="20px">
        <Box flex="1">
          <FormInput
            label="Apartment Number"
            labelColor={textColor}
            showRequired
            isRequired
            type="text"
            name="apartmentNumber"
            value={formData.apartmentNumber}
            onChange={handleChange}
            isReadOnly={true}
          />

          <FormInput
            label="Room Number"
            labelColor={textColor}
            showRequired
            isRequired
            name="roomNumber"
            value={formData.roomNumber}
            onChange={handleChange}
            isReadOnly={true}
          />
        </Box>

        <Box flex="1">
          <FormInput
            label="Floor"
            labelColor={textColor}
            showRequired
            isRequired
            name="floor"
            value={formData.floor}
            onChange={handleChange}
            isReadOnly={true}
          />

          <FormInput
            label="Area (m²)"
            labelColor={textColor}
            showRequired
            isRequired
            name="area"
            value={formData.area}
            onChange={handleChange}
            isReadOnly={true}
          />

          <FormInput
            label="Date Created"
            labelColor={textColor}
            showRequired
            isRequired
            name="dateCreated"
            value={formData.dateCreated}
            onChange={handleChange}
            isReadOnly={true}
          />
        </Box>
      </Flex>
    </BaseModal>
  );
};

export default AppartmentModal;
