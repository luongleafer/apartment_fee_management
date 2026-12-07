import { Flex, Box, useColorModeValue } from '@chakra-ui/react';
import { useState, useEffect } from 'react';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from 'components/modals/BaseModal';
import FormErrors from 'components/errors/FormErrors';

const emptyForm = (mode) => ({
  ...(mode !== 'non' ? { apartmentNumber: '' } : {}),
  ...(mode !== 'non' ? { billType: 'FIXED_COST' } : {}),
  ...(mode !== 'non' ? { description: '' } : {}),
  ...(mode !== 'non' ? { amount: '' } : {}),
  ...(mode !== 'non' ? { dueDate: '' } : {}),
});

const BillModal = ({ isOpen, onClose, mode, userData, onSubmit, error }) => {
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
        mode === 'create' ? 'Create Bill' : mode === 'edit' ? 'Edit Bill' : 'Bill Details'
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
          {mode !== 'non' && (
            <FormInput
              label="Apartment Number"
              labelColor={textColor}
              showRequired
              isRequired
              type="text"
              name="apartmentNumber"
              value={formData.apartmentNumber}
              onChange={handleChange}
              isReadOnly={mode === 'view'}
            />
          )}

          {mode !== 'view' ? (
            <FormSelect
              label="Bill Type"
              labelColor={textColor}
              showRequired
              isRequired
              name="billType"
              value={formData.billType}
              onChange={handleChange}
              isReadOnly={mode === 'view'}
            >
              <option value="FIXED_COST">FIXED_COST</option>
              <option value="SERVICE_COST">SERVICE_COST</option>
            </FormSelect>
          ) : (
            <FormInput
              label="Bill Type"
              labelColor={textColor}
              showRequired
              isRequired
              name="billType"
              value={formData.billType}
              onChange={handleChange}
              isReadOnly={mode === 'view'}
            />
          )}

          {mode !== 'non' && (
            <FormInput
              label="Due Date (YYYY-MM-DD)"
              labelColor={textColor}
              showRequired
              isRequired
              name="dueDate"
              value={formData.dueDate}
              onChange={handleChange}
              isReadOnly={mode === 'view'}
            />
          )}
        </Box>

        <Box flex="1">
          <FormInput
            label="Description"
            labelColor={textColor}
            showRequired
            isRequired
            name="description"
            value={formData.description}
            onChange={handleChange}
            isReadOnly={mode === 'view'}
          />

          <FormInput
            label="Amount (VND)"
            labelColor={textColor}
            showRequired
            isRequired
            name="amount"
            value={formData.amount}
            onChange={handleChange}
            isReadOnly={mode === 'view'}
          />

          <FormErrors errors={error} />
        </Box>
      </Flex>
    </BaseModal>
  );
};

export default BillModal;
