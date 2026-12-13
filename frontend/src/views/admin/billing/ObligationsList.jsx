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
  if (query.isError) return <Text color="red.500">Failed to load obligations.</Text>;

  return (
    <Box>
      <Select
        aria-label="Status filter" placeholder="All statuses" value={status} mb={3} maxW="240px"
        onChange={(e) => { setStatus(e.target.value); setPage(0); }}
      >
        <option value="UNPAID">UNPAID</option>
        <option value="PARTIAL">PARTIAL</option>
        <option value="PAID">PAID</option>
      </Select>
      <Table variant="simple">
        <Thead>
          <Tr>
            <Th>Apartment ID</Th><Th>Fee Type ID</Th><Th>Quantity</Th><Th>Unit Price</Th><Th>Amount Due</Th><Th>Amount Paid</Th><Th>Status</Th>
          </Tr>
        </Thead>
        <Tbody>
          {rows.length === 0 && <Tr><Td colSpan={7}>No obligations</Td></Tr>}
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
        <Button size="sm" mr={2} isDisabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>Previous</Button>
        <Button size="sm" isDisabled={(query.data?.totalPages || 1) <= page + 1} onClick={() => setPage((p) => p + 1)}>Next</Button>
      </Box>
      {(selected || !onSelect) && <ObligationDetail obligation={selected} />}
    </Box>
  );
}
