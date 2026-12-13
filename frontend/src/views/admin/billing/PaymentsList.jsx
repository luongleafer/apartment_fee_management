import React, { useState } from 'react';
import {
  Box, Button, Spinner, Table, Tbody, Td, Text, Th, Thead, Tr,
} from '@chakra-ui/react';
import { formatDateTime, formatEnumLabel, formatVnd } from 'utils/formatters';
import { usePaymentsQuery } from 'hooks/admin/useAdminBilling';

// M4-09 boilerplate.
export default function PaymentsList() {
  const [page, setPage] = useState(0);
  const query = usePaymentsQuery({ page, size: 20 });
  const rows = query.data?.content || [];

  if (query.isLoading) return <Spinner />;
  if (query.isError) return <Text color="red.500">Không tải được danh sách thanh toán.</Text>;

  return (
    <Box>
      <Table variant="simple">
        <Thead>
          <Tr><Th>Mã</Th><Th>Số tiền</Th><Th>Phương thức</Th><Th>Thời gian thanh toán</Th><Th>Trạng thái</Th><Th>Người thu tiền</Th></Tr>
        </Thead>
        <Tbody>
          {rows.length === 0 && <Tr><Td colSpan={6}>Chưa có thanh toán nào</Td></Tr>}
          {rows.map((row) => (
            <Tr key={row.id}>
              <Td>{row.id}</Td>
              <Td>{formatVnd(row.amount)}</Td>
              <Td>{formatEnumLabel(row.method)}</Td>
              <Td>{formatDateTime(row.paidAt)}</Td>
              <Td>{formatEnumLabel(row.status)}</Td>
              <Td>{row.collectedBy}</Td>
            </Tr>
          ))}
        </Tbody>
      </Table>
      <Box mt={3}>
        <Button size="sm" mr={2} isDisabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>Trước</Button>
        <Button size="sm" isDisabled={(query.data?.totalPages || 1) <= page + 1} onClick={() => setPage((p) => p + 1)}>Sau</Button>
      </Box>
    </Box>
  );
}
