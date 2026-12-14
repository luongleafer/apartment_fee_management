import {
  Modal,
  ModalOverlay,
  ModalContent,
  ModalHeader,
  ModalBody,
  ModalFooter,
  ModalCloseButton,
  Button,
  Table,
  Thead,
  Tbody,
  Tr,
  Th,
  Td,
  Flex,
  Box,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';
import { useState } from 'react';

const DEFAULT_ITEMS_PER_PAGE = 5;

/**
 * Generic paginated table modal used by the profile list modals.
 *
 * Column config:
 *   { key, label, sortable?, sortValue?, render? }
 */
export default function PaginatedTableModal({
  isOpen,
  onClose,
  title,
  columns,
  rows,
  itemsPerPage = DEFAULT_ITEMS_PER_PAGE,
  size = '6xl',
  emptyText = 'Không tìm thấy bản ghi nào.',
}) {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [currentPage, setCurrentPage] = useState(1);
  const [sortConfig, setSortConfig] = useState({ key: null, direction: 'asc' });

  const sortedRows = [...rows].sort((a, b) => {
    if (!sortConfig.key) return 0;

    const column = columns.find((col) => col.key === sortConfig.key);
    const valueA = column?.sortValue ? column.sortValue(a) : a[sortConfig.key];
    const valueB = column?.sortValue ? column.sortValue(b) : b[sortConfig.key];

    if (valueA < valueB) return sortConfig.direction === 'asc' ? -1 : 1;
    if (valueA > valueB) return sortConfig.direction === 'asc' ? 1 : -1;
    return 0;
  });

  const requestSort = (key) => {
    let direction = 'asc';
    if (sortConfig.key === key && sortConfig.direction === 'asc') {
      direction = 'desc';
    }
    setSortConfig({ key, direction });
  };

  const totalPages = Math.ceil(sortedRows.length / itemsPerPage);
  const startIndex = (currentPage - 1) * itemsPerPage;
  const displayedRows = sortedRows.slice(startIndex, startIndex + itemsPerPage);

  return (
    <Modal isOpen={isOpen} onClose={onClose} size={size}>
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>{title}</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          <Table variant="simple">
            <Thead>
              <Tr>
                {columns.map((column) => (
                  <Th
                    key={column.key}
                    justifyContent="space-between"
                    align="center"
                    fontSize={{ sm: '10px', lg: '12px' }}
                    color="gray.400"
                    cursor={column.sortable ? 'pointer' : undefined}
                    onClick={column.sortable ? () => requestSort(column.key) : undefined}
                  >
                    {column.label}
                  </Th>
                ))}
              </Tr>
            </Thead>
            <Tbody>
              {displayedRows.map((row, rowIndex) => (
                <Tr key={row.id ?? rowIndex}>
                  {columns.map((column) => (
                    <Td
                      key={column.key}
                      color={textColor}
                      fontSize="sm"
                      fontWeight="700"
                    >
                      {column.render ? column.render(row) : row[column.key]}
                    </Td>
                  ))}
                </Tr>
              ))}
              {displayedRows.length === 0 && (
                <Tr>
                  <Td colSpan={columns.length} color={textColor} fontSize="sm">
                    {emptyText}
                  </Td>
                </Tr>
              )}
            </Tbody>
          </Table>
        </ModalBody>
        <ModalFooter>
          <Flex justify="space-between" w="100%">
            <Box>
              <Text color={textColor} fontSize="sm" fontWeight="700">
                Trang {currentPage} trong {totalPages}
              </Text>
            </Box>
            <Flex gap={2}>
              <Button
                onClick={() => setCurrentPage((prev) => Math.max(prev - 1, 1))}
                isDisabled={currentPage === 1}
              >
                Trước
              </Button>
              {[...Array(totalPages)].map((_, index) => (
                <Button
                  key={index + 1}
                  onClick={() => setCurrentPage(index + 1)}
                  variant={currentPage === index + 1 ? 'solid' : 'outline'}
                >
                  {index + 1}
                </Button>
              ))}
              <Button
                onClick={() => setCurrentPage((prev) => Math.min(prev + 1, totalPages))}
                isDisabled={currentPage === totalPages}
              >
                Sau
              </Button>
            </Flex>
          </Flex>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
