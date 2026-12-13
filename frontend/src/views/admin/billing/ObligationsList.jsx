import React, { useState } from 'react';
import {
  Box, Button, Select, Spinner, Table, Tbody, Td, Text, Th, Thead, Tr,
} from '@chakra-ui/react';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { useObligationsQuery } from 'hooks/admin/useAdminBilling';
import ObligationDetail from './ObligationDetail';

// M4-03 boilerplate. ADR 0009: display apartmentId ?? householdId (snapshot).
export default function ObligationsList({ onSelect }) {
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState('');
  const [selected, setSelected] = useState(null);
  const query = useObligationsQuery({ page, size: 20, status: status || undefined });
  const rows = query.data?.content || [];

  const choose = (row) => {
    setSelected(row);
    onSelect?.(row);
  };

  if (query.isLoading) return <Spinner />;
  if (query.isError) return <Text color="red.500">Không tải được danh sách khoản phải nộp.</Text>;

  return (
    <Box>
      <Select
        aria-label="Lọc theo trạng thái" placeholder="Tất cả trạng thái" value={status} mb={3} maxW="240px"
        onChange={(e) => { setStatus(e.target.value); setPage(0); }}
      >
        <option value="UNPAID">{formatEnumLabel('UNPAID')}</option>
        <option value="PARTIAL">{formatEnumLabel('PARTIAL')}</option>
        <option value="PAID">{formatEnumLabel('PAID')}</option>
      </Select>
      <Table variant="simple">
        <Thead>
          <Tr>
            <Th>Mã căn hộ</Th><Th>Mã loại phí</Th><Th>Số lượng</Th><Th>Đơn giá</Th><Th>Số tiền phải nộp</Th><Th>Đã nộp</Th><Th>Trạng thái</Th>
          </Tr>
        </Thead>
        <Tbody>
          {rows.length === 0 && <Tr><Td colSpan={7}>Chưa có khoản phải nộp nào</Td></Tr>}
          {rows.map((row) => (
            <Tr key={row.id} onClick={() => choose(row)} cursor="pointer">
              <Td>{row.apartmentId ?? row.householdId ?? '—'}</Td>
              <Td>{row.feeTypeId}</Td>
              <Td>{row.quantity}</Td>
              <Td>{formatVnd(row.unitPrice)}</Td>
              <Td>{formatVnd(row.amountDue)}</Td>
              <Td>{formatVnd(row.amountPaid)}</Td>
              <Td>{formatEnumLabel(row.status)}</Td>
            </Tr>
          ))}
        </Tbody>
      </Table>
      <Box mt={3}>
        <Button size="sm" mr={2} isDisabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>Trước</Button>
        <Button size="sm" isDisabled={(query.data?.totalPages || 1) <= page + 1} onClick={() => setPage((p) => p + 1)}>Sau</Button>
      </Box>
      {(selected || !onSelect) && <ObligationDetail obligation={selected} />}
    </Box>
  );
}
