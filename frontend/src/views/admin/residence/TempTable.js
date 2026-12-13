import { Button, Flex, useDisclosure } from '@chakra-ui/react';
import * as React from 'react';
import { useResidenceMutations } from 'hooks/admin/useAdminResidence';
import { formatDate } from 'utils/formatters';
import ServerTable, { toFormError } from 'components/tables/ServerTable';
import TempModal from './TempModal';
import {
  tempAbsenceColumns,
  tempResidenceColumns,
} from './ColumnsData';

function cellValue(row, accessor) {
  if (accessor === 'fromDate' || accessor === 'toDate') {
    return row[accessor] ? formatDate(row[accessor]) : '';
  }
  return row[accessor] ?? '';
}

/**
 * Temporary stays tab: toggles between temp-residences and temp-absences.
 * Both pages come from server queries owned by index.jsx; create goes
 * through TempModal (client date validation, 409 surfaces in the modal).
 */
export default function TempTable({
  residencesPage,
  absencesPage,
  residencesLoading = false,
  absencesLoading = false,
  residencesError = null,
  absencesError = null,
  canWrite = false,
  currentFilters = {},
  onParamsChange,
}) {
  const mutations = useResidenceMutations();
  const [kind, setKind] = React.useState('residence');
  const tempModal = useDisclosure();

  const isAbsence = kind === 'absence';
  const pageMeta = isAbsence ? absencesPage : residencesPage;

  const handlePageChange = (partial) => {
    onParamsChange?.(isAbsence ? 'absences' : 'residences', partial);
  };

  const handleSubmit = async (formData) => {
    try {
      if (isAbsence) {
        await mutations.createTempAbsence.mutateAsync({
          residentId: formData.residentId,
          fromDate: formData.fromDate,
          toDate: formData.toDate,
          destination: formData.destination?.trim() || '',
          reason: formData.reason?.trim() || '',
        });
      } else {
        await mutations.createTempResidence.mutateAsync({
          residentId: formData.residentId,
          fromDate: formData.fromDate,
          toDate: formData.toDate,
          reason: formData.reason?.trim() || '',
        });
      }
      return null;
    } catch (error) {
      return toFormError(error);
    }
  };

  return (
    <>
      <ServerTable
        title={isAbsence ? 'Temp Absences' : 'Temp Residences'}
        columnsConfig={isAbsence ? tempAbsenceColumns : tempResidenceColumns}
        tableData={pageMeta?.content || []}
        pageMeta={pageMeta}
        queryLoading={isAbsence ? absencesLoading : residencesLoading}
        queryError={isAbsence ? absencesError : residencesError}
        emptyText={isAbsence ? 'No temp absences found.' : 'No temp residences found.'}
        createLabel={
          canWrite ? (isAbsence ? 'New Temp Absence' : 'New Temp Residence') : undefined
        }
        onCreate={tempModal.onOpen}
        formatCell={cellValue}
        headerExtra={
          <Flex gap="8px">
            <Button
              size="sm"
              variant={!isAbsence ? 'solid' : 'outline'}
              onClick={() => setKind('residence')}
            >
              Temp Residences
            </Button>
            <Button
              size="sm"
              variant={isAbsence ? 'solid' : 'outline'}
              onClick={() => setKind('absence')}
            >
              Temp Absences
            </Button>
          </Flex>
        }
        onSearch={handlePageChange}
        searchLabel={isAbsence ? 'Filter temp absences by resident' : 'Filter temp residences by resident'}
        searchPlaceholder="Resident ID"
      />
      <TempModal
        isOpen={tempModal.isOpen}
        onClose={tempModal.onClose}
        kind={kind}
        onSubmit={handleSubmit}
      />
    </>
  );
}
