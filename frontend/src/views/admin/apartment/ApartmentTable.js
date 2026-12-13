import { Button, Flex, Text, useDisclosure, useToast } from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import FormErrors from 'components/errors/FormErrors';
import ConfirmModal from 'components/modals/ConfirmModal';
import {
  useApartmentFloorsQuery,
  useApartmentMutations,
  useApartmentOwnerMutations,
} from 'hooks/admin/useAdminApartments';
import { parseApiError } from 'services/apiErrors';
import { exportApartments, getApartment, parseExportError } from 'services/residenceApi';
import { saveBlobAsFile } from 'utils/download';
import { formatEnumLabel } from 'utils/formatters';
import ServerTable, { toFormError } from 'views/admin/residence/ServerTable';
import ApartmentModal from './ApartmentModal';
import ApartmentOwnerModal from './ApartmentOwnerModal';
import ApartmentFilterModal from './FilterModal';

const EMPTY_APARTMENT = {};

function cellValue(apartment, accessor) {
  if (accessor === 'status' || accessor === 'type') {
    return formatEnumLabel(apartment[accessor]) || apartment[accessor] || '';
  }
  // areaM2 renders as-is (server decimal), floor/code plain.
  return apartment[accessor] ?? '';
}

/**
 * Server-paginated apartment list (M2-02/M2-03) on the shared ServerTable:
 * no client slicing/search/sort, no checkbox selection, no batch status,
 * no local row copy. Status is derived server-side and shown read-only.
 * Residents/households live in views/admin/residence (M2-14 separation).
 */
