import React, { useState } from 'react';
import {
  Alert, Box, Button, Checkbox, HStack, Select, Spinner, Table, Tbody, Td, Text, Th, Thead, Tr,
} from '@chakra-ui/react';
import { useObligationsQuery } from 'hooks/admin/useAdminBilling';
import { useObligationReportQuery } from 'hooks/admin/useAdminReporting';
import { useBlobExport } from 'hooks/useBlobExport';
import { parseApiError } from 'services/apiErrors';
import { exportObligationReport } from 'services/reportingApi';
import { getPageRange } from 'services/pagination';
import { formatCount, formatEnumLabel, formatVnd } from 'utils/formatters';
import StatCard from './StatCard';
import { ApartmentSelect, FeeTypeSelect, PeriodSelect } from './FilterSelects';

const emptyFilters = { periodId: '', feeTypeId: '', apartmentId: '', status: '', unpaidOnly: false, overdue: false };

export default function ObligationReport() {
  const [form, setForm] = useState(emptyFilters);
  const [filters, setFilters] = useState(emptyFilters);
  const [page, setPage] = useState(0);
  const { isExporting, runBlobExport } = useBlobExport();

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
  const rows = detail.data?.content || [];
  const pageRange = getPageRange(detail.data || detailFilters);
  const stats = report.data || {};

  const apply = () => {
    setFilters(form);
    setPage(0);
  };

  return (
    <Box>
      <HStack mb={3} wrap="wrap">
        <PeriodSelect
          ariaLabel="Báo cáo công nợ: đợt thu"
          value={form.periodId}
          onChange={(e) => setForm((f) => ({ ...f, periodId: e.target.value }))}
        />
        <FeeTypeSelect
          ariaLabel="Báo cáo công nợ: loại phí"
          value={form.feeTypeId}
          onChange={(e) => setForm((f) => ({ ...f, feeTypeId: e.target.value }))}
        />
        <ApartmentSelect
          ariaLabel="Báo cáo công nợ: căn hộ"
          value={form.apartmentId}
          onChange={(e) => setForm((f) => ({ ...f, apartmentId: e.target.value }))}
        />
        <Select
          aria-label="Báo cáo công nợ: trạng thái"
          value={form.status}
          maxW="220px"
          onChange={(e) => setForm((f) => ({ ...f, status: e.target.value }))}
        >
          <option value="">Tất cả trạng thái</option>
          {['UNPAID', 'PARTIAL', 'PAID'].map((status) => (
            <option key={status} value={status}>{formatEnumLabel(status)}</option>
          ))}
        </Select>
        <Checkbox
          aria-label="Chỉ công nợ còn nợ"
          isChecked={form.unpaidOnly}
          onChange={(e) => setForm((f) => ({ ...f, unpaidOnly: e.target.checked }))}
        >
          Chỉ còn nợ
        </Checkbox>
        <Checkbox
          aria-label="Chỉ công nợ quá hạn"
          isChecked={form.overdue}
          onChange={(e) => setForm((f) => ({ ...f, overdue: e.target.checked }))}
        >
          Chỉ quá hạn
        </Checkbox>
        <Button onClick={apply}>Lọc</Button>
        <Button
          onClick={() => runBlobExport(() => exportObligationReport(filters))}
          isDisabled={isExporting}
        >
          Xuất Excel công nợ
        </Button>
      </HStack>

      {report.isLoading ? (
        <Spinner aria-label="Đang tải báo cáo công nợ" />
      ) : report.isError ? (
        <Alert status="error" mb={4}>{parseApiError(report.error).message || 'Không tải được báo cáo công nợ.'}</Alert>
      ) : (
        <HStack wrap="wrap" spacing={4} mb={6} align="stretch">
          <StatCard label="Tổng số công nợ" value={formatCount(stats.totalCount)} />
          <StatCard label="Công nợ đã nộp" value={formatCount(stats.paidCount)} />
          <StatCard label="Công nợ nộp một phần" value={formatCount(stats.partialCount)} />
          <StatCard label="Công nợ chưa nộp" value={formatCount(stats.unpaidCount)} />
          <StatCard label="Công nợ quá hạn" value={formatCount(stats.overdueCount)} />
          <StatCard label="Tổng phải thu" value={formatVnd(stats.totalAmountDue)} />
          <StatCard label="Tổng đã thu" value={formatVnd(stats.totalAmountPaid)} />
          <StatCard label="Tổng còn nợ" value={formatVnd(stats.totalAmountRemaining)} />
          <StatCard label="Còn nợ quá hạn" value={formatVnd(stats.overdueAmountRemaining)} />
        </HStack>
      )}

      {(filters.unpaidOnly || filters.overdue) && (
        <Alert status="info" mb={3}>
          Danh sách chi tiết bên dưới chỉ áp dụng bộ lọc đợt thu, loại phí, căn hộ và trạng thái; bộ lọc “chỉ còn nợ / chỉ quá hạn” chỉ áp dụng cho số liệu tổng hợp phía trên.
        </Alert>
      )}

      <Text fontWeight="700" mb={2}>Chi tiết công nợ</Text>
      {detail.isLoading ? (
        <Spinner aria-label="Đang tải chi tiết công nợ" />
      ) : detail.isError ? (
        <Alert status="error">{parseApiError(detail.error).message || 'Không tải được chi tiết công nợ.'}</Alert>
      ) : (
        <>
          <Table variant="simple">
            <Thead>
              <Tr>
                <Th>Mã căn hộ</Th><Th>Loại phí</Th><Th>Số lượng</Th><Th>Đơn giá</Th><Th>Số tiền phải nộp</Th><Th>Đã nộp</Th><Th>Trạng thái</Th>
              </Tr>
            </Thead>
            <Tbody>
              {rows.length === 0 && <Tr><Td colSpan={7}>Chưa có khoản phải nộp nào</Td></Tr>}
              {rows.map((row) => (
                <Tr key={row.id}>
                  <Td>{row.apartment?.code ?? row.apartment?.id ?? row.apartmentCode ?? row.apartmentId ?? '—'}</Td>
                  <Td>{row.feeType?.name ?? row.feeTypeId ?? '—'}</Td>
                  <Td>{row.quantity}</Td>
                  <Td>{formatVnd(row.unitPrice)}</Td>
                  <Td>{formatVnd(row.amountDue)}</Td>
                  <Td>{formatVnd(row.amountPaid)}</Td>
                  <Td>{formatEnumLabel(row.status)}</Td>
                </Tr>
              ))}
            </Tbody>
          </Table>
          <HStack mt={3}>
            <Button size="sm" isDisabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>Trước</Button>
            <Text aria-live="polite">{pageRange.from}–{pageRange.to} / {detail.data?.totalElements || 0}</Text>
            <Button size="sm" isDisabled={(detail.data?.totalPages || 0) <= page + 1} onClick={() => setPage((p) => p + 1)}>Sau</Button>
          </HStack>
        </>
      )}
    </Box>
  );
}
