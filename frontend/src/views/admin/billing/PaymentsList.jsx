import React, { useState } from 'react';
import { Button, Flex, useDisclosure } from '@chakra-ui/react';
import ServerTable from 'components/tables/ServerTable';
import { formatDateTime, formatEnumLabel, formatVnd, toLocalIsoInstant } from 'utils/formatters';
import { usePaymentsQuery } from 'hooks/admin/useAdminBilling';
import { PaymentFilterModal } from './FilterModal';
import { paymentColumns } from './ColumnsData';

// GET /payments (backend PaymentController.list, role isAuthenticated;
// billing.md "GET /payments"): whitelist filters periodId, periodType,
// feeTypeId, feeTypeCalcMethod, paidFrom, paidTo, apartmentId + page/size/sort.
// Elements match GET /payments/{id}. Row click hands the payment to the
// existing detail/receipt lookup via onSelect.
export default function PaymentsList({ onSelect }) {
  const [params, setParams] = useState({ page: 0, size: 20 });
  const filterModal = useDisclosure();
  const query = usePaymentsQuery(params);

  // Pick only known keys (never spread modal params, which always carry
  // filterLogic); ids stay trimmed strings and datetime-local values are
  // converted to ISO instants with seconds, exactly as before.
  const handleFilterSuccess = (values) =>
    setParams((current) => ({
      ...current,
      page: 0,
      apartmentId: values.apartmentId?.trim() || undefined,
      periodId: values.periodId?.trim() || undefined,
      feeTypeId: values.feeTypeId?.trim() || undefined,
      periodType: values.periodType || undefined,
      feeTypeCalcMethod: values.feeTypeCalcMethod || undefined,
      paidFrom: values.paidFrom ? toLocalIsoInstant(values.paidFrom) || undefined : undefined,
      paidTo: values.paidTo ? toLocalIsoInstant(values.paidTo) || undefined : undefined,
    }));

  const handlePageChange = (page) =>
    setParams((current) => ({ ...current, page }));

  const formatCell = (row, accessor) => {
    switch (accessor) {
      case 'paymentId':
        return row.id ?? '';
      case 'apartmentCode':
        return row.paidFor?.apartment?.code ?? row.paidFor?.apartment?.id ?? '—';
      case 'feeTypeName':
        return row.paidFor?.feeType?.name ?? '—';
      case 'amount':
        return formatVnd(row.amount);
      case 'method':
        return formatEnumLabel(row.method);
      case 'paidAt':
        return formatDateTime(row.paidAt);
      case 'status':
        return formatEnumLabel(row.status);
      default:
        return row[accessor] ?? '';
    }
  };

  return (
    <>
      <ServerTable
        title="Thanh toán"
        columnsConfig={paymentColumns}
        tableData={query.data?.content || []}
        pageMeta={query.data}
        queryLoading={query.isLoading}
        queryError={query.error}
        emptyText="Chưa có thanh toán nào"
        onPageChange={handlePageChange}
        onFilter={filterModal.onOpen}
        formatCell={formatCell}
        renderActions={(row) => (
          <Flex gap="4px" flexWrap="wrap">
            <Button size="sm" onClick={() => onSelect?.(row)}>Xem</Button>
          </Flex>
        )}
      />
      <PaymentFilterModal
        key={String(filterModal.isOpen)}
        isOpen={filterModal.isOpen}
        onClose={filterModal.onClose}
        onFilterSuccess={handleFilterSuccess}
        initialValues={{
          apartmentId: params.apartmentId ?? '',
          periodId: params.periodId ?? '',
          feeTypeId: params.feeTypeId ?? '',
          periodType: params.periodType ?? 'None',
          feeTypeCalcMethod: params.feeTypeCalcMethod ?? 'None',
          paidFrom: params.paidFrom ? params.paidFrom.slice(0, 16) : '',
          paidTo: params.paidTo ? params.paidTo.slice(0, 16) : '',
        }}
      />
    </>
  );
}
