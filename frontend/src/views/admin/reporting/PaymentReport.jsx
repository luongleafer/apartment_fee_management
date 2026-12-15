import React, { useState } from 'react';
import { Alert, Box, HStack, Spinner, useDisclosure } from '@chakra-ui/react';
import ActionButton from 'components/buttons/ActionButton';
import ServerTable from 'components/tables/ServerTable';
import { useApartmentsQuery } from 'hooks/admin/useAdminApartments';
import { usePaymentsQuery } from 'hooks/admin/useAdminBilling';
import { useFeeTypesQuery, usePeriodsQuery } from 'hooks/admin/useAdminFee';
import { usePaymentReportQuery } from 'hooks/admin/useAdminReporting';
import { useBlobExport } from 'hooks/useBlobExport';
import { parseApiError } from 'services/apiErrors';
import { exportPaymentReport } from 'services/reportingApi';
import { formatCount, formatDateTime, formatEnumLabel, formatVnd, toLocalIsoInstant } from 'utils/formatters';
import StatCard from './StatCard';
import { paymentReportColumns } from './ColumnsData';
import { PaymentReportFilterModal } from './FilterModal';

const emptyFilters = {
  periodId: undefined,
  periodType: undefined,
  feeTypeCalcMethod: undefined,
  feeTypeId: undefined,
  apartmentId: undefined,
  paidFrom: undefined,
  paidTo: undefined,
};

function seedDynamic(value, options) {
  if (value) return String(value);
  return options.length > 0 ? 'None' : '';
}

export default function PaymentReport() {
  const [filters, setFilters] = useState(emptyFilters);
  const [page, setPage] = useState(0);
  const { isExporting, runBlobExport } = useBlobExport();
  const filterModal = useDisclosure();

  const periodsQuery = usePeriodsQuery({ page: 0, size: 100 });
  const feeTypesQuery = useFeeTypesQuery({ page: 0, size: 100 });
  const apartmentsQuery = useApartmentsQuery({ page: 0, size: 100 });
  const periodOptions = (periodsQuery.data?.content || []).map((row) => ({
    value: String(row.id),
    label: row.name ?? String(row.id),
  }));
  const feeTypeOptions = (feeTypesQuery.data?.content || []).map((row) => ({
    value: String(row.id),
    label: row.name ?? String(row.id),
  }));
  const apartmentOptions = (apartmentsQuery.data?.content || []).map((row) => ({
    value: String(row.id),
    label: row.code ?? String(row.id),
  }));

  const report = usePaymentReportQuery(filters);
  // status=VALID is sent per reporting.md; the backend GET /payments does
  // not bind it yet (planned in billing.md), so cancelled rows may appear
  // in the detail list — see the info Alert above the table.
  const detail = usePaymentsQuery({ ...filters, status: 'VALID', page, size: 20 });
  const stats = report.data || {};
  const paidApartments = stats.paidApartmentCount ?? 0;
  const totalApartments = stats.totalApartments ?? 0;
  const ratioText = totalApartments > 0
    ? `${formatCount(paidApartments)}/${formatCount(totalApartments)} (${Math.round((paidApartments * 100) / totalApartments)}%)`
    : '0/0';

  const handleFilterSuccess = (values) => {
    setFilters({
      periodId: values.periodId || undefined,
      periodType: values.periodType || undefined,
      feeTypeCalcMethod: values.feeTypeCalcMethod || undefined,
      feeTypeId: values.feeTypeId || undefined,
      apartmentId: values.apartmentId || undefined,
      paidFrom: values.paidFrom ? toLocalIsoInstant(values.paidFrom) || undefined : undefined,
      paidTo: values.paidTo ? toLocalIsoInstant(values.paidTo) || undefined : undefined,
    });
    setPage(0);
  };

  const handleExport = () => runBlobExport(() => exportPaymentReport(filters));

  const handlePageChange = (nextPage) => setPage(nextPage);

  const formatCell = (row, accessor) => {
    switch (accessor) {
      case 'paymentId':
        return row.id;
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

  const parsedError = report.isError ? parseApiError(report.error) : null;

  return (
    <Box>
      {report.isLoading ? (
        <Spinner aria-label="Đang tải báo cáo khoản nộp" />
      ) : report.isError ? (
        <Alert status="error" mb={4}>
          {parsedError.message || 'Không tải được báo cáo khoản nộp.'}
        </Alert>
      ) : (
        <HStack wrap="wrap" spacing={4} mb={6} align="stretch">
          <StatCard label="Số khoản nộp hợp lệ" value={formatCount(stats.paymentCount)} />
          <StatCard label="Căn hộ đã nộp" value={formatCount(stats.paidApartmentCount)} />
          <StatCard label="Tổng số căn hộ" value={formatCount(stats.totalApartments)} />
          <StatCard label="Tổng tiền đã nộp" value={formatVnd(stats.totalAmount)} />
          <StatCard label="Tỷ lệ căn hộ đã nộp" value={ratioText} />
        </HStack>
      )}

      <Alert status="info" mb={3}>
        Danh sách chi tiết bên dưới gửi bộ lọc trạng thái hợp lệ nhưng máy chủ hiện chưa hỗ trợ lọc này, nên có thể bao gồm cả khoản nộp đã hủy; số liệu tổng hợp và file xuất Excel chỉ tính khoản nộp hợp lệ.
      </Alert>

      <ServerTable
        title="Chi tiết khoản nộp hợp lệ"
        columnsConfig={paymentReportColumns}
        tableData={detail.data?.content || []}
        pageMeta={detail.data}
        queryLoading={detail.isLoading}
        queryError={detail.error}
        emptyText="Chưa có thanh toán nào"
        onFilter={filterModal.onOpen}
        headerExtra={(
          <ActionButton variant="whiteBrand" onClick={handleExport} isDisabled={isExporting}>
            Xuất Excel khoản nộp
          </ActionButton>
        )}
        onPageChange={handlePageChange}
        formatCell={formatCell}
      />
      <PaymentReportFilterModal
        key={String(filterModal.isOpen)}
        isOpen={filterModal.isOpen}
        onClose={filterModal.onClose}
        onFilterSuccess={handleFilterSuccess}
        periodOptions={periodOptions}
        feeTypeOptions={feeTypeOptions}
        apartmentOptions={apartmentOptions}
        initialValues={{
          periodId: seedDynamic(filters.periodId, periodOptions),
          periodType: filters.periodType || 'None',
          feeTypeCalcMethod: filters.feeTypeCalcMethod || 'None',
          feeTypeId: seedDynamic(filters.feeTypeId, feeTypeOptions),
          apartmentId: seedDynamic(filters.apartmentId, apartmentOptions),
          paidFrom: filters.paidFrom ? String(filters.paidFrom).slice(0, 16) : '',
          paidTo: filters.paidTo ? String(filters.paidTo).slice(0, 16) : '',
        }}
      />
    </Box>
  );
}
