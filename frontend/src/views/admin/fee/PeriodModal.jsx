import React, { useState } from 'react';
import { Box, Button, HStack, VStack } from '@chakra-ui/react';
import BaseModal from 'components/modals/BaseModal';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import FormErrors from 'components/errors/FormErrors';
import { formatEnumLabel } from 'utils/formatters';

// M3-04/M3-05 boilerplate. unitPriceOverride field only — the effective-date
// rule is open decision 5; do not encode any rule disabling the field.
export default function PeriodModal({ isOpen, onClose, initialValues, onSave, isSaving = false, serverErrors, isReadOnly = false }) {
  const iv = initialValues || {};
  const [form, setForm] = useState({
    name: iv.name || '',
    type: iv.type || 'MONTHLY',
    startDate: iv.startDate || '',
    endDate: iv.endDate || '',
    dueDate: iv.dueDate || '',
  });
  const [fees, setFees] = useState(
    Array.isArray(iv.periodFees) && iv.periodFees.length > 0
      ? iv.periodFees.map((f) => ({ feeTypeId: f.feeTypeId ?? '', unitPriceOverride: f.unitPriceOverride ?? '' }))
      : [{ feeTypeId: '', unitPriceOverride: '' }],
  );

  const seedKey = `${iv.id || 'new'}-${isOpen}`;
  const [lastSeed, setLastSeed] = useState(seedKey);
  if (seedKey !== lastSeed) {
    setLastSeed(seedKey);
    setForm({
      name: iv.name || '', type: iv.type || 'MONTHLY',
      startDate: iv.startDate || '', endDate: iv.endDate || '', dueDate: iv.dueDate || '',
    });
    setFees(
      Array.isArray(iv.periodFees) && iv.periodFees.length > 0
        ? iv.periodFees.map((f) => ({ feeTypeId: f.feeTypeId ?? '', unitPriceOverride: f.unitPriceOverride ?? '' }))
        : [{ feeTypeId: '', unitPriceOverride: '' }],
    );
  }

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));
  const setFee = (idx, k) => (e) => setFees((rows) => rows.map((r, i) => (i === idx ? { ...r, [k]: e.target.value } : r)));

  const handleSubmit = (e) => {
    e.preventDefault();
    onSave?.({
      ...form,
      periodFees: fees.map((f) => ({
        feeTypeId: f.feeTypeId === '' ? null : Number(f.feeTypeId),
        unitPriceOverride: f.unitPriceOverride === '' ? null : Number(f.unitPriceOverride),
      })),
    });
  };

  return (
    <BaseModal
      isOpen={isOpen} onClose={onClose} title={iv.id ? 'Sửa đợt thu' : 'Tạo đợt thu'} size="md"
      formProps={{ onSubmit: handleSubmit }}
      footer={
        <>
          <Button variant="ghost" mr={3} onClick={onClose}>Hủy</Button>
          {!isReadOnly && <Button type="submit" isLoading={isSaving}>Lưu</Button>}
        </>
      }
    >
      <VStack spacing={4} align="stretch">
        <FormErrors errors={serverErrors} />
        <FormInput label="Tên" name="name" value={form.name} onChange={set('name')} isDisabled={isReadOnly} mb="0" />
        <FormSelect label="Loại" name="type" value={form.type} onChange={set('type')} isDisabled={isReadOnly} mb="0">
          <option value="MONTHLY">{formatEnumLabel('MONTHLY')}</option>
          <option value="CAMPAIGN">{formatEnumLabel('CAMPAIGN')}</option>
        </FormSelect>
        <FormInput label="Ngày bắt đầu" name="startDate" type="date" value={form.startDate} onChange={set('startDate')} isDisabled={isReadOnly} mb="0" />
        <FormInput label="Ngày kết thúc" name="endDate" type="date" value={form.endDate} onChange={set('endDate')} isDisabled={isReadOnly} mb="0" />
        <FormInput label="Hạn nộp" name="dueDate" type="date" value={form.dueDate} onChange={set('dueDate')} isDisabled={isReadOnly} mb="0" />
        <Box>
          {fees.map((row, idx) => (
            <HStack key={idx} spacing={2} mb={2}>
              <FormInput label={`Mã loại phí ${idx + 1}`} name={`feeTypeId-${idx}`} type="number" value={row.feeTypeId} onChange={setFee(idx, 'feeTypeId')} isDisabled={isReadOnly} mb="0" />
              <FormInput label={`Đơn giá ghi đè ${idx + 1}`} name={`unitPriceOverride-${idx}`} type="number" value={row.unitPriceOverride} onChange={setFee(idx, 'unitPriceOverride')} isDisabled={isReadOnly} mb="0" />
              {!isReadOnly && (
                <Button size="sm" onClick={() => setFees((r) => r.filter((_, i) => i !== idx))}>Xóa phí</Button>
              )}
            </HStack>
          ))}
          {!isReadOnly && (
            <Button size="sm" onClick={() => setFees((r) => [...r, { feeTypeId: '', unitPriceOverride: '' }])}>Thêm phí</Button>
          )}
        </Box>
      </VStack>
    </BaseModal>
  );
}
