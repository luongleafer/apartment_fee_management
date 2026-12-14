import { Button, Flex, useToast } from '@chakra-ui/react';
import * as React from 'react';
import { useDisclosure } from '@chakra-ui/react';
import { useResidenceMutations } from 'hooks/admin/useAdminResidence';
import { getHousehold } from 'services/residenceApi';
import { parseApiError } from 'services/apiErrors';
import { formatDate } from 'utils/formatters';
import ServerTable, { toFormError } from 'components/tables/ServerTable';
import HouseholdModal, { MoveOutHouseholdModal } from './HouseholdModal';
import { HouseholdFilterModal } from './FilterModal';

const EMPTY_HOUSEHOLD = {};

function cellValue(household, accessor) {
  if (accessor === 'moveInDate' || accessor === 'moveOutDate') {
    return household[accessor] ? formatDate(household[accessor]) : '—';
  }
  return household[accessor] ?? '';
}

export default function HouseholdTable({
  columnsConfig = [],
  tableData = [],
  pageMeta,
  queryLoading = false,
  queryError = null,
  canWrite = false,
  currentFilters = {},
  onParamsChange,
  onFilterChange,
}) {
  const mutations = useResidenceMutations();
  const toast = useToast();
  const [mode, setMode] = React.useState('');
  const [selected, setSelected] = React.useState(null);
  const [detailError, setDetailError] = React.useState(null);
  const householdModal = useDisclosure();
  const filterModal = useDisclosure();
  const moveOutModal = useDisclosure();

  const handleParams = (partial) => {
    if (partial.keyword !== undefined) {
      onFilterChange?.({ keyword: partial.keyword, page: 0 });
    } else {
      onParamsChange?.(partial);
    }
  };

  const handleFilterSuccess = (filters = {}) => {
    onFilterChange?.({
      keyword: filters.keyword || '',
      apartmentId: filters.apartmentId || '',
      page: 0,
    });
  };

  const openCreate = () => {
    setMode('create');
    setSelected(null);
    householdModal.onOpen();
  };

  const openWithDetail = async (household, nextMode) => {
    try {
      const detail = await getHousehold(household.id);
      setDetailError(null);
      setSelected(detail || household);
      setMode(nextMode);
      householdModal.onOpen();
    } catch (error) {
      const parsed = parseApiError(error);
      setDetailError(error);
      toast({
        title: 'Thất bại!',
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
        await mutations.createHousehold.mutateAsync({
          apartmentId: formData.apartmentId,
          moveInDate: formData.moveInDate,
          headResident: {
            fullName: formData.headFullName?.trim(),
            dateOfBirth: formData.headDateOfBirth,
            gender: formData.headGender?.trim(),
            idNumber: formData.headIdNumber?.trim() || '',
            relationToHead: 'HEAD',
            residenceType: formData.headResidenceType,
          },
        });
      } else if (mode === 'edit') {
        await mutations.updateHousehold.mutateAsync({
          id: selected.id,
          payload: {
            apartmentId: formData.apartmentId,
            moveInDate: formData.moveInDate,
            moveOutDate: formData.moveOutDate || null,
          },
        });
      }
      return null;
    } catch (error) {
      return toFormError(error);
    }
  };

  const handleMoveOut = async ({ moveOutDate }) => {
    try {
      await mutations.moveOutHousehold.mutateAsync({
        id: selected.id,
        payload: { moveOutDate },
      });
      return null;
    } catch (error) {
      return toFormError(error);
    }
  };

  return (
    <>
      <ServerTable
        title="Hộ gia đình"
        columnsConfig={columnsConfig}
        tableData={tableData}
        pageMeta={pageMeta}
        queryLoading={queryLoading}
        queryError={detailError || queryError}
        emptyText="Không tìm thấy hộ gia đình nào."
        searchLabel="Tìm kiếm hộ gia đình"
        searchPlaceholder="Tìm kiếm theo căn hộ hoặc hộ gia đình"
        onSearch={handleParams}
        createLabel={canWrite ? 'Hộ gia đình mới' : undefined}
        onCreate={openCreate}
        onFilter={filterModal.onOpen}
        formatCell={cellValue}
        renderActions={(row) => (
          <Flex gap="4px" flexWrap="wrap">
            <Button size="xs" variant="ghost" onClick={() => openWithDetail(row, 'view')}>
              Xem
            </Button>
            {canWrite && (
              <>
                <Button size="xs" variant="ghost" onClick={() => openWithDetail(row, 'edit')}>
                  Sửa
                </Button>
                <Button
                  size="xs"
                  variant="ghost"
                  onClick={() => {
                    setSelected(row);
                    moveOutModal.onOpen();
                  }}
                >
                  Chuyển đi
                </Button>
              </>
            )}
          </Flex>
        )}
      />
      <HouseholdModal
        isOpen={householdModal.isOpen}
        onClose={householdModal.onClose}
        mode={mode}
        householdData={selected || EMPTY_HOUSEHOLD}
        onSubmit={handleSubmit}
      />
      <MoveOutHouseholdModal
        isOpen={moveOutModal.isOpen}
        onClose={moveOutModal.onClose}
        householdData={selected || EMPTY_HOUSEHOLD}
        onSubmit={handleMoveOut}
      />
      <HouseholdFilterModal
        key={String(filterModal.isOpen)}
        isOpen={filterModal.isOpen}
        onClose={filterModal.onClose}
        onFilterSuccess={handleFilterSuccess}
        initialValues={{
          keyword: currentFilters.keyword || '',
          apartmentId: currentFilters.apartmentId || '',
        }}
      />
    </>
  );
}
