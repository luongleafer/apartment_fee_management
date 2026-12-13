import { Button, Flex, useDisclosure, useToast } from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import { useResidenceMutations } from 'hooks/admin/useAdminResidence';
import {
  exportResidents,
  getResident,
  listResidenceChanges,
  parseExportError,
} from 'services/residenceApi';
import { parseApiError } from 'services/apiErrors';
import { saveBlobAsFile } from 'utils/download';
import { formatDate, formatEnumLabel } from 'utils/formatters';
import ServerTable, { toFormError } from './ServerTable';
import ResidentModal, { ResidenceChangeModal } from './ResidentModal';
import { ResidentFilterModal } from './FilterModal';

const EMPTY_RESIDENT = {};

function cellValue(resident, accessor) {
  if (accessor === 'dateOfBirth') {
    return resident[accessor] ? formatDate(resident[accessor]) : '';
  }
  if (
    accessor === 'relationToHead' ||
    accessor === 'residenceType' ||
    accessor === 'status'
  ) {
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
  const [isExporting, setIsExporting] = React.useState(false);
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
      status: filters.status || '',
      residenceType: filters.residenceType || '',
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
        title: 'Failed!',
        description: parsed.message,
        status: 'error',
        duration: 3000,
        isClosable: true,
      });
    }
  };

  const handleExport = async () => {
    setIsExporting(true);
    try {
      const { blob, filename } = await exportResidents(currentFilters);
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

  const residentPayload = (formData) => ({
    fullName: formData.fullName?.trim(),
    dateOfBirth: formData.dateOfBirth,
    gender: formData.gender?.trim(),
    // Empty idNumber stays '' here; residenceApi sends it as null.
    idNumber: formData.idNumber?.trim() || '',
    relationToHead: formData.relationToHead,
    residenceType: formData.residenceType,
  });

  const handleSubmit = async (formData) => {
    try {
      if (mode === 'create') {
        await mutations.createResident.mutateAsync({
          householdId: toNumberOrUndefined(formData.householdId),
          payload: residentPayload(formData),
        });
      } else if (mode === 'edit') {
        // householdId is deliberately NOT included (transfer via changes);
        // residenceApi.updateResident whitelists it out as well.
        await mutations.updateResident.mutateAsync({
          id: selected.id,
          payload: residentPayload(formData),
        });
      }
      return null;
    } catch (error) {
      return toFormError(error);
    }
  };

  const reopenDetailRef = React.useRef(false);

  const handleChangeSubmit = async (formData) => {
    try {
      await mutations.createChange.mutateAsync({
        residentId: selected.id,
        payload: {
          type: formData.type,
          householdId: toNumberOrUndefined(formData.householdId),
          fromHouseholdId: toNumberOrUndefined(formData.fromHouseholdId),
          previousHeadId: toNumberOrUndefined(formData.previousHeadId),
          relationToHead: formData.relationToHead || undefined,
          changeDate: formData.changeDate,
          note: formData.note?.trim() || undefined,
          newHeadId: toNumberOrUndefined(formData.newHeadId),
        },
      });
      // Reopen the resident detail (with refreshed history) once the
      // change modal closes — avoids stacked modals.
      reopenDetailRef.current = true;
      return null;
    } catch (error) {
      return toFormError(error);
    }
  };

  const openAddChange = () => {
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
        title="Residents"
        columnsConfig={columnsConfig}
        tableData={tableData}
        pageMeta={pageMeta}
        queryLoading={queryLoading}
        queryError={detailError || queryError}
        emptyText="No residents found."
        searchLabel="Search residents"
        searchPlaceholder="Search by full name or CCCD"
        onSearch={handleParams}
        createLabel={canWrite ? 'New Resident' : undefined}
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
            {canWrite && (
              <Button size="xs" variant="ghost" onClick={() => openWithDetail(row, 'edit')}>
                Edit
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
          status: currentFilters.status || '',
          residenceType: currentFilters.residenceType || '',
        }}
      />
    </>
  );
}
