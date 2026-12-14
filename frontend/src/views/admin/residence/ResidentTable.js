import { Button, Flex, useDisclosure, useToast } from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import { useResidenceMutations } from 'hooks/admin/useAdminResidence';
import { useBlobExport } from 'hooks/useBlobExport';
import {
  exportResidents,
  getHousehold,
  getResident,
  listResidenceChanges,
} from 'services/residenceApi';
import { parseApiError } from 'services/apiErrors';
import { formatDate, formatEnumLabel, RESIDENT_LABELS } from 'utils/formatters';
import ServerTable, { toFormError } from 'components/tables/ServerTable';
import ResidentModal, {
  ResidenceChangeModal,
  mapResidentServerField,
  mapResidenceChangeServerField,
} from './ResidentModal';
import { ResidentFilterModal } from './FilterModal';

const EMPTY_RESIDENT = {};

function cellValue(resident, accessor) {
  if (accessor === 'dateOfBirth') {
    return resident[accessor] ? formatDate(resident[accessor]) : '';
  }
  if (accessor === 'status') return formatEnumLabel(resident[accessor], RESIDENT_LABELS);
  if (accessor === 'relationToHead' || accessor === 'residenceType') {
    return formatEnumLabel(resident[accessor]);
  }
  return resident[accessor] ?? '';
}

const toNumberOrUndefined = (value) => {
  if (value === '' || value === null || value === undefined) return undefined;
  const number = Number(value);
  return Number.isNaN(number) ? value : number;
};

