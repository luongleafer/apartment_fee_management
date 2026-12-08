import { Box, SimpleGrid } from "@chakra-ui/react";
import { useState } from "react";
import UserTable from "./UserTable";
import { columnsDataColumns } from "./ColumnsData";
import { useUsersQuery } from "hooks/admin/useAdminUsers";

export default function Settings() {
  const [filters, setFilters] = useState({});
  const { data = [], isLoading } = useUsersQuery(filters);

  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      <SimpleGrid
        mb="20px"
        columns={{ sm: 1, md: 1 }}
        spacing={{ base: "20px", xl: "20px" }}
      >
        <UserTable
          columnsConfig={columnsDataColumns}
          tableData={data}
          queryLoading={isLoading}
          onFilterChange={setFilters}
        />
      </SimpleGrid>
    </Box>
  );
}
