import React, { useState } from 'react';
import {
  Alert,
  Button,
  HStack,
  Text,
  VStack,
} from '@chakra-ui/react';
import BaseModal from 'components/modals/BaseModal';
import FormDateInput from 'components/fields/FormDateInput';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import FormErrors from 'components/errors/FormErrors';
import { useFeeTypesQuery } from 'hooks/admin/useAdminFee';
import { formatEnumLabel } from 'utils/formatters';

function initialFees(periodFees = []) {
  return periodFees.length > 0
    ? periodFees.map((fee) => ({
        feeTypeId: fee.feeTypeId ?? fee.id ?? '',
        name: fee.name,
        isActive: fee.isActive,
        overrideUnitPrice: fee.overrideUnitPrice ?? fee.unitPrice ?? '',
        isExisting: true,
      }))
    : [{ feeTypeId: '', overrideUnitPrice: '' }];
}

export default function PeriodModal({
  isOpen,
  onClose,
  initialValues,
  onSave,
  isSaving = false,
  serverErrors,
}) {
  const values = initialValues || {};
  const [name, setName] = useState(values.name || '');
  const [type, setType] = useState(values.type || 'MONTHLY');
  const [startDate, setStartDate] = useState(values.startDate || '');
  const [endDate, setEndDate] = useState(values.endDate || '');
  const [paymentDueDate, setPaymentDueDate] = useState(values.paymentDueDate || '');
  const [fees, setFees] = useState(() => initialFees(values.periodFees || []));
  const [validationError, setValidationError] = useState('');
  const status = values.status;
  const isDraft = !values.id || status === 'DRAFT';
  const isOpenPeriod = status === 'OPEN';
  const feeTypes = useFeeTypesQuery(
    { page: 0, size: 100, active: true },
    { enabled: isOpen && isDraft },
  );
  const fieldErrors = serverErrors?.fieldErrors || {};
  const activeFeeTypes = feeTypes.data?.content || [];

  const setFee = (index, key, value) =>
    setFees((rows) => rows.map((row, i) => (i === index ? { ...row, [key]: value } : row)));

  const handleSubmit = (event) => {
    event.preventDefault();
    const trimmedName = name.trim();
    if (!trimmedName) {
      setValidationError('Vui lòng nhập tên đợt thu.');
      return;
    }
    if (isDraft && (!startDate || !endDate || !paymentDueDate)) {
      setValidationError('Vui lòng nhập đầy đủ ngày bắt đầu, ngày kết thúc và hạn nộp.');
      return;
    }
    const feeIds = fees
      .filter((fee) => fee.feeTypeId !== '' && fee.feeTypeId !== null)
      .map((fee) => Number(fee.feeTypeId));
    if (new Set(feeIds).size !== feeIds.length) {
      setValidationError('Mỗi loại phí chỉ được chọn một lần trong đợt thu.');
      return;
    }
    if (fees.some((fee) =>
      fee.overrideUnitPrice !== '' &&
      (!Number.isInteger(Number(fee.overrideUnitPrice)) || Number(fee.overrideUnitPrice) < 0)
    )) {
      setValidationError('Đơn giá ghi đè phải là số nguyên không âm.');
      return;
    }
    // Backend treats a null/omitted overrideUnitPrice on an attached fee as
    // "keep the existing period price" (fee.md PATCH fees), not as a reset —
    // so clearing is blocked for fees already in the period.
    if (fees.some((fee) => fee.isExisting && (fee.overrideUnitPrice === '' || fee.overrideUnitPrice === null))) {
      setValidationError('Không thể xóa đơn giá đợt của loại phí đã có trong đợt. Hãy nhập đơn giá mới; để trống chỉ áp dụng khi thêm loại phí mới.');
      return;
    }
    setValidationError('');
    const selectedFees = fees
      .filter((fee) => fee.feeTypeId !== '' && fee.feeTypeId !== null)
      .map((fee) => ({
        feeTypeId: Number(fee.feeTypeId),
        overrideUnitPrice: fee.overrideUnitPrice === '' ? null : Number(fee.overrideUnitPrice),
      }));
    onSave?.({
      name: trimmedName,
      ...(isDraft
        ? { type, startDate, endDate, paymentDueDate, fees: selectedFees }
        : { paymentDueDate }),
    });
  };

  const renderFeeOptions = (row, index) => {
    const currentType = values.periodFees?.find(
      (fee) => Number(fee.feeTypeId ?? fee.id) === Number(row.feeTypeId),
    );
    const otherSelectedIds = new Set(
      fees
        .filter((fee, rowIndex) => rowIndex !== index && fee.feeTypeId !== '')
        .map((fee) => Number(fee.feeTypeId)),
    );
    const options = activeFeeTypes.filter(
      (fee) => !otherSelectedIds.has(Number(fee.id)) || Number(fee.id) === Number(row.feeTypeId),
    );
    if (currentType && !options.some((fee) => Number(fee.id) === Number(row.feeTypeId))) {
      options.push(currentType);
    }
    return options.map((fee) => (
      <option key={fee.id} value={fee.id}>
        {fee.name}{fee.isActive === false ? ' (ngừng hoạt động)' : ''}
      </option>
    ));
  };

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title={values.id ? 'Sửa đợt thu' : 'Tạo đợt thu'}
      size="xl"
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
          label="Tên đợt thu"
          aria-label="Tên đợt thu"
          name="name"
          value={name}
          onChange={(event) => setName(event.target.value)}
          isRequired
          errorText={fieldErrors.name}
          isInvalid={Boolean(fieldErrors.name)}
          mb="0"
        />
        {isOpenPeriod && (
          <Text fontSize="sm">
            Đợt đã phát hành: chỉ có thể sửa tên và hạn nộp.
          </Text>
        )}
        {isDraft && (
          <>
            <FormSelect label="Loại đợt thu" aria-label="Loại đợt thu" name="type" value={type} onChange={(event) => setType(event.target.value)} mb="0">
              <option value="MONTHLY">{formatEnumLabel('MONTHLY')}</option>
              <option value="CAMPAIGN">{formatEnumLabel('CAMPAIGN')}</option>
            </FormSelect>
            <FormDateInput label="Ngày bắt đầu" aria-label="Ngày bắt đầu" name="startDate" value={startDate} onChange={(event) => setStartDate(event.target.value)} isRequired mb="0" />
            <FormDateInput label="Ngày kết thúc" aria-label="Ngày kết thúc" name="endDate" value={endDate} onChange={(event) => setEndDate(event.target.value)} isRequired mb="0" />
          </>
        )}
        <FormDateInput
          label="Hạn nộp"
          aria-label="Hạn nộp"
          name="paymentDueDate"
          value={paymentDueDate}
          onChange={(event) => setPaymentDueDate(event.target.value)}
          isRequired={isDraft}
          isDisabled={!isDraft && !isOpenPeriod}
          errorText={fieldErrors.paymentDueDate}
          isInvalid={Boolean(fieldErrors.paymentDueDate)}
          mb="0"
        />
        {isDraft && (
          <VStack align="stretch" spacing={3}>
            <Text fontWeight="bold">Các loại phí trong đợt</Text>
            {feeTypes.isError && <Alert status="error">Không tải được danh sách loại phí đang hoạt động.</Alert>}
            {fees.map((fee, index) => (
              <HStack key={`${index}-${fee.feeTypeId}`} align="end" spacing={2}>
                <FormSelect
                  label={`Loại phí ${index + 1}`}
                  aria-label={`Loại phí ${index + 1}`}
                  name={`feeTypeId-${index}`}
                  value={fee.feeTypeId}
                  onChange={(event) => setFee(index, 'feeTypeId', event.target.value)}
                  isDisabled={feeTypes.isLoading}
                  mb="0"
                >
                  <option value="">Chọn loại phí</option>
                  {renderFeeOptions(fee, index)}
                </FormSelect>
                <FormInput
                  label={`Đơn giá đợt ${index + 1} (VND)`}
                  aria-label={`Đơn giá đợt ${index + 1} (VND)`}
                  name={`overrideUnitPrice-${index}`}
                  type="number"
                  min="0"
                  step="1"
                  value={fee.overrideUnitPrice}
                  onChange={(event) => setFee(index, 'overrideUnitPrice', event.target.value)}
                  placeholder="Dùng đơn giá mặc định"
                  mb="0"
                />
                <Button
                  size="sm"
                  variant="whiteBrand"
                  onClick={() => setFees((rows) => rows.filter((_, rowIndex) => rowIndex !== index))}
                  aria-label={`Xóa loại phí ${index + 1}`}
                >
                  Xóa
                </Button>
              </HStack>
            ))}
            <Text fontSize="sm" color="gray.600">
              Để trống đơn giá khi thêm phí để dùng đơn giá mặc định. Loại phí đã có trong đợt không thể xóa đơn giá đợt; hãy nhập đơn giá mới. Đơn giá được lưu riêng cho đợt thu.
            </Text>
            <Button
              alignSelf="flex-start"
              size="sm"
              onClick={() => setFees((rows) => [...rows, { feeTypeId: '', overrideUnitPrice: '' }])}
            >
              Thêm loại phí
            </Button>
          </VStack>
        )}
      </VStack>
    </BaseModal>
  );
}
