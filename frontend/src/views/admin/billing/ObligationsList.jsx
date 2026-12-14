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
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { useObligationQuery, useObligationsQuery } from 'hooks/admin/useAdminBilling';
import ObligationDetail from './ObligationDetail';

// Contract (billing.md:259-262,285-295): nested apartment {id,code} is
// primary; flat apartmentCode/apartmentId are defensive fallbacks only.
export default function ObligationsList({ onSelect }) {
  const [params, setParams] = useState({ page: 0, size: 20 });
  const [apartmentInput, setApartmentInput] = useState('');
  const [periodInput, setPeriodInput] = useState('');
  const [feeTypeInput, setFeeTypeInput] = useState('');
  const [selected, setSelected] = useState(null);
  const query = useObligationsQuery(params);
  const detail = useObligationQuery(selected?.id);
  const rows = query.data?.content || [];
  const pageRange = getPageRange(query.data || params);

  const choose = (row) => {
    setSelected(row);
    onSelect?.(row);
  };

  if (query.isLoading) return <Spinner />;
  if (query.isError) return <Alert status="error">{parseApiError(query.error).message || 'Không tải được danh sách khoản phải nộp.'}</Alert>;

  return (
    <Box>
      <HStack mb={3} wrap="wrap">
        <Input
          aria-label="Mã căn hộ cần lọc"
          placeholder="Mã căn hộ"
          type="number"
          value={apartmentInput}
          maxW="180px"
          onChange={(event) => setApartmentInput(event.target.value)}
        />
        <Input
          aria-label="Mã đợt thu cần lọc"
          placeholder="Mã đợt thu"
          type="number"
          value={periodInput}
          maxW="180px"
          onChange={(event) => setPeriodInput(event.target.value)}
        />
        <Input
          aria-label="Mã loại phí cần lọc"
          placeholder="Mã loại phí"
          type="number"
          value={feeTypeInput}
          maxW="180px"
          onChange={(event) => setFeeTypeInput(event.target.value)}
        />
        <Select
          aria-label="Lọc theo trạng thái"
          value={params.status || ''}
          maxW="220px"
          onChange={(event) => setParams((p) => ({ ...p, page: 0, status: event.target.value || undefined }))}
        >
          <option value="">Tất cả trạng thái</option>
          {['UNPAID', 'PARTIAL', 'PAID'].map((status) => (
            <option key={status} value={status}>{formatEnumLabel(status)}</option>
          ))}
        </Select>
        <Button
          onClick={() => setParams((p) => ({
            ...p,
            page: 0,
            apartmentId: apartmentInput.trim() || undefined,
            periodId: periodInput.trim() || undefined,
            feeTypeId: feeTypeInput.trim() || undefined,
          }))}
        >
          Lọc
        </Button>
      </HStack>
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
              <Td>
                <Button variant="link" onClick={() => choose(row)}>
                  {row.apartment?.code ?? row.apartment?.id ?? row.apartmentCode ?? row.apartmentId ?? '—'}
                </Button>
              </Td>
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
        <Button size="sm" isDisabled={params.page === 0} onClick={() => setParams((p) => ({ ...p, page: p.page - 1 }))}>Trước</Button>
        <Text aria-live="polite">{pageRange.from}–{pageRange.to} / {query.data?.totalElements || 0}</Text>
        <Button size="sm" isDisabled={(query.data?.totalPages || 0) <= params.page + 1} onClick={() => setParams((p) => ({ ...p, page: p.page + 1 }))}>Sau</Button>
      </HStack>
      {selected && (
        detail.isLoading ? <Spinner mt={5} aria-label="Đang tải chi tiết công nợ" /> :
          detail.isError ? <Alert status="error" mt={5}>{parseApiError(detail.error).message || 'Không tải được chi tiết khoản phải nộp.'}</Alert> :
            <ObligationDetail obligation={detail.data || selected} />
      )}
    </Box>
  );
}
