import React, { useState } from 'react';
import {
  Alert, Box, Button, HStack, Input, Select, Spinner, Table, Tbody, Td, Text, Th, Thead, Tr,
} from '@chakra-ui/react';
import { usePaymentsQuery } from 'hooks/admin/useAdminBilling';
import { usePaymentReportQuery } from 'hooks/admin/useAdminReporting';
import { useBlobExport } from 'hooks/useBlobExport';
import { parseApiError } from 'services/apiErrors';
import { exportPaymentReport } from 'services/reportingApi';
import { getPageRange } from 'services/pagination';
import { formatCount, formatDateTime, formatEnumLabel, formatVnd, toLocalIsoInstant } from 'utils/formatters';
import StatCard from './StatCard';
import { ApartmentSelect, FeeTypeSelect, PeriodSelect } from './FilterSelects';

const emptyForm = {
  periodId: '', periodType: '', feeTypeId: '', feeTypeCalcMethod: '',
  paidFromLocal: '', paidToLocal: '', apartmentId: '',
};

function toFilters(form) {
  return {
    periodId: form.periodId || undefined,
    periodType: form.periodType || undefined,
    feeTypeId: form.feeTypeId || undefined,
    feeTypeCalcMethod: form.feeTypeCalcMethod || undefined,
    paidFrom: form.paidFromLocal ? toLocalIsoInstant(form.paidFromLocal) || undefined : undefined,
    paidTo: form.paidToLocal ? toLocalIsoInstant(form.paidToLocal) || undefined : undefined,
    apartmentId: form.apartmentId || undefined,
  };
}

export default function PaymentReport() {
  const [form, setForm] = useState(emptyForm);
  const [filters, setFilters] = useState(() => toFilters(emptyForm));
  const [page, setPage] = useState(0);
  const { isExporting, runBlobExport } = useBlobExport();

  const report = usePaymentReportQuery(filters);
  // status=VALID is sent per reporting.md; the backend GET /payments does
  // not bind it yet (planned in billing.md), so cancelled rows may appear
  // in the detail list — see the info Alert above the table.
  const detail = usePaymentsQuery({ ...filters, status: 'VALID', page, size: 20 });
  const rows = detail.data?.content || [];
  const pageRange = getPageRange(detail.data || { page, size: 20 });
  const stats = report.data || {};
  const paidApartments = stats.paidApartmentCount ?? 0;
  const totalApartments = stats.totalApartments ?? 0;
  const ratioText = totalApartments > 0
    ? `${formatCount(paidApartments)}/${formatCount(totalApartments)} (${Math.round((paidApartments * 100) / totalApartments)}%)`
    : '0/0';

  const apply = () => {
    setFilters(toFilters(form));
    setPage(0);
  };

  const parsedError = report.isError ? parseApiError(report.error) : null;

  return (
    <Box>
      <HStack mb={3} wrap="wrap">
        <PeriodSelect
          ariaLabel="Báo cáo khoản nộp: đợt thu"
          value={form.periodId}
          onChange={(e) => setForm((f) => ({ ...f, periodId: e.target.value }))}
        />
        <Select
          aria-label="Báo cáo khoản nộp: loại đợt thu"
          value={form.periodType}
          maxW="200px"
          onChange={(e) => setForm((f) => ({ ...f, periodType: e.target.value }))}
        >
          <option value="">Tất cả loại đợt thu</option>
          {['MONTHLY', 'CAMPAIGN'].map((type) => (
            <option key={type} value={type}>{formatEnumLabel(type)}</option>
          ))}
        </Select>
        <FeeTypeSelect
          ariaLabel="Báo cáo khoản nộp: loại phí"
          value={form.feeTypeId}
          onChange={(e) => setForm((f) => ({ ...f, feeTypeId: e.target.value }))}
        />
        <Select
          aria-label="Báo cáo khoản nộp: cách tính phí"
          value={form.feeTypeCalcMethod}
          maxW="220px"
          onChange={(e) => setForm((f) => ({ ...f, feeTypeCalcMethod: e.target.value }))}
        >
          <option value="">Tất cả cách tính phí</option>
          {['PER_M2', 'VOLUNTARY', 'PER_VEHICLE', 'IMPORTED'].map((method) => (
            <option key={method} value={method}>{formatEnumLabel(method)}</option>
          ))}
        </Select>
        <Input
          aria-label="Báo cáo khoản nộp: nộp từ"
          placeholder="Nộp từ"
          type="datetime-local"
          value={form.paidFromLocal}
          maxW="220px"
          onChange={(e) => setForm((f) => ({ ...f, paidFromLocal: e.target.value }))}
        />
        <Input
          aria-label="Báo cáo khoản nộp: nộp đến"
          placeholder="Nộp đến"
          type="datetime-local"
          value={form.paidToLocal}
          maxW="220px"
          onChange={(e) => setForm((f) => ({ ...f, paidToLocal: e.target.value }))}
        />
        <ApartmentSelect
          ariaLabel="Báo cáo khoản nộp: căn hộ"
          value={form.apartmentId}
          onChange={(e) => setForm((f) => ({ ...f, apartmentId: e.target.value }))}
        />
        <Button onClick={apply}>Lọc</Button>
        <Button
          onClick={() => runBlobExport(() => exportPaymentReport(filters))}
          isDisabled={isExporting}
        >
          Xuất Excel khoản nộp
        </Button>
      </HStack>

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

      <Text fontWeight="700" mb={2}>Chi tiết khoản nộp hợp lệ</Text>
      {detail.isLoading ? (
        <Spinner aria-label="Đang tải chi tiết khoản nộp" />
      ) : detail.isError ? (
        <Alert status="error">{parseApiError(detail.error).message || 'Không tải được chi tiết khoản nộp.'}</Alert>
      ) : (
        <>
          <Table variant="simple">
            <Thead>
              <Tr>
                <Th>Mã thanh toán</Th><Th>Căn hộ</Th><Th>Loại phí</Th><Th>Số tiền</Th><Th>Phương thức</Th><Th>Thời gian nộp</Th><Th>Trạng thái</Th>
              </Tr>
            </Thead>
            <Tbody>
              {rows.length === 0 && <Tr><Td colSpan={7}>Chưa có thanh toán nào</Td></Tr>}
              {rows.map((row) => (
                <Tr key={row.id}>
                  <Td>{row.id}</Td>
                  <Td>{row.paidFor?.apartment?.code ?? row.paidFor?.apartment?.id ?? '—'}</Td>
                  <Td>{row.paidFor?.feeType?.name ?? '—'}</Td>
                  <Td>{formatVnd(row.amount)}</Td>
                  <Td>{formatEnumLabel(row.method)}</Td>
                  <Td>{formatDateTime(row.paidAt)}</Td>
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
