import { Box, SimpleGrid, Select, Text, Flex } from "@chakra-ui/react";
import ColumnsTable from "./ColumnsTable";
import { useEffect, useState, useCallback } from "react";
import { columnsBillDataColumns } from "./columnsData";
import api from "services/apiConfig";

export default function Settings() {
  const [apartments, setApartments] = useState([]);
  const [selectedApartment, setSelectedApartment] = useState("");
  const [tableBillData, setTableBillData] = useState([]);
  const [error, setError] = useState("");

  const fetchApartments = useCallback(async () => {
    try {
      const response = await api.get('/user/home');
      const apartmentList = response.data.resident?.apartmentNumbers || [];
      setApartments(apartmentList);
      if (apartmentList.length > 0) {
        setSelectedApartment(apartmentList[0]); // Select first apartment by default
      } else {
        setError("Không tìm thấy căn hộ nào cho người dùng này.");
      }
    } catch (error) {
      console.error("Error fetching apartments:", error);
      setError("Không tải được danh sách căn hộ. Vui lòng thử lại.");
    }
  }, []);

  const fetchBillData = useCallback(async () => {
    if (!selectedApartment) return;

    try {
      const response = await api.get('/user/apartment-detail', {
        params: { apartmentNumber: selectedApartment },
      });

      const apartmentDetails = response.data || {};
      const bills = apartmentDetails.bills || [];
      setTableBillData(bills);
      setError("");
    } catch (error) {
      console.error("Error fetching bills:", error);
      setError("Không tải được hóa đơn cho căn hộ đã chọn.");
    }
  }, [selectedApartment]);

  useEffect(() => {
    fetchApartments();
  }, [fetchApartments]);

  useEffect(() => {
    fetchBillData();
  }, [fetchBillData]);

  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      <Flex mb="20px" align="center" direction="column">
        <Text fontSize="xl" fontWeight="bold" mb="10px">
          Chọn căn hộ của bạn
        </Text>
        <Select
          placeholder="Chọn một căn hộ"
          value={selectedApartment}
          onChange={(e) => setSelectedApartment(e.target.value)}
          width={{ base: "100%", md: "300px" }}
          mb="20px"
        >
          {apartments.map((apartment) => (
            <option key={apartment} value={apartment}>
              {apartment}
            </option>
          ))}
        </Select>
        {error && (
          <Text color="red.500" mb="10px">
            {error}
          </Text>
        )}
      </Flex>
      <SimpleGrid
        mb="20px"
        columns={{ sm: 1, md: 1 }}
        spacing={{ base: "20px", xl: "20px" }}
      >
        <ColumnsTable
          columnsConfig={columnsBillDataColumns}
          tableData={tableBillData}
          refreshData={fetchBillData}
        />
      </SimpleGrid>
    </Box>
  );
}
