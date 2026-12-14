import { Flex, Box, useColorModeValue } from '@chakra-ui/react';
import { useState, useEffect } from 'react';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from 'components/modals/BaseModal';
import FormErrors from 'components/errors/FormErrors';
import { formatEnumLabel } from 'utils/formatters';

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
        mode === 'create'
          ? 'Tạo hóa đơn'
          : mode === 'edit'
            ? 'Sửa hóa đơn'
            : 'Chi tiết hóa đơn'
      }
      footer={
        <>
          {mode !== 'view' && (
            <ActionButton onClick={() => onSubmit(formData)}>Lưu</ActionButton>
          )}
          <ActionButton variant="whiteBrand" onClick={onClose}>
            Đóng
          </ActionButton>
        </>
      }
    >
      <Flex direction="row" w="100%" gap="20px">
        <Box flex="1">
          {mode !== 'non' && (
            <FormInput
              label="Số căn hộ"
              labelColor={textColor}
              showRequired
              type="text"
              name="apartmentNumber"
              value={formData.apartmentNumber}
              onChange={handleChange}
              isReadOnly={mode === 'view'}
            />
          )}

          {mode !== 'view' ? (
            <FormSelect
              label="Loại hóa đơn"
              labelColor={textColor}
              showRequired
              name="billType"
              value={formData.billType}
              onChange={handleChange}
              isReadOnly={mode === 'view'}
            >
              <option value="FIXED_COST">{formatEnumLabel('FIXED_COST')}</option>
              <option value="SERVICE_COST">{formatEnumLabel('SERVICE_COST')}</option>
            </FormSelect>
          ) : (
            <FormInput
              label="Loại hóa đơn"
              labelColor={textColor}
              showRequired
              name="billType"
              value={formatEnumLabel(formData.billType)}
              onChange={handleChange}
              isReadOnly={mode === 'view'}
            />
          )}

          {mode !== 'non' && (
            <FormInput
              label="Hạn nộp (YYYY-MM-DD)"
              labelColor={textColor}
              showRequired
              name="dueDate"
              value={formData.dueDate}
              onChange={handleChange}
              isReadOnly={mode === 'view'}
            />
          )}
        </Box>

        <Box flex="1">
          <FormInput
            label="Mô tả"
            labelColor={textColor}
            showRequired
            name="description"
            value={formData.description}
            onChange={handleChange}
            isReadOnly={mode === 'view'}
          />

          <FormInput
            label="Số tiền (VND)"
            labelColor={textColor}
            showRequired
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
