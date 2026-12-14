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
        title={isAbsence ? 'Tạm vắng' : 'Tạm trú'}
        columnsConfig={isAbsence ? tempAbsenceColumns : tempResidenceColumns}
        tableData={pageMeta?.content || []}
        pageMeta={pageMeta}
        queryLoading={isAbsence ? absencesLoading : residencesLoading}
        queryError={isAbsence ? absencesError : residencesError}
        emptyText={isAbsence ? 'Không tìm thấy tạm vắng nào.' : 'Không tìm thấy tạm trú nào.'}
        createLabel={
          canWrite ? (isAbsence ? 'Tạm vắng mới' : 'Tạm trú mới') : undefined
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
              Tạm trú
            </Button>
            <Button
              size="sm"
              variant={isAbsence ? 'solid' : 'outline'}
              onClick={() => setKind('absence')}
            >
              Tạm vắng
            </Button>
          </Flex>
        }
        onSearch={handlePageChange}
        searchLabel={isAbsence ? 'Lọc tạm vắng theo nhân khẩu' : 'Lọc tạm trú theo nhân khẩu'}
        searchPlaceholder="Mã nhân khẩu"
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
