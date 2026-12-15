import React, { useState } from 'react';
import { Alert, Box, HStack, Spinner, useDisclosure } from '@chakra-ui/react';
import ActionButton from 'components/buttons/ActionButton';
import ServerTable from 'components/tables/ServerTable';
import { useApartmentsQuery } from 'hooks/admin/useAdminApartments';
import { useObligationsQuery } from 'hooks/admin/useAdminBilling';
import { useFeeTypesQuery, usePeriodsQuery } from 'hooks/admin/useAdminFee';
import { useObligationReportQuery } from 'hooks/admin/useAdminReporting';
import { useBlobExport } from 'hooks/useBlobExport';
import { parseApiError } from 'services/apiErrors';
import { exportObligationReport } from 'services/reportingApi';
import { formatCount, formatEnumLabel, formatVnd } from 'utils/formatters';
import StatCard from './StatCard';
import { obligationReportColumns } from './ColumnsData';
import { ObligationReportFilterModal } from './FilterModal';

const emptyFilters = {
  periodId: '',
  feeTypeId: '',
  apartmentId: '',
  status: '',
  unpaidOnly: false,
  overdue: false,
};

function seedDynamic(value, options) {
  if (value) return String(value);
  return options.length > 0 ? 'None' : '';
}

export default function ObligationReport() {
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

  const report = useObligationReportQuery(filters);
  // Detail list uses only the filters GET /obligations supports directly;
  // unpaidOnly/overdue apply to the aggregate cards only (see note below).
  const detailFilters = {
    periodId: filters.periodId || undefined,
    feeTypeId: filters.feeTypeId || undefined,
    apartmentId: filters.apartmentId || undefined,
    status: filters.status || undefined,
    page,
    size: 20,
  };
  const detail = useObligationsQuery(detailFilters);
  const stats = report.data || {};

  const handleFilterSuccess = (values) => {
    setFilters({
      periodId: values.periodId || undefined,
      feeTypeId: values.feeTypeId || undefined,
      apartmentId: values.apartmentId || undefined,
      status: values.status || undefined,
      unpaidOnly: values.unpaidOnly === 'true',
      overdue: values.overdue === 'true',
    });
    setPage(0);
  };

  const handleExport = () =>
    runBlobExport(() => exportObligationReport(filters));

  const handlePageChange = (nextPage) => setPage(nextPage);

  const formatCell = (row, accessor) => {
    switch (accessor) {
      case 'apartmentCode':
        return (
          row.apartment?.code ??
          row.apartment?.id ??
          row.apartmentCode ??
          row.apartmentId ??
          '—'
        );
      case 'feeTypeName':
        return row.feeType?.name ?? row.feeTypeId ?? '—';
      case 'quantity':
        return row.quantity ?? '';
      case 'unitPrice':
      case 'amountDue':
      case 'amountPaid':
        return formatVnd(row[accessor]);
      case 'status':
        return formatEnumLabel(row.status);
      default:
        return row[accessor] ?? '';
    }
  };

  return (
    <Box>
      {report.isLoading ? (
        <Spinner aria-label="Đang tải báo cáo công nợ" />
      ) : report.isError ? (
        <Alert status="error" mb={4}>
          {parseApiError(report.error).message ||
            'Không tải được báo cáo công nợ.'}
        </Alert>
      ) : (
        <>
          <HStack wrap="nowrap" spacing={4} mb={6} align="stretch">
            <StatCard
              label="Tổng số công nợ"
              value={formatCount(stats.totalCount)}
            />
            <StatCard
              label="Công nợ đã nộp"
              value={formatCount(stats.paidCount)}
            />
            <StatCard
              label="Công nợ nộp một phần"
              value={formatCount(stats.partialCount)}
            />
            <StatCard
              label="Công nợ chưa nộp"
              value={formatCount(stats.unpaidCount)}
            />
          </HStack>
          <HStack wrap="nowrap" spacing={4} mb={6} align="stretch">
            <StatCard
              label="Công nợ quá hạn"
              value={formatCount(stats.overdueCount)}
            />
            <StatCard
              label="Tổng phải thu"
              value={formatVnd(stats.totalAmountDue)}
            />
            <StatCard
              label="Tổng đã thu"
              value={formatVnd(stats.totalAmountPaid)}
            />
            <StatCard
              label="Tổng còn nợ"
              value={formatVnd(stats.totalAmountRemaining)}
            />
            <StatCard
              label="Còn nợ quá hạn"
              value={formatVnd(stats.overdueAmountRemaining)}
            />
          </HStack>
        </>
      )}

      {(filters.unpaidOnly || filters.overdue) && (
        <Alert status="info" mb={3}>
          Danh sách chi tiết bên dưới chỉ áp dụng bộ lọc đợt thu, loại phí, căn
          hộ và trạng thái; bộ lọc “chỉ còn nợ / chỉ quá hạn” chỉ áp dụng cho số
          liệu tổng hợp phía trên.
        </Alert>
      )}

      <ServerTable
        title="Chi tiết công nợ"
        columnsConfig={obligationReportColumns}
        tableData={detail.data?.content || []}
        pageMeta={detail.data}
        queryLoading={detail.isLoading}
        queryError={detail.error}
        emptyText="Chưa có khoản phải nộp nào"
        onFilter={filterModal.onOpen}
        headerExtra={
          <ActionButton
            variant="whiteBrand"
            onClick={handleExport}
            isDisabled={isExporting}
          >
            Xuất Excel công nợ
          </ActionButton>
        }
        onPageChange={handlePageChange}
        formatCell={formatCell}
      />
      <ObligationReportFilterModal
        key={String(filterModal.isOpen)}
        isOpen={filterModal.isOpen}
        onClose={filterModal.onClose}
        onFilterSuccess={handleFilterSuccess}
        periodOptions={periodOptions}
        feeTypeOptions={feeTypeOptions}
        apartmentOptions={apartmentOptions}
        initialValues={{
          periodId: seedDynamic(filters.periodId, periodOptions),
          feeTypeId: seedDynamic(filters.feeTypeId, feeTypeOptions),
          apartmentId: seedDynamic(filters.apartmentId, apartmentOptions),
          status: filters.status || 'None',
          unpaidOnly: filters.unpaidOnly === true ? 'true' : 'None',
          overdue: filters.overdue === true ? 'true' : 'None',
        }}
      />
    </Box>
  );
}
