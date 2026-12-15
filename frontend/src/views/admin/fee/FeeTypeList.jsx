import React, { useState } from 'react';
import { Alert, Box, Button, Flex, useDisclosure } from '@chakra-ui/react';
import ConfirmModal from 'components/modals/ConfirmModal';
import ServerTable from 'components/tables/ServerTable';
import { parseApiError } from 'services/apiErrors';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { useFeeTypeMutations, useFeeTypesQuery } from 'hooks/admin/useAdminFee';
import FeeTypeModal from './FeeTypeModal';
import { FeeTypeFilterModal } from './FilterModal';
import { feeTypeColumns } from './ColumnsData';

export default function FeeTypeList({ canWrite = false }) {
  const [params, setParams] = useState({ page: 0, size: 20 });
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [deactivating, setDeactivating] = useState(null);
  const [formError, setFormError] = useState(null);
  const [actionError, setActionError] = useState(null);
  const filterModal = useDisclosure();
  const query = useFeeTypesQuery(params);
  const mutations = useFeeTypeMutations();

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

  const handleSearch = ({ keyword, page }) =>
    setParams((current) => ({
      ...current,
      page: page ?? 0,
      // GET /fee-types filters by `name`, never `keyword`.
      name: keyword?.trim() || undefined,
    }));

  const handlePageChange = (page) =>
    setParams((current) => ({ ...current, page }));

  // Merge into current params so the name search filter survives; pick only
  // known keys (the modal also sends filterLogic, which is never forwarded).
  const handleFilterSuccess = (values = {}) =>
    setParams((current) => ({
      ...current,
      page: 0,
      calcMethod: values.calcMethod || undefined,
      active: values.active === undefined ? undefined : values.active === 'true',
    }));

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

  const formatCell = (row, accessor) => {
    switch (accessor) {
      case 'name':
        return row.name ?? '';
      case 'calcMethod':
        return formatEnumLabel(row.calcMethod);
      case 'unitPrice':
        return formatVnd(row.unitPrice);
      case 'isActive':
        return row.isActive ? 'Đang hoạt động' : 'Ngừng hoạt động';
      default:
        return row[accessor] ?? '';
    }
  };

  return (
    <Box>
      {actionError && (
        <Alert status="error" mb={3}>
          {actionError}
        </Alert>
      )}
      <ServerTable
        title="Loại phí"
        columnsConfig={feeTypeColumns}
        tableData={query.data?.content || []}
        pageMeta={query.data}
        queryLoading={query.isLoading}
        queryError={query.error}
        emptyText="Chưa có loại phí nào"
        searchLabel="Tên loại phí"
        searchPlaceholder="Tìm theo tên"
        onSearch={handleSearch}
        onPageChange={handlePageChange}
        createLabel={canWrite ? 'Tạo loại phí' : undefined}
        onCreate={openCreate}
        onFilter={filterModal.onOpen}
        formatCell={formatCell}
        renderActions={
          canWrite
            ? (row) => (
                <Flex gap="4px" flexWrap="wrap">
                  <Button size="sm" onClick={() => openEdit(row)}>
                    Sửa
                  </Button>
                  {row.isActive && (
                    <Button
                      size="sm"
                      colorScheme="red"
                      onClick={() => setDeactivating(row)}
                    >
                      Vô hiệu hóa
                    </Button>
                  )}
                </Flex>
              )
            : undefined
        }
      />
      <FeeTypeFilterModal
        key={String(filterModal.isOpen)}
        isOpen={filterModal.isOpen}
        onClose={filterModal.onClose}
        onFilterSuccess={handleFilterSuccess}
        initialValues={{
          calcMethod: params.calcMethod ?? 'None',
          active: params.active === undefined ? 'None' : String(params.active),
        }}
      />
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