export default function ApartmentTable({
  columnsConfig = [],
  tableData = [],
  pageMeta,
  queryLoading = false,
  queryError = null,
  canWrite = false,
  canExport = false,
  currentFilters = {},
  onParamsChange,
  onFilterChange,
}) {
  const mutations = useApartmentMutations();
  const ownerMutations = useApartmentOwnerMutations();
  const floorsQuery = useApartmentFloorsQuery();
  const toast = useToast();
  const [mode, setMode] = React.useState('');
  const [selected, setSelected] = React.useState(null);
  const [detailError, setDetailError] = React.useState(null);
  const [deleteError, setDeleteError] = React.useState(null);
  const [isDeleting, setIsDeleting] = React.useState(false);
  const [isExporting, setIsExporting] = React.useState(false);
  const apartmentModal = useDisclosure();
  const filterModal = useDisclosure();
  const deleteModal = useDisclosure();
  const ownersModal = useDisclosure();

  const handleParams = (partial) => {
    if (partial.keyword !== undefined) {
      onFilterChange?.({ keyword: partial.keyword, page: 0 });
    } else {
      onParamsChange?.(partial);
    }
  };

  const handleFilterSuccess = (filters = {}) => {
    onFilterChange?.({
      type: filters.type || '',
      status: filters.status || '',
      floor: filters.floor || '',
      page: 0,
    });
  };

  const openCreate = () => {
    setMode('create');
    setSelected(null);
    apartmentModal.onOpen();
  };

  const openWithDetail = async (apartment, nextMode) => {
    try {
      const detail = await getApartment(apartment.id);
      setDetailError(null);
      setSelected(detail || apartment);
      setMode(nextMode);
      apartmentModal.onOpen();
    } catch (error) {
      const parsed = parseApiError(error);
      setDetailError(error);
      toast({
        title: 'Failed!',
        description: parsed.message,
        status: 'error',
        duration: 3000,
        isClosable: true,
      });
    }
  };

  const handleSubmit = async (formData) => {
    try {
      if (mode === 'create') {
        await mutations.create.mutateAsync({
          code: formData.code,
          floor: formData.floor,
          areaM2: formData.areaM2,
          type: formData.type,
        });
      } else if (mode === 'edit') {
        await mutations.update.mutateAsync({
          id: selected.id,
          payload: {
            code: formData.code,
            floor: formData.floor,
            areaM2: formData.areaM2,
            type: formData.type,
          },
        });
      }
      return null;
    } catch (error) {
      return toFormError(error);
    }
  };

  const handleDelete = async () => {
    setIsDeleting(true);
    setDeleteError(null);
    try {
      await mutations.remove.mutateAsync(selected.id);
      deleteModal.onClose();
    } catch (error) {
      // Surface the server message (e.g. 409 has history) and keep the table.
      setDeleteError(parseApiError(error).message);
    } finally {
      setIsDeleting(false);
    }
  };

  const handleExport = async () => {
    setIsExporting(true);
    try {
      const { blob, filename } = await exportApartments(currentFilters);
      saveBlobAsFile(blob, filename);
      toast({
        title: 'Export started',
        description: `Downloading ${filename}`,
        status: 'success',
        duration: 3000,
        isClosable: true,
      });
    } catch (error) {
      const parsed = await parseExportError(error);
      toast({
        title: 'Failed!',
        description: parsed.message,
        status: 'error',
        duration: 3000,
        isClosable: true,
      });
    } finally {
      setIsExporting(false);
    }
  };

  const handleCreateOwner = async ({ apartmentId, payload }) => {
    try {
      await ownerMutations.create.mutateAsync({ apartmentId, payload });
      return null;
    } catch (error) {
      return toFormError(error);
    }
  };

  const handleUpdateOwner = async ({ id, payload }) => {
    try {
      await ownerMutations.update.mutateAsync({ id, payload });
      return null;
    } catch (error) {
      return toFormError(error);
    }
  };

  return (
    <>
      <ServerTable
        title="Apartments"
        columnsConfig={columnsConfig}
        tableData={tableData}
        pageMeta={pageMeta}
        queryLoading={queryLoading}
        queryError={detailError || queryError}
        emptyText="No apartments found."
        searchLabel="Search apartments"
        searchPlaceholder="Search by code"
        onSearch={handleParams}
        createLabel={canWrite ? 'New Apartment' : undefined}
        onCreate={openCreate}
        onFilter={filterModal.onOpen}
        headerExtra={
          canExport ? (
            <ActionButton
              variant="whiteBrand"
              onClick={handleExport}
              isDisabled={isExporting}
            >
              Export Excel
            </ActionButton>
          ) : undefined
        }
        formatCell={cellValue}
        renderActions={(row) => (
          <Flex gap="4px" flexWrap="wrap">
            <Button size="xs" variant="ghost" onClick={() => openWithDetail(row, 'view')}>
              View
            </Button>
            <Button
              size="xs"
              variant="ghost"
              onClick={() => {
                setSelected(row);
                ownersModal.onOpen();
              }}
            >
              Owners
            </Button>
            {canWrite && (
              <>
                <Button size="xs" variant="ghost" onClick={() => openWithDetail(row, 'edit')}>
                  Edit
                </Button>
                <Button
                  size="xs"
                  variant="ghost"
                  onClick={() => {
                    setSelected(row);
                    setDeleteError(null);
                    deleteModal.onOpen();
                  }}
                >
                  Delete
                </Button>
              </>
            )}
          </Flex>
        )}
      />
      <ApartmentModal
        isOpen={apartmentModal.isOpen}
        onClose={apartmentModal.onClose}
        mode={mode}
        apartmentData={selected || EMPTY_APARTMENT}
        onSubmit={handleSubmit}
      />
      <ApartmentOwnerModal
        isOpen={ownersModal.isOpen}
        onClose={ownersModal.onClose}
        apartment={selected}
        canWrite={canWrite}
        onCreate={handleCreateOwner}
        onUpdate={handleUpdateOwner}
      />
      <ApartmentFilterModal
        key={String(filterModal.isOpen)}
        isOpen={filterModal.isOpen}
        onClose={filterModal.onClose}
        onFilterSuccess={handleFilterSuccess}
        floorOptions={floorsQuery.data || []}
        initialValues={{
          type: currentFilters.type || '',
          status: currentFilters.status || '',
          floor: currentFilters.floor || '',
        }}
      />
      <ConfirmModal
        isOpen={deleteModal.isOpen}
        onClose={deleteModal.onClose}
        title="Delete Apartment"
        confirmLabel="Delete"
        onConfirm={handleDelete}
        isConfirming={isDeleting}
      >
        <Flex direction="column" gap="8px">
          <Text fontSize="sm">
            Delete apartment {selected?.code ?? ''}? This cannot be undone for
            apartments with history.
          </Text>
          {deleteError && <FormErrors errors={deleteError} />}
        </Flex>
      </ConfirmModal>
    </>
  );
}
