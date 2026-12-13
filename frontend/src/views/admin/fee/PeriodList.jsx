import React, { useState } from 'react';
import {
  Box, Button, Heading, Spinner, Table, Tbody, Td, Text, Th, Thead, Tr,
} from '@chakra-ui/react';
import { formatDate, formatEnumLabel, formatVnd } from 'utils/formatters';
import { usePeriodMutations, usePeriodQuery, usePeriodsQuery } from 'hooks/admin/useAdminFee';
import PeriodModal from './PeriodModal';

// M3-03/M3-04 boilerplate. Edit shown only for DRAFT periods (display rule;
// server enforcement pending — comment M3-04). Publish/close live in billing.
export default function PeriodList({ canWrite = false }) {
  const [page, setPage] = useState(0);
  const [selectedId, setSelectedId] = useState(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const query = usePeriodsQuery({ page, size: 20 });
  const detail = usePeriodQuery(selectedId);
  const mutations = usePeriodMutations();
  const rows = query.data?.content || [];
  const detailPeriod = detail.data || rows.find((r) => r.id === selectedId) || null;
  const detailFees = detailPeriod?.periodFees || [];

  if (query.isLoading) return <Spinner />;
  if (query.isError) return <Text color="red.500">Failed to load periods.</Text>;

  const openCreate = () => { setEditing(null); setModalOpen(true); };
  const openEdit = (row) => { setEditing(row); setModalOpen(true); };

  const handleSave = async (payload) => {
    try {
      if (editing?.id) await mutations.update.mutateAsync({ id: editing.id, payload });
      else await mutations.create.mutateAsync(payload);
      setModalOpen(false);
    } catch {
      // keep modal open; integration surfaces server errors
    }
  };

  return (
    <Box>
      {canWrite && <Button onClick={openCreate} mb={3}>Create</Button>}
      <Table variant="simple">
        <Thead>
          <Tr>
            <Th>Name</Th><Th>Type</Th><Th>Start Date</Th><Th>End Date</Th><Th>Due Date</Th><Th>Status</Th>
            {canWrite && <Th>Actions</Th>}
          </Tr>
        </Thead>
        <Tbody>
          {rows.length === 0 && <Tr><Td colSpan={canWrite ? 7 : 6}>No periods</Td></Tr>}
          {rows.map((row) => (
            <Tr key={row.id} onClick={() => setSelectedId(row.id)} cursor="pointer">
              <Td>{row.name}</Td>
              <Td>{formatEnumLabel(row.type)}</Td>
              <Td>{formatDate(row.startDate)}</Td>
              <Td>{formatDate(row.endDate)}</Td>
              <Td>{formatDate(row.dueDate)}</Td>
              <Td>{formatEnumLabel(row.status)}</Td>
              {canWrite && (
                <Td onClick={(e) => e.stopPropagation()}>
                  {row.status === 'DRAFT' && (
                    <Button size="sm" onClick={() => openEdit(row)}>Edit</Button>
                  )}
                </Td>
              )}
            </Tr>
          ))}
        </Tbody>
      </Table>
      <Box mt={3}>
        <Button size="sm" mr={2} isDisabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>Previous</Button>
        <Button size="sm" isDisabled={(query.data?.totalPages || 1) <= page + 1} onClick={() => setPage((p) => p + 1)}>Next</Button>
      </Box>

      {selectedId !== null && detailPeriod && (
        <Box mt={6}>
          <Heading size="md">{detailPeriod.name}</Heading>
          <Table variant="simple" mt={3}>
            <Thead><Tr><Th>Fee Type ID</Th><Th>Unit Price Override</Th></Tr></Thead>
            <Tbody>
              {detailFees.length === 0 && <Tr><Td colSpan={2}>No period fees</Td></Tr>}
              {detailFees.map((f, i) => (
                <Tr key={i}>
                  <Td>{f.feeTypeId}</Td>
                  <Td>{f.unitPriceOverride === null || f.unitPriceOverride === undefined ? '—' : formatVnd(f.unitPriceOverride)}</Td>
                </Tr>
              ))}
            </Tbody>
          </Table>
        </Box>
      )}

      {canWrite && (
        <PeriodModal
          isOpen={modalOpen}
          onClose={() => setModalOpen(false)}
          initialValues={editing || {}}
          onSave={handleSave}
          isSaving={mutations.create.isPending || mutations.update.isPending}
        />
      )}
    </Box>
  );
}
