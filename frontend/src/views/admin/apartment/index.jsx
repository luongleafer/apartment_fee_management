import { Box, SimpleGrid } from '@chakra-ui/react';
import { useState } from 'react';
import { useMeQuery } from 'hooks/useMe';
import { useApartmentsQuery } from 'hooks/admin/useAdminApartments';
import { can, ACTIONS } from 'constants/policy';
import { getStoredUser } from 'services/session';
import ApartmentTable from './ApartmentTable';
import { apartmentColumns } from './ColumnsData';

/**
 * Apartment management (/admin/apartment). Reads are visible to every role;
 * writes (create/edit/delete/owner-write) are gated by RESIDENCE_WRITE
 * (ADMIN/STAFF) per residence.md — ACCOUNTANT is read-only. Endpoints are
 * planned backend endpoints — this screen is mock/contract verified only.
 * Note: /admin/resident is account administration, /admin/residence is
 * households/residents — this screen is the distinct /admin/apartment.
 */
export default function Settings() {
  const [params, setParams] = useState({
    keyword: '',
    type: '',
    status: '',
    floor: '',
    page: 0,
    size: 20,
    sort: 'code,asc',
  });
  const apartments = useApartmentsQuery(params);
  const { data: me } = useMeQuery();
  const currentUser = me || getStoredUser();
  const canWrite = can(currentUser?.role, ACTIONS.RESIDENCE_WRITE);
  const canExport = can(currentUser?.role, ACTIONS.RESIDENCE_EXPORT);

  const mergeParams = (partial) =>
    setParams((prev) => ({ ...prev, ...partial }));

  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <SimpleGrid
        mb="20px"
        columns={{ sm: 1, md: 1 }}
        spacing={{ base: '20px', xl: '20px' }}
      >
        <ApartmentTable
          columnsConfig={apartmentColumns}
          tableData={apartments.data?.content || []}
          pageMeta={apartments.data}
          queryLoading={apartments.isLoading}
          queryError={apartments.error}
          canWrite={canWrite}
          canExport={canExport}
          currentFilters={params}
          onParamsChange={mergeParams}
          onFilterChange={mergeParams}
        />
      </SimpleGrid>
    </Box>
  );
}
