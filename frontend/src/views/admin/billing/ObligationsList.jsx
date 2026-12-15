import React, { useState } from 'react';
import { Alert, Box, Button, Flex, Spinner, useDisclosure } from '@chakra-ui/react';
import ServerTable from 'components/tables/ServerTable';
import { parseApiError } from 'services/apiErrors';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { useObligationQuery, useObligationsQuery } from 'hooks/admin/useAdminBilling';
import ObligationDetail from './ObligationDetail';
import { ObligationFilterModal } from './FilterModal';
import { obligationColumns } from './ColumnsData';

// Contract (billing.md:259-262,285-295): nested apartment {id,code} is
// primary; flat apartmentCode/apartmentId are defensive fallbacks only.
export default function ObligationsList({ onSelect }) {
  const [params, setParams] = useState({ page: 0, size: 20 });
  const filterModal = useDisclosure();
  const [selected, setSelected] = useState(null);
  const query = useObligationsQuery(params);
  const detail = useObligationQuery(selected?.id);

  const choose = (row) => {
    setSelected(row);
    onSelect?.(row);
  };

  const handlePageChange = (page) =>
    setParams((current) => ({ ...current, page }));

  // Pick only known keys (never spread modal params, which always carry
  // filterLogic); ids stay trimmed strings exactly as before.
  const handleFilterSuccess = (values) =>
    setParams((current) => ({
      ...current,
      page: 0,
      apartmentId: values.apartmentId?.trim() || undefined,
      periodId: values.periodId?.trim() || undefined,
      feeTypeId: values.feeTypeId?.trim() || undefined,
      status: values.status || undefined,
    }));

  const formatCell = (row, accessor) => {
    switch (accessor) {
      case 'apartmentCode':
        return row.apartment?.code ?? row.apartment?.id ?? row.apartmentCode ?? row.apartmentId ?? '—';
      case 'feeTypeName':
        return row.feeType?.name ?? row.feeTypeId ?? '—';
      case 'quantity':
        return row.quantity ?? '';
      case 'unitPrice':
        return formatVnd(row.unitPrice);
      case 'amountDue':
        return formatVnd(row.amountDue);
      case 'amountPaid':
        return formatVnd(row.amountPaid);
      case 'status':
        return formatEnumLabel(row.status);
      default:
        return row[accessor] ?? '';
    }
  };

  return (
    <Box>
      <ServerTable
        title="Công nợ"
        columnsConfig={obligationColumns}
        tableData={query.data?.content || []}
        pageMeta={query.data}
        queryLoading={query.isLoading}
        queryError={query.error}
        emptyText="Chưa có khoản phải nộp nào"
        onPageChange={handlePageChange}
        onFilter={filterModal.onOpen}
        formatCell={formatCell}
        renderActions={(row) => (
          <Flex gap="4px" flexWrap="wrap">
            <Button size="sm" onClick={() => choose(row)}>Xem</Button>
          </Flex>
        )}
      />
      <ObligationFilterModal
        key={String(filterModal.isOpen)}
        isOpen={filterModal.isOpen}
        onClose={filterModal.onClose}
        onFilterSuccess={handleFilterSuccess}
        initialValues={{
          apartmentId: params.apartmentId ?? '',
          periodId: params.periodId ?? '',
          feeTypeId: params.feeTypeId ?? '',
          status: params.status ?? 'None',
        }}
      />
      {selected && (
        detail.isLoading ? <Spinner mt={5} aria-label="Đang tải chi tiết công nợ" /> :
          detail.isError ? <Alert status="error" mt={5}>{parseApiError(detail.error).message || 'Không tải được chi tiết khoản phải nộp.'}</Alert> :
            <ObligationDetail obligation={detail.data || selected} />
      )}
    </Box>
  );
}
