import React from 'react';
import { Select } from '@chakra-ui/react';
import { useApartmentsQuery } from 'hooks/admin/useAdminApartments';
import { useFeeTypesQuery, usePeriodsQuery } from 'hooks/admin/useAdminFee';

// Shared filter option sources (PaymentForm pattern: existing list queries
// with page 0 / size 100). Each select renders only its own field so the
// two report tabs can compose them independently.
export function PeriodSelect({ value, onChange, ariaLabel = 'Lọc theo đợt thu' }) {
  const query = usePeriodsQuery({ page: 0, size: 100 });
  const rows = query.data?.content || [];
  return (
    <Select aria-label={ariaLabel} value={value} maxW="240px" onChange={onChange}>
      <option value="">Tất cả đợt thu</option>
      {rows.map((row) => (
        <option key={row.id} value={row.id}>{row.name ?? row.id}</option>
      ))}
    </Select>
  );
}

export function FeeTypeSelect({ value, onChange, ariaLabel = 'Lọc theo loại phí' }) {
  const query = useFeeTypesQuery({ page: 0, size: 100 });
  const rows = query.data?.content || [];
  return (
    <Select aria-label={ariaLabel} value={value} maxW="240px" onChange={onChange}>
      <option value="">Tất cả loại phí</option>
      {rows.map((row) => (
        <option key={row.id} value={row.id}>{row.name ?? row.id}</option>
      ))}
    </Select>
  );
}

export function ApartmentSelect({ value, onChange, ariaLabel = 'Lọc theo căn hộ' }) {
  const query = useApartmentsQuery({ page: 0, size: 100 });
  const rows = query.data?.content || [];
  return (
    <Select aria-label={ariaLabel} value={value} maxW="200px" onChange={onChange}>
      <option value="">Tất cả căn hộ</option>
      {rows.map((row) => (
        <option key={row.id} value={row.id}>{row.code ?? row.id}</option>
      ))}
    </Select>
  );
}
