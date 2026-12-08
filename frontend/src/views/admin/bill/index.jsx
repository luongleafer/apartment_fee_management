import { Box, SimpleGrid } from "@chakra-ui/react";
import { useState } from "react";
import BillTable from "./BillTable";
import { columnsBillDataColumns } from "./ColumnsData";
import { useBillsQuery } from "hooks/admin/useAdminBills";

export default function Settings() {
  const [filters, setFilters] = useState({});
  const { data = [], isLoading } = useBillsQuery(filters);

  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      <SimpleGrid
        mb="20px"
        columns={{ sm: 1, md: 1 }}
        spacing={{ base: "20px", xl: "20px" }}
      >
        <BillTable
          columnsConfig={columnsBillDataColumns}
          tableData={data}
          queryLoading={isLoading}
          onFilterChange={setFilters}
        />
      </SimpleGrid>
    </Box>
  );
}
