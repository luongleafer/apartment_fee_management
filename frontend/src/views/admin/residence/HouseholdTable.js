import { Button, Flex, useToast } from '@chakra-ui/react';
import * as React from 'react';
import { useDisclosure } from '@chakra-ui/react';
import { useResidenceMutations } from 'hooks/admin/useAdminResidence';
import { getHousehold } from 'services/residenceApi';
import { parseApiError } from 'services/apiErrors';
import { formatDate } from 'utils/formatters';
import ServerTable, { toFormError } from 'components/tables/ServerTable';
import HouseholdModal, { MoveOutHouseholdModal, mapHouseholdServerField } from './HouseholdModal';
import { HouseholdFilterModal } from './FilterModal';

const EMPTY_HOUSEHOLD = {};

function cellValue(household, accessor) {
  if (accessor === 'moveInDate' || accessor === 'moveOutDate') {
    return household[accessor] ? formatDate(household[accessor]) : '—';
  }
  if (accessor === 'head') return household.head?.fullName ?? '—';
  if (accessor === 'apartmentCode') return household.apartmentCode ?? household.apartmentId ?? '';
  return household[accessor] ?? '';
}

const tempInput = (formData, prefix) =>
  formData[`${prefix}TempToDate`]
    ? {
        ...(formData[`${prefix}TempFromDate`] ? { fromDate: formData[`${prefix}TempFromDate`] } : {}),
        toDate: formData[`${prefix}TempToDate`],
        ...(formData[`${prefix}TempReason`]?.trim() ? { reason: formData[`${prefix}TempReason`].trim() } : {}),
      }
    : undefined;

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
      active: filters.active === 'None' || filters.active === '' || filters.active === undefined ? '' : filters.active,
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
        const head = formData.headMode === 'existing'
          ? {
              residentId: Number(formData.headExistingResidentId),
              ...(formData.headExistingResidenceType ? { residenceType: formData.headExistingResidenceType } : {}),
              ...(formData.headExistingResidenceType === 'TEMPORARY' && tempInput(formData, 'head')
                ? { temporaryResidence: tempInput(formData, 'head') }
                : {}),
              ...(formData.newHeadResidentId?.trim()
                ? {
                    newHead: {
                      residentId: Number(formData.newHeadResidentId),
                      relations: (formData.newHeadRelations || []).map((r) => ({
                        residentId: Number(r.residentId),
                        relationToHead: r.relationToHead,
                      })),
                    },
                  }
                : {}),
            }
          : {
              fullName: formData.headFullName?.trim(),
              dateOfBirth: formData.headDateOfBirth,
              gender: formData.headGender,
              idNumber: formData.headIdNumber?.trim() || '',
              residenceType: formData.headResidenceType,
              ...(formData.headResidenceType === 'TEMPORARY' && tempInput(formData, 'head')
                ? { temporaryResidence: tempInput(formData, 'head') }
                : {}),
            };
        await mutations.createHousehold.mutateAsync({
          apartmentId: formData.apartmentId,
          moveInDate: formData.moveInDate,
          ...(formData.note?.trim() ? { note: formData.note.trim() } : {}),
          head,
        });
      } else if (mode === 'edit') {
        await mutations.updateHousehold.mutateAsync({
          id: selected.id,
          payload: { moveInDate: formData.moveInDate },
        });
      }
      return null;
    } catch (error) {
      return toFormError(error, (field) => mapHouseholdServerField(field, formData.headMode) !== null);
    }
  };

  const handleMoveOut = async ({ moveOutDate, note }) => {
    try {
      await mutations.moveOutHousehold.mutateAsync({
        id: selected.id,
        payload: { moveOutDate, ...(note ? { note } : {}) },
      });
      return null;
    } catch (error) {
      return toFormError(error, (field) => ['moveOutDate', 'note'].includes(field));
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
          active: currentFilters.active === true || currentFilters.active === 'true' ? 'true' : currentFilters.active === false || currentFilters.active === 'false' ? 'false' : 'None',
        }}
      />
    </>
  );
}
