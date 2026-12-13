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
      title="Chi tiết căn hộ của bạn"
      footer={
        <ActionButton variant="whiteBrand" onClick={onClose}>
          Đóng
        </ActionButton>
      }
    >
      <Flex direction="row" w="100%" gap="20px">
        <Box flex="1">
          <FormInput
            label="Số căn hộ"
            labelColor={textColor}
            showRequired
            type="text"
            name="apartmentNumber"
            value={formData.apartmentNumber}
            onChange={handleChange}
            isReadOnly={true}
          />

          <FormInput
            label="Số phòng"
            labelColor={textColor}
            showRequired
            name="roomNumber"
            value={formData.roomNumber}
            onChange={handleChange}
            isReadOnly={true}
          />
        </Box>

        <Box flex="1">
          <FormInput
            label="Tầng"
            labelColor={textColor}
            showRequired
            name="floor"
            value={formData.floor}
            onChange={handleChange}
            isReadOnly={true}
          />

          <FormInput
            label="Diện tích (m²)"
            labelColor={textColor}
            showRequired
            name="area"
            value={formData.area}
            onChange={handleChange}
            isReadOnly={true}
          />

          <FormInput
            label="Ngày tạo"
            labelColor={textColor}
            showRequired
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
