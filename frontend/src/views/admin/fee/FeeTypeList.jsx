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
import ConfirmModal from 'components/modals/ConfirmModal';
import { getPageRange } from 'services/pagination';
import { parseApiError } from 'services/apiErrors';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { useFeeTypeMutations, useFeeTypesQuery } from 'hooks/admin/useAdminFee';
import FeeTypeModal from './FeeTypeModal';

export default function FeeTypeList({ canWrite = false }) {
  const [params, setParams] = useState({ page: 0, size: 20 });
  const [nameInput, setNameInput] = useState('');
  const [calcMethodFilter, setCalcMethodFilter] = useState('');
  const [activeFilter, setActiveFilter] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [deactivating, setDeactivating] = useState(null);
  const [formError, setFormError] = useState(null);
  const [actionError, setActionError] = useState(null);
  const query = useFeeTypesQuery(params);
  const mutations = useFeeTypeMutations();
  const rows = query.data?.content || [];
  const pageRange = getPageRange(query.data || { page: params.page, size: params.size });

  const openCreate = () => {
    setEditing(null);
    setFormError(null);
    setModalOpen(true);
  };
  const openEdit = (row) => {
    setEditing(row);
    setFormError(null);
    setModalOpen(true);
  };
  const applyFilters = (event) => {
    event.preventDefault();
    setParams((current) => ({
      ...current,
      page: 0,
      name: nameInput.trim() || undefined,
      calcMethod: calcMethodFilter || undefined,
      active: activeFilter === '' ? undefined : activeFilter === 'true',
    }));
  };

  const handleSave = async (payload) => {
    setFormError(null);
    try {
      if (editing?.id) {
        await mutations.update.mutateAsync({ id: editing.id, payload });
      } else {
        await mutations.create.mutateAsync(payload);
      }
      setModalOpen(false);
    } catch (error) {
      setFormError(parseApiError(error));
    }
  };

  const handleDeactivate = async () => {
    if (!deactivating) return;
    setActionError(null);
    try {
      await mutations.deactivate.mutateAsync({ id: deactivating.id });
      setDeactivating(null);
    } catch (error) {
      setActionError(parseApiError(error).message);
    }
  };

  if (query.isLoading) return <Spinner aria-label="Đang tải loại phí" />;
  if (query.isError) {
    return <Alert status="error">{parseApiError(query.error).message || 'Không tải được danh sách loại phí.'}</Alert>;
  }

  return (
    <Box>
      <form onSubmit={applyFilters}>
        <HStack mb={4} align="end" wrap="wrap">
          <Input
            aria-label="Tên loại phí"
            placeholder="Tìm theo tên"
            value={nameInput}
            onChange={(event) => setNameInput(event.target.value)}
            maxW="260px"
          />
          <Select
            name="calcMethod"
            aria-label="Lọc cách tính"
            maxW="220px"
            value={calcMethodFilter}
            onChange={(event) => setCalcMethodFilter(event.target.value)}
          >
            <option value="">Tất cả cách tính</option>
            {['PER_M2', 'PER_VEHICLE', 'IMPORTED', 'VOLUNTARY'].map((method) => (
              <option key={method} value={method}>{formatEnumLabel(method)}</option>
            ))}
          </Select>
          <Select
            name="active"
            aria-label="Lọc trạng thái loại phí"
            maxW="220px"
            value={activeFilter}
            onChange={(event) => setActiveFilter(event.target.value)}
          >
            <option value="">Tất cả trạng thái</option>
            <option value="true">Đang hoạt động</option>
            <option value="false">Ngừng hoạt động</option>
          </Select>
          <Button type="submit">Lọc</Button>
          {canWrite && <Button onClick={openCreate}>Tạo loại phí</Button>}
        </HStack>
      </form>
      {actionError && <Alert status="error" mb={3}>{actionError}</Alert>}
      <Table variant="simple">
        <Thead>
          <Tr>
            <Th>Tên</Th><Th>Cách tính</Th><Th>Đơn giá</Th><Th>Trạng thái</Th>
            {canWrite && <Th>Thao tác</Th>}
          </Tr>
        </Thead>
        <Tbody>
          {rows.length === 0 && (
            <Tr><Td colSpan={canWrite ? 5 : 4}>Chưa có loại phí nào</Td></Tr>
          )}
          {rows.map((row) => (
            <Tr key={row.id}>
              <Td>{row.name}</Td>
              <Td>{formatEnumLabel(row.calcMethod)}</Td>
              <Td>{formatVnd(row.unitPrice)}</Td>
              <Td>{row.isActive ? 'Đang hoạt động' : 'Ngừng hoạt động'}</Td>
              {canWrite && (
                <Td>
                  <Button size="sm" mr={2} onClick={() => openEdit(row)}>Sửa</Button>
                  {row.isActive && (
                    <Button size="sm" colorScheme="red" onClick={() => setDeactivating(row)}>
                      Vô hiệu hóa
                    </Button>
                  )}
                </Td>
              )}
            </Tr>
          ))}
        </Tbody>
      </Table>
      <HStack mt={3}>
        <Button size="sm" isDisabled={params.page === 0} onClick={() => setParams((p) => ({ ...p, page: p.page - 1 }))}>
          Trước
        </Button>
        <Text aria-live="polite">
          {pageRange.from}–{pageRange.to} / {query.data?.totalElements || 0}
        </Text>
        <Button size="sm" isDisabled={(query.data?.totalPages || 0) <= params.page + 1} onClick={() => setParams((p) => ({ ...p, page: p.page + 1 }))}>
          Sau
        </Button>
      </HStack>
      {canWrite && (
        <>
          <FeeTypeModal
            key={`${editing?.id ?? 'new'}-${modalOpen}`}
            isOpen={modalOpen}
            onClose={() => setModalOpen(false)}
            initialValues={editing || {}}
            onSave={handleSave}
            isSaving={mutations.create.isPending || mutations.update.isPending}
            serverErrors={formError}
          />
          <ConfirmModal
            isOpen={Boolean(deactivating)}
            onClose={() => setDeactivating(null)}
            title="Ngừng hoạt động loại phí"
            message={`Ngừng thu loại phí “${deactivating?.name || ''}”? Loại phí không bị xóa.`}
            confirmLabel="Ngừng hoạt động"
            cancelLabel="Hủy"
            onConfirm={handleDeactivate}
            isConfirming={mutations.deactivate.isPending}
            confirmProps={{ colorScheme: 'red' }}
          />
        </>
      )}
    </Box>
  );
}
