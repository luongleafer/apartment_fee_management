import { Box, SimpleGrid } from "@chakra-ui/react";
import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import ApartmentTable from "./ApartmentTable";
import { columnsAppartmentDataColumns } from "./ColumnsData";
import api from "services/apiConfig";

const fetchApartments = async (filters) => {
  const hasFilters = filters && Object.keys(filters).length > 0;
  const response = await api.get(
    hasFilters ? '/apartments/filter' : '/apartments/list',
    hasFilters ? { params: filters } : undefined,
  );
  return response.data?.data ?? response.data;
};

export default function Settings() {
  const [filters, setFilters] = useState({});

  const { data = [], refetch } = useQuery({
    queryKey: ['admin', 'apartments', filters],
    queryFn: () => fetchApartments(filters),
  });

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
          refreshData={refetch}
          onFilterChange={setFilters}
        />
      </SimpleGrid>
    </Box>
  );
}
