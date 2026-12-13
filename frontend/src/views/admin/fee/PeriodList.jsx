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
  if (query.isError) return <Text color="red.500">Không tải được danh sách đợt thu.</Text>;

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
      {canWrite && <Button onClick={openCreate} mb={3}>Tạo mới</Button>}
      <Table variant="simple">
        <Thead>
          <Tr>
            <Th>Tên</Th><Th>Loại</Th><Th>Ngày bắt đầu</Th><Th>Ngày kết thúc</Th><Th>Hạn nộp</Th><Th>Trạng thái</Th>
            {canWrite && <Th>Thao tác</Th>}
          </Tr>
        </Thead>
        <Tbody>
          {rows.length === 0 && <Tr><Td colSpan={canWrite ? 7 : 6}>Chưa có đợt thu nào</Td></Tr>}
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
                    <Button size="sm" onClick={() => openEdit(row)}>Sửa</Button>
                  )}
                </Td>
              )}
            </Tr>
          ))}
        </Tbody>
      </Table>
      <Box mt={3}>
        <Button size="sm" mr={2} isDisabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>Trước</Button>
        <Button size="sm" isDisabled={(query.data?.totalPages || 1) <= page + 1} onClick={() => setPage((p) => p + 1)}>Sau</Button>
      </Box>

      {selectedId !== null && detailPeriod && (
        <Box mt={6}>
          <Heading size="md">{detailPeriod.name}</Heading>
          <Table variant="simple" mt={3}>
            <Thead><Tr><Th>Mã loại phí</Th><Th>Đơn giá ghi đè</Th></Tr></Thead>
            <Tbody>
              {detailFees.length === 0 && <Tr><Td colSpan={2}>Chưa có phí trong đợt thu</Td></Tr>}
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
