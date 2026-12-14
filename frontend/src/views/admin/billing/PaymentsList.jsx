import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  HStack,
  Input,
  Select,
  Spinner,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Tr,
} from '@chakra-ui/react';
import { getPageRange } from 'services/pagination';
import { parseApiError } from 'services/apiErrors';
import { formatDateTime, formatEnumLabel, formatVnd, toLocalIsoInstant } from 'utils/formatters';
import { usePaymentsQuery } from 'hooks/admin/useAdminBilling';

// GET /payments (backend PaymentController.list, role isAuthenticated;
// billing.md "GET /payments"): whitelist filters periodId, periodType,
// feeTypeId, feeTypeCalcMethod, paidFrom, paidTo, apartmentId + page/size/sort.
// Elements match GET /payments/{id}. Row click hands the payment to the
// existing detail/receipt lookup via onSelect.
export default function PaymentsList({ onSelect }) {
  const [params, setParams] = useState({ page: 0, size: 20 });
  const [apartmentInput, setApartmentInput] = useState('');
  const [periodInput, setPeriodInput] = useState('');
  const [feeTypeInput, setFeeTypeInput] = useState('');
  const [paidFromInput, setPaidFromInput] = useState('');
  const [paidToInput, setPaidToInput] = useState('');
  const query = usePaymentsQuery(params);
  const rows = query.data?.content || [];
  const pageRange = getPageRange(query.data || params);

  const applyFilters = () => setParams((p) => ({
    ...p,
    page: 0,
    apartmentId: apartmentInput.trim() || undefined,
    periodId: periodInput.trim() || undefined,
    feeTypeId: feeTypeInput.trim() || undefined,
    paidFrom: paidFromInput ? toLocalIsoInstant(paidFromInput) || undefined : undefined,
    paidTo: paidToInput ? toLocalIsoInstant(paidToInput) || undefined : undefined,
  }));

  if (query.isLoading) return <Spinner aria-label="Đang tải danh sách thanh toán" />;
  if (query.isError) return <Alert status="error">{parseApiError(query.error).message || 'Không tải được danh sách thanh toán.'}</Alert>;

  return (
    <Box>
      <HStack mb={3} wrap="wrap">
        <Input
          aria-label="Mã căn hộ cần lọc thanh toán"
          placeholder="Mã căn hộ"
          type="number"
          value={apartmentInput}
          maxW="180px"
          onChange={(event) => setApartmentInput(event.target.value)}
        />
        <Input
          aria-label="Mã đợt thu cần lọc thanh toán"
          placeholder="Mã đợt thu"
          type="number"
          value={periodInput}
          maxW="180px"
          onChange={(event) => setPeriodInput(event.target.value)}
        />
        <Input
          aria-label="Mã loại phí cần lọc thanh toán"
          placeholder="Mã loại phí"
          type="number"
          value={feeTypeInput}
          maxW="180px"
          onChange={(event) => setFeeTypeInput(event.target.value)}
        />
        <Select
          aria-label="Lọc theo loại đợt thu"
          value={params.periodType || ''}
          maxW="200px"
          onChange={(event) => setParams((p) => ({ ...p, page: 0, periodType: event.target.value || undefined }))}
        >
          <option value="">Tất cả loại đợt thu</option>
          {['MONTHLY', 'CAMPAIGN'].map((type) => (
            <option key={type} value={type}>{formatEnumLabel(type)}</option>
          ))}
        </Select>
        <Select
          aria-label="Lọc theo cách tính phí"
          value={params.feeTypeCalcMethod || ''}
          maxW="220px"
          onChange={(event) => setParams((p) => ({ ...p, page: 0, feeTypeCalcMethod: event.target.value || undefined }))}
        >
          <option value="">Tất cả cách tính phí</option>
          {['PER_M2', 'PER_VEHICLE', 'IMPORTED', 'VOLUNTARY'].map((method) => (
            <option key={method} value={method}>{formatEnumLabel(method)}</option>
          ))}
        </Select>
        <Input
          aria-label="Nộp từ ngày"
          type="datetime-local"
          value={paidFromInput}
          maxW="220px"
          onChange={(event) => setPaidFromInput(event.target.value)}
        />
        <Input
          aria-label="Nộp đến ngày"
          type="datetime-local"
          value={paidToInput}
          maxW="220px"
          onChange={(event) => setPaidToInput(event.target.value)}
        />
        <Button onClick={applyFilters}>Lọc</Button>
      </HStack>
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
              <Td>
                <Button variant="link" onClick={() => onSelect?.(row)}>
                  {row.id}
                </Button>
              </Td>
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
        <Button size="sm" isDisabled={params.page === 0} onClick={() => setParams((p) => ({ ...p, page: p.page - 1 }))}>Trước</Button>
        <Text aria-live="polite">{pageRange.from}–{pageRange.to} / {query.data?.totalElements || 0}</Text>
        <Button size="sm" isDisabled={(query.data?.totalPages || 0) <= params.page + 1} onClick={() => setParams((p) => ({ ...p, page: p.page + 1 }))}>Sau</Button>
      </HStack>
    </Box>
  );
}
