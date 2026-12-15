import {
  Box,
  SimpleGrid,
  Tab,
  TabList,
  TabPanel,
  TabPanels,
  Tabs,
} from '@chakra-ui/react';
import { useState } from 'react';
import { useMeQuery } from 'hooks/useMe';
import {
  useHouseholdsQuery,
  useResidentsQuery,
  useTempAbsencesQuery,
  useTempResidencesQuery,
} from 'hooks/admin/useAdminResidence';
import { can, ACTIONS } from 'constants/policy';
import { getStoredUser } from 'services/session';
import HouseholdTable from './HouseholdTable';
import ResidentTable from './ResidentTable';
import TempTable from './TempTable';
import { householdColumns, residentColumns } from './ColumnsData';

/**
 * Residence management (households / residents / temporary stays).
 * Reads are visible to every role (RESIDENCE_READ); writes are gated by
 * RESIDENCE_WRITE (ADMIN/STAFF) per docs/knowledge-base/modules/residence.md (🟢 contracts).
 * Note: /admin/users is account administration (user/), this screen is
 * the distinct /admin/residence prefix.
 */
export default function Settings() {
  const [householdParams, setHouseholdParams] = useState({
    keyword: '',
    apartmentId: '',
    active: '',
    page: 0,
    size: 20,
    sort: 'apartmentCode,asc',
  });
  const [residentParams, setResidentParams] = useState({
    keyword: '',
    householdId: '',
    apartmentId: '',
    status: '',
    residenceType: '',
    page: 0,
    size: 20,
    sort: 'fullName,asc',
  });
  const [tempResidenceParams, setTempResidenceParams] = useState({
    residentId: '',
    householdId: '',
    current: '',
    page: 0,
    size: 20,
    sort: 'fromDate,desc',
  });
  const [tempKind, setTempKind] = useState('residence');
  const [tempAbsenceParams, setTempAbsenceParams] = useState({
    residentId: '',
    householdId: '',
    current: '',
    page: 0,
    size: 20,
    sort: 'fromDate,desc',
  });

  const households = useHouseholdsQuery(householdParams);
  const residents = useResidentsQuery(residentParams);
  const tempResidences = useTempResidencesQuery(tempResidenceParams);
  const tempAbsences = useTempAbsencesQuery(tempAbsenceParams);
  const { data: me } = useMeQuery();
  const currentUser = me || getStoredUser();
  const canWrite = can(currentUser?.role, ACTIONS.RESIDENCE_WRITE);
  const canExport = can(currentUser?.role, ACTIONS.RESIDENCE_EXPORT);

  const mergeParams = (setter) => (partial) =>
    setter((prev) => ({ ...prev, ...partial }));

  const handleTempParams = (which, partial) => {
    const setter =
      which === 'absences' ? setTempAbsenceParams : setTempResidenceParams;
    if (partial.keyword !== undefined) {
      // ServerTable search box carries a residentId keyword for temp lists.
      setter((prev) => ({ ...prev, residentId: partial.keyword, page: 0 }));
    } else {
      setter((prev) => ({ ...prev, ...partial }));
    }
  };

  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <SimpleGrid
        mb="20px"
        columns={{ sm: 1, md: 1 }}
        spacing={{ base: '20px', xl: '20px' }}
      >
        <Tabs>
          <TabList>
            <Tab>Hộ gia đình</Tab>
            <Tab>Nhân khẩu</Tab>
            <Tab>Tạm trú/tạm vắng</Tab>
          </TabList>
          <TabPanels>
            <TabPanel px={0}>
              <HouseholdTable
                columnsConfig={householdColumns}
                tableData={households.data?.content || []}
                pageMeta={households.data}
                queryLoading={households.isLoading}
                queryError={households.error}
                canWrite={canWrite}
                currentFilters={householdParams}
                onParamsChange={mergeParams(setHouseholdParams)}
                onFilterChange={mergeParams(setHouseholdParams)}
              />
            </TabPanel>
            <TabPanel px={0}>
              <ResidentTable
                columnsConfig={residentColumns}
                tableData={residents.data?.content || []}
                pageMeta={residents.data}
                queryLoading={residents.isLoading}
                queryError={residents.error}
                canWrite={canWrite}
                canExport={canExport}
                householdOptions={households.data?.content || []}
                currentFilters={residentParams}
                onParamsChange={mergeParams(setResidentParams)}
                onFilterChange={mergeParams(setResidentParams)}
              />
            </TabPanel>
            <TabPanel px={0}>
              <TempTable
                residencesPage={tempResidences.data}
                absencesPage={tempAbsences.data}
                residencesLoading={tempResidences.isLoading}
                absencesLoading={tempAbsences.isLoading}
                residencesError={tempResidences.error}
                absencesError={tempAbsences.error}
                canWrite={canWrite}
                kind={tempKind}
                onKindChange={setTempKind}
                currentFilters={
                  tempKind === 'absence'
                    ? tempAbsenceParams
                    : tempResidenceParams
                }
                onParamsChange={handleTempParams}
              />
            </TabPanel>
          </TabPanels>
        </Tabs>
      </SimpleGrid>
    </Box>
  );
}
