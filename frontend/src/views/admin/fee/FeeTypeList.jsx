import React, { useState } from 'react';
import {
  Box, Button, Spinner, Table, Tbody, Td, Th, Thead, Tr, Text,
} from '@chakra-ui/react';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { useFeeTypeMutations, useFeeTypesQuery } from 'hooks/admin/useAdminFee';
import FeeTypeModal from './FeeTypeModal';

// M3-01/M3-02 boilerplate. canWrite is prop-driven (M3-06 gating, default hidden).
export default function FeeTypeList({ canWrite = false }) {
  const [page, setPage] = useState(0);
  const [size] = useState(20);
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const query = useFeeTypesQuery({ page, size });
  const mutations = useFeeTypeMutations();
  const rows = query.data?.content || [];

  const openCreate = () => { setEditing(null); setModalOpen(true); };
  const openEdit = (row) => { setEditing(row); setModalOpen(true); };

  const handleSave = async (payload) => {
    try {
      if (editing?.id) {
        await mutations.update.mutateAsync({ id: editing.id, payload });
      } else {
        await mutations.create.mutateAsync(payload);
      }
      setModalOpen(false);
    } catch {
      // Server errors surfaced via FormErrors in integration; keep modal open.
    }
  };

  const handleDeactivate = async (row) => {
    try {
      await mutations.deactivate.mutateAsync({ id: row.id, current: row });
    } catch {
      // surfaced by parent/integration
    }
  };

  if (query.isLoading) return <Spinner />;
  if (query.isError) return <Text color="red.500">Không tải được danh sách loại phí.</Text>;

  return (
    <Box>
      {canWrite && <Button onClick={openCreate} mb={3}>Tạo mới</Button>}
      <Table variant="simple">
        <Thead>
          <Tr>
            <Th>Tên</Th><Th>Loại</Th><Th>Cách tính</Th><Th>Đơn giá</Th><Th>Đang hoạt động</Th>
            {canWrite && <Th>Thao tác</Th>}
          </Tr>
        </Thead>
        <Tbody>
          {rows.length === 0 && (
            <Tr><Td colSpan={canWrite ? 6 : 5}>Chưa có loại phí nào</Td></Tr>
          )}
          {rows.map((row) => (
            <Tr key={row.id}>
              <Td>{row.name}</Td>
              <Td>{formatEnumLabel(row.category)}</Td>
              <Td>{formatEnumLabel(row.calcMethod)}</Td>
              <Td>{formatVnd(row.unitPrice)}</Td>
              <Td>{row.active ? 'Có' : 'Không'}</Td>
              {canWrite && (
                <Td>
                  <Button size="sm" mr={2} onClick={() => openEdit(row)}>Sửa</Button>
                  <Button size="sm" onClick={() => handleDeactivate(row)}>Vô hiệu hóa</Button>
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
      {canWrite && (
        <FeeTypeModal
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
