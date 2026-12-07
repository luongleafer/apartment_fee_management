import { Flex, Box, useColorModeValue } from '@chakra-ui/react';
import { useState, useEffect } from 'react';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from 'components/modals/BaseModal';
import FormErrors from 'components/errors/FormErrors';

const emptyForm = (mode) => ({
  ...(mode !== 'view' ? { apartmentNumber: '' } : {}),
  ...(mode !== 'view' ? { roomNumber: '' } : {}),
  ...(mode !== 'view' ? { floor: '' } : {}),
  ...(mode !== 'view' ? { area: '' } : {}),
  ...(mode !== 'view' ? { type: '' } : {}),
  ...(mode !== 'view' ? { status: '' } : {}),
  ...(mode === 'view' ? { residents: '' } : {}),
});

const AppartmentModal = ({ isOpen, onClose, mode, userData, onSubmit, error }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = useState(emptyForm(mode));

  useEffect(() => {
    if (mode === 'edit' || mode === 'view') {
      setFormData(userData);
    } else {
      setFormData(emptyForm(mode));
    }
  }, [mode, userData]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
  };

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title={
        mode === 'create'
          ? 'Create Apartment'
          : mode === 'edit'
            ? 'Edit Apartment'
            : 'Apartment Details'
      }
      footer={
        <>
          {mode !== 'view' && (
            <ActionButton onClick={() => onSubmit(formData)}>Save</ActionButton>
          )}
          <ActionButton variant="whiteBrand" onClick={onClose}>
            Close
          </ActionButton>
        </>
      }
    >
      <Flex direction="row" w="100%" gap="20px">
        <Box flex="1">
          {mode !== 'view' && (
            <>
              <FormInput
                label="Apartment Number"
                labelColor={textColor}
                showRequired
                isRequired
                type="text"
                name="apartmentNumber"
                value={formData.apartmentNumber}
                onChange={handleChange}
                isReadOnly={mode === 'edit'}
              />
              <FormInput
                label="Room Number"
                labelColor={textColor}
                showRequired
                isRequired
                name="roomNumber"
                value={formData.roomNumber}
                onChange={handleChange}
              />
            </>
          )}

          {mode !== 'view' ? (
            <FormSelect
              label="Type"
              labelColor={textColor}
              showRequired
              isRequired
              name="type"
              value={formData.type}
              onChange={handleChange}
              placeholder="Select type"
            >
              <option value="PENHOUSE">PENHOUSE</option>
              <option value="STANDARD">STANDARD</option>
              <option value="KIOT">KIOT</option>
            </FormSelect>
          ) : (
            <FormInput
              label="Type"
              labelColor={textColor}
              name="type"
              value={formData.type}
              isReadOnly={true}
            />
          )}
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
            isReadOnly={mode === 'view'}
          />

          <FormInput
            label="Area (m²)"
            labelColor={textColor}
            showRequired
            isRequired
            name="area"
            value={formData.area}
            onChange={handleChange}
            isReadOnly={mode === 'view'}
          />

          {mode !== 'view' ? (
            <FormSelect
              label="Status"
              labelColor={textColor}
              showRequired
              isRequired
              name="status"
              value={formData.status}
              onChange={handleChange}
              placeholder="Select status"
            >
              <option value="OCCUPIED">OCCUPIED</option>
              <option value="RENT">RENT</option>
              <option value="VACANT">VACANT</option>
            </FormSelect>
          ) : (
            <FormInput
              label="Status"
              labelColor={textColor}
              name="status"
              value={formData.status}
              isReadOnly={true}
            />
          )}

          <FormErrors errors={error} />
        </Box>
      </Flex>
    </BaseModal>
  );
};

export default AppartmentModal;
