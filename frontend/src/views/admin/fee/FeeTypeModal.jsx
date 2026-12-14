import React, { useState } from 'react';
import { Alert, Button, Checkbox, VStack } from '@chakra-ui/react';
import BaseModal from 'components/modals/BaseModal';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import FormErrors from 'components/errors/FormErrors';
import { formatEnumLabel } from 'utils/formatters';

const CALC_METHODS = ['PER_M2', 'PER_VEHICLE', 'IMPORTED', 'VOLUNTARY'];

export default function FeeTypeModal({
  isOpen,
  onClose,
  initialValues,
  onSave,
  isSaving = false,
  serverErrors,
}) {
  const values = initialValues || {};
  const [name, setName] = useState(values.name || '');
  const [calcMethod, setCalcMethod] = useState(values.calcMethod || 'PER_M2');
  const [unitPrice, setUnitPrice] = useState(values.unitPrice ?? '');
  const [isActive, setIsActive] = useState(values.isActive ?? true);
  const [validationError, setValidationError] = useState('');
  const fieldErrors = serverErrors?.fieldErrors || {};

  const handleSubmit = (event) => {
    event.preventDefault();
    const trimmedName = name.trim();
    if (!trimmedName) {
      setValidationError('Vui lòng nhập tên loại phí.');
      return;
    }
    if (!Number.isInteger(Number(unitPrice)) || Number(unitPrice) < 0 || unitPrice === '') {
      setValidationError('Đơn giá phải là số nguyên không âm.');
      return;
    }
    setValidationError('');
    onSave?.({
      name: trimmedName,
      calcMethod,
      unitPrice: Number(unitPrice),
      ...(values.id ? { isActive } : {}),
    });
  };

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title={values.id ? 'Sửa loại phí' : 'Tạo loại phí'}
      size="md"
      formProps={{ onSubmit: handleSubmit }}
      footer={(
        <>
          <Button variant="whiteBrand" mr={3} onClick={onClose}>Hủy</Button>
          <Button type="submit" isLoading={isSaving}>Lưu</Button>
        </>
      )}
    >
      <VStack spacing={4} align="stretch">
        {validationError && <Alert status="error">{validationError}</Alert>}
        <FormErrors errors={serverErrors?.errors?.length ? serverErrors.errors : serverErrors?.message} />
        <FormInput
          label="Tên loại phí"
          aria-label="Tên loại phí"
          name="name"
          value={name}
          onChange={(event) => setName(event.target.value)}
          isRequired
          errorText={fieldErrors.name}
          isInvalid={Boolean(fieldErrors.name)}
          mb="0"
        />
        <FormSelect
          label="Cách tính"
          aria-label="Cách tính"
          name="calcMethod"
          value={calcMethod}
          onChange={(event) => setCalcMethod(event.target.value)}
          mb="0"
        >
          {CALC_METHODS.map((method) => (
            <option key={method} value={method}>{formatEnumLabel(method)}</option>
          ))}
        </FormSelect>
        <FormInput
          label="Đơn giá (VND)"
          aria-label="Đơn giá (VND)"
          name="unitPrice"
          type="number"
          min="0"
          step="1"
          value={unitPrice}
          onChange={(event) => setUnitPrice(event.target.value)}
          isRequired
          errorText={fieldErrors.unitPrice}
          isInvalid={Boolean(fieldErrors.unitPrice)}
          mb="0"
        />
        {values.id && (
          <Checkbox isChecked={isActive} onChange={(event) => setIsActive(event.target.checked)}>
            Đang hoạt động
          </Checkbox>
        )}
      </VStack>
    </BaseModal>
  );
}
