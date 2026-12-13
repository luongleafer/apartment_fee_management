import React, { useState } from 'react';
import { Button, VStack } from '@chakra-ui/react';
import BaseModal from 'components/modals/BaseModal';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import FormErrors from 'components/errors/FormErrors';

export default function FeeTypeModal({ isOpen, onClose, initialValues, onSave, isSaving = false, serverErrors }) {
  const iv = initialValues || {};
  const [form, setForm] = useState({
    name: iv.name || '',
    category: iv.category || 'MANDATORY',
    calcMethod: iv.calcMethod || 'PER_M2',
    unitPrice: iv.unitPrice ?? '',
    active: iv.active !== undefined ? String(iv.active) : 'true',
  });
  // Reseed when a different fee type is opened.
  const seedKey = `${iv.id || 'new'}-${isOpen}`;
  const [lastSeed, setLastSeed] = useState(seedKey);
  if (seedKey !== lastSeed) {
    setLastSeed(seedKey);
    setForm({
      name: iv.name || '',
      category: iv.category || 'MANDATORY',
      calcMethod: iv.calcMethod || 'PER_M2',
      unitPrice: iv.unitPrice ?? '',
      active: iv.active !== undefined ? String(iv.active) : 'true',
    });
  }
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const handleSubmit = (e) => {
    e.preventDefault();
    onSave?.({
      name: form.name,
      category: form.category,
      calcMethod: form.calcMethod,
      unitPrice: form.unitPrice === '' ? null : Number(form.unitPrice),
      active: form.active === 'true',
    });
  };

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title={iv.id ? 'Edit fee type' : 'Create fee type'}
      size="md"
      formProps={{ onSubmit: handleSubmit }}
      footer={
        <>
          <Button variant="ghost" mr={3} onClick={onClose}>Cancel</Button>
          <Button type="submit" isLoading={isSaving}>Save</Button>
        </>
      }
    >
      <VStack spacing={4} align="stretch">
        <FormErrors errors={serverErrors} />
        <FormInput label="Name" name="name" value={form.name} onChange={set('name')} isRequired mb="0" />
        <FormSelect label="Category" name="category" value={form.category} onChange={set('category')} mb="0">
          <option value="MANDATORY">MANDATORY</option>
          <option value="VOLUNTARY">VOLUNTARY</option>
        </FormSelect>
        <FormSelect label="Calc Method" name="calcMethod" value={form.calcMethod} onChange={set('calcMethod')} mb="0">
          <option value="PER_M2">PER_M2</option>
          <option value="FIXED">FIXED</option>
          <option value="VOLUNTARY">VOLUNTARY</option>
          <option value="PER_VEHICLE">PER_VEHICLE</option>
          <option value="IMPORTED">IMPORTED</option>
        </FormSelect>
        <FormInput label="Unit Price (VND)" name="unitPrice" type="number" value={form.unitPrice} onChange={set('unitPrice')} mb="0" />
        <FormSelect label="Active" name="active" value={form.active} onChange={set('active')} mb="0">
          <option value="true">Active</option>
          <option value="false">Inactive</option>
        </FormSelect>
      </VStack>
    </BaseModal>
  );
}
