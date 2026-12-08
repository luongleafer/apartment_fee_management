import { Box, SimpleGrid } from "@chakra-ui/react";
import { useState } from "react";
import ApartmentTable from "./ApartmentTable";
import { columnsAppartmentDataColumns } from "./ColumnsData";
import { useApartmentsQuery } from "hooks/admin/useAdminApartments";

export default function Settings() {
  const [filters, setFilters] = useState({});
  const { data = [], isLoading } = useApartmentsQuery(filters);

  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      <SimpleGrid
        mb="20px"
        columns={{ sm: 1, md: 1 }}
        spacing={{ base: "20px", xl: "20px" }}
      >
        <ApartmentTable
          columnsConfig={columnsAppartmentDataColumns}
          tableData={data}
          queryLoading={isLoading}
          onFilterChange={setFilters}
        />
      </SimpleGrid>
    </Box>
  );
}