export default function ResidentTable({
  columnsConfig = [],
  tableData = [],
  pageMeta,
  queryLoading = false,
  queryError = null,
  canWrite = false,
  canExport = false,
  householdOptions = [],
  currentFilters = {},
  onParamsChange,
  onFilterChange,
}) {
  const mutations = useResidenceMutations();
  const toast = useToast();
  const [mode, setMode] = React.useState('');
  const [selected, setSelected] = React.useState(null);
  const [changes, setChanges] = React.useState([]);
  const [detailError, setDetailError] = React.useState(null);
  const { isExporting, runBlobExport } = useBlobExport();
  const residentModal = useDisclosure();
  const changeModal = useDisclosure();
  const filterModal = useDisclosure();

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
      householdId: filters.householdId || '',
      apartmentId: filters.apartmentId || '',
      status: filters.status === 'None' ? '' : filters.status || '',
      residenceType: filters.residenceType === 'None' ? '' : filters.residenceType || '',
      page: 0,
    });
  };

  const openCreate = () => {
    setMode('create');
    setSelected(null);
    setChanges([]);
    residentModal.onOpen();
  };

  const openWithDetail = async (resident, nextMode) => {
    try {
      const detail = await getResident(resident.id);
      setDetailError(null);
      setSelected(detail || resident);
      setMode(nextMode);
      if (nextMode === 'view') {
        try {
          const history = await listResidenceChanges(resident.id);
          setChanges(Array.isArray(history) ? history : history?.content || []);
        } catch {
          setChanges([]);
        }
      } else {
        setChanges([]);
      }
      residentModal.onOpen();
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

  const handleExport = () =>
    runBlobExport(() => exportResidents(currentFilters));

  const tempInput = (formData) =>
    formData.tempToDate
      ? {
          ...(formData.tempFromDate ? { fromDate: formData.tempFromDate } : {}),
          toDate: formData.tempToDate,
          ...(formData.tempReason?.trim() ? { reason: formData.tempReason.trim() } : {}),
        }
      : undefined;

  const handleSubmit = async (formData) => {
    try {
      if (mode === 'create') {
        let payload;
        if (formData.createMode === 'existing') {
          payload = {
            residentId: Number(formData.residentId),
            relationToHead: formData.relationToHead,
            residenceType: formData.residenceType,
            changeType: 'MOVE_IN',
            changeDate: formData.changeDate,
            ...(formData.note?.trim() ? { note: formData.note.trim() } : {}),
            ...(formData.residenceType === 'TEMPORARY' && tempInput(formData) ? { temporaryResidence: tempInput(formData) } : {}),
          };
        } else {
          payload = {
            fullName: formData.fullName?.trim(),
            dateOfBirth: formData.dateOfBirth,
            gender: formData.gender,
            idNumber: formData.idNumber?.trim() || '',
            relationToHead: formData.relationToHead,
            residenceType: formData.residenceType,
            changeType: formData.changeType,
            ...(formData.changeType === 'MOVE_IN' ? { changeDate: formData.changeDate } : {}),
            ...(formData.note?.trim() ? { note: formData.note.trim() } : {}),
            ...(formData.residenceType === 'TEMPORARY' && tempInput(formData) ? { temporaryResidence: tempInput(formData) } : {}),
          };
        }
        await mutations.createResident.mutateAsync({
          householdId: toNumberOrUndefined(formData.householdId),
          payload,
        });
      } else if (mode === 'edit') {
        // Exactly 5 fields; residenceType/householdId NEVER sent.
        await mutations.updateResident.mutateAsync({
          id: selected.id,
          payload: {
            fullName: formData.fullName?.trim(),
            dateOfBirth: formData.dateOfBirth,
            gender: formData.gender,
            idNumber: formData.idNumber?.trim() || '',
            relationToHead: formData.relationToHead,
          },
        });
      }
      return null;
    } catch (error) {
      return toFormError(error, (field) => mapResidentServerField(field, mode, formData.createMode) !== null);
    }
  };

  const reopenDetailRef = React.useRef(false);

  const [householdMembers, setHouseholdMembers] = React.useState([]);

  const handleChangeSubmit = async (formData) => {
    try {
      const relationsOf = (rows) => (rows || []).map((r) => ({
        residentId: toNumberOrUndefined(r.residentId),
        relationToHead: r.relationToHead,
      }));
      const payload = {
        type: formData.type,
        changeDate: formData.changeDate,
        ...(formData.note?.trim() ? { note: formData.note.trim() } : {}),
      };
      if (formData.type === 'TRANSFER') {
        payload.toHouseholdId = toNumberOrUndefined(formData.toHouseholdId);
        payload.relationToHead = formData.relationToHead || undefined;
      }
      if (formData.type === 'HEAD_CHANGE') {
        payload.relations = relationsOf(formData.relations);
      } else if (formData.newHeadResidentId) {
        payload.newHead = {
          residentId: toNumberOrUndefined(formData.newHeadResidentId),
          relations: relationsOf(formData.newHeadRelations),
        };
      }
      await mutations.createChange.mutateAsync({
        // HEAD_CHANGE: path id is the NEW head (NEW contract); other types
        // post against the selected resident.
        residentId: formData.type === 'HEAD_CHANGE'
          ? toNumberOrUndefined(formData.newHeadResidentId)
          : selected.id,
        payload,
      });
      // Reopen the resident detail (with refreshed history) once the
      // change modal closes — avoids stacked modals.
      reopenDetailRef.current = true;
      return null;
    } catch (error) {
      return toFormError(error, (field) => mapResidenceChangeServerField(field) !== null);
    }
  };

  const openAddChange = async () => {
    // Relations editors are built from the current household members.
    try {
      if (selected?.householdId) {
        const detail = await getHousehold(selected.householdId);
        setHouseholdMembers(Array.isArray(detail?.members) ? detail.members : []);
      } else {
        setHouseholdMembers([]);
      }
    } catch {
      setHouseholdMembers([]);
    }
    residentModal.onClose();
    changeModal.onOpen();
  };

  const handleChangeClose = () => {
    changeModal.onClose();
    if (reopenDetailRef.current && selected) {
      reopenDetailRef.current = false;
      openWithDetail(selected, 'view');
    }
  };

  return (
    <>
      <ServerTable
        title="Nhân khẩu"
        columnsConfig={columnsConfig}
        tableData={tableData}
        pageMeta={pageMeta}
        queryLoading={queryLoading}
        queryError={detailError || queryError}
        emptyText="Không tìm thấy nhân khẩu nào."
        searchLabel="Tìm kiếm nhân khẩu"
        searchPlaceholder="Tìm kiếm theo họ và tên hoặc CCCD"
        onSearch={handleParams}
        createLabel={canWrite ? 'Nhân khẩu mới' : undefined}
        onCreate={openCreate}
        onFilter={filterModal.onOpen}
        headerExtra={
          canExport ? (
            <ActionButton
              variant="whiteBrand"
              onClick={handleExport}
              isDisabled={isExporting}
            >
              Xuất Excel
            </ActionButton>
          ) : undefined
        }
        formatCell={cellValue}
        renderActions={(row) => (
          <Flex gap="4px" flexWrap="wrap">
            <Button size="xs" variant="ghost" onClick={() => openWithDetail(row, 'view')}>
              Xem
            </Button>
            {canWrite && (
              <Button size="xs" variant="ghost" onClick={() => openWithDetail(row, 'edit')}>
                Sửa
              </Button>
            )}
          </Flex>
        )}
      />
      <ResidentModal
        isOpen={residentModal.isOpen}
        onClose={residentModal.onClose}
        mode={mode}
        residentData={selected || EMPTY_RESIDENT}
        householdOptions={householdOptions}
        changes={changes}
        canWrite={canWrite}
        onAddChange={openAddChange}
        onSubmit={handleSubmit}
      />
      <ResidenceChangeModal
        isOpen={changeModal.isOpen}
        onClose={handleChangeClose}
        residentData={selected || EMPTY_RESIDENT}
        householdOptions={householdOptions}
        members={householdMembers}
        onSubmit={handleChangeSubmit}
      />
      <ResidentFilterModal
        key={String(filterModal.isOpen)}
        isOpen={filterModal.isOpen}
        onClose={filterModal.onClose}
        onFilterSuccess={handleFilterSuccess}
        initialValues={{
          keyword: currentFilters.keyword || '',
          householdId: currentFilters.householdId || '',
          apartmentId: currentFilters.apartmentId || '',
          status: currentFilters.status || 'None',
          residenceType: currentFilters.residenceType || 'None',
        }}
      />
    </>
  );
}
