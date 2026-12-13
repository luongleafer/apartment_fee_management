import { Box, SimpleGrid } from '@chakra-ui/react';
import { useState } from 'react';
import UserTable from './UserTable';
import { columnsDataColumns } from './ColumnsData';
import { useUsersQuery } from 'hooks/admin/useAdminUsers';
import { useMeQuery } from 'hooks/useMe';
import { getStoredUser } from 'services/session';

export default function Settings() {
  const [filters, setFilters] = useState({
    keyword: '',
    role: '',
    status: '',
    page: 0,
    size: 20,
    sort: 'createdAt,desc',
  });
  const { data, isLoading, error } = useUsersQuery(filters);
  const { data: me } = useMeQuery();
  const currentUser = me || getStoredUser();

  const handleParamsChange = (partial) => {
    setFilters((prev) => ({ ...prev, ...partial }));
  };

  const handleFilterChange = (partial) => {
    setFilters((prev) => ({ ...prev, ...partial, page: partial.page ?? 0 }));
  };

  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <SimpleGrid mb="20px" columns={{ sm: 1, md: 1 }} spacing={{ base: '20px', xl: '20px' }}>
        <UserTable
          columnsConfig={columnsDataColumns}
          tableData={data?.content || []}
          pageMeta={data}
          queryLoading={isLoading}
          queryError={error}
          currentUser={currentUser}
          currentFilters={filters}
          onParamsChange={handleParamsChange}
          onFilterChange={handleFilterChange}
        />
      </SimpleGrid>
    </Box>
  );
}
