import {
    Flex,
    Box,
    Table,
    Tbody,
    Td,
    Text,
    Th,
    Thead,
    Tr,
    Input,
    useColorModeValue,
    Button,
    useDisclosure,
    Spinner,
    Checkbox,
    Select,
  } from '@chakra-ui/react';
  import * as React from 'react';
  import { useToast } from '@chakra-ui/react';
  import {
    createColumnHelper,
    flexRender,
    getCoreRowModel,
    getSortedRowModel,
    useReactTable,
  } from '@tanstack/react-table';
  import { getApiErrorMessage } from 'services/apiConfig';
  import { billsApi } from 'services/adminApi';
  import { useBillMutations } from 'hooks/admin/useAdminBills';
  // Custom components
  import Card from 'components/card/Card';
  import { FiPlus, FiCheckSquare, FiXSquare } from 'react-icons/fi';
  import BillModal from './BillModal';
  import BillFilterModal from './FilterModal'; // Assumed to exist, similar to ApartmentFilterModal
  import columnsBillIcon from './IconButton';
  import UserListModal from 'components/profile/UserListModal';
import ActionButton from 'components/buttons/ActionButton';
import ConfirmModal from 'components/modals/ConfirmModal';
import { formatEnumLabel } from 'utils/formatters';
  
  const columnHelper = createColumnHelper();
  
  const generateColumns = (
    columnsConfig,
    textColor,
    setData,
    toast,
    handleEdit,
    handleView,
    selectedRows,
    setSelectedRows,
    removeBill,
    confirmPayment,
  ) => {
    return [
      {
        id: 'select',
        header: () => (
          <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
            Chọn
          </Text>
        ),
        cell: ({ row }) => (
          <Checkbox
            isChecked={selectedRows.includes(row.original.id)}
            onChange={(e) => {
              if (e.target.checked) {
                setSelectedRows([...selectedRows, row.original.id]);
              } else {
                setSelectedRows(selectedRows.filter((id) => id !== row.original.id));
              }
            }}
          />
        ),
      },
      ...columnsConfig.map(({ Header, accessor }) =>
        columnHelper.accessor(accessor, {
          id: accessor,
          header: () => (
            <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
              {Header}
            </Text>
          ),
          cell: (info) => {
            const cellValue = info.getValue();

            const displayValue =
              accessor === 'status' || accessor === 'billType'
                ? formatEnumLabel(cellValue)
                : cellValue;

            return (
              <Text color={textColor} fontSize="sm" fontWeight="700">
                {displayValue}
              </Text>
            );
          },
        }),
      ),
      ...columnsBillIcon({
        setData,
        toast,
        handleEdit,
        handleView,
        removeBill,
        confirmPayment,
      }),
    ];
  };
  
  export default function ColumnTable({
    tableData,
    columnsConfig,
    onFilterChange,
    queryLoading = false,
  }) {
    const {
      create,
      update,
      remove: removeBill,
      confirmPayment,
      batchUpdateStatus,
    } = useBillMutations();
    const [userList, setUserList] = React.useState([]);
    const [isUserListOpen, setUserListOpen] = React.useState(false);
    const [sorting, setSorting] = React.useState([]);
    const textColor = useColorModeValue('secondaryGray.900', 'white');
    const borderColor = useColorModeValue('gray.200', 'whiteAlpha.100');
    const toast = useToast();
    const [data, setData] = React.useState([]);
    const [originalData, setOriginalData] = React.useState([]);
    const [error, setError] = React.useState('');
    const [currentPage, setCurrentPage] = React.useState(1);
    const [isVisible, setIsVisible] = React.useState(true);
    const rowsPerPage = 5;
    const [idEdit, setIdEdit] = React.useState(0);
    const [mode, setMode] = React.useState('');
    const { isOpen, onOpen, onClose } = useDisclosure();
    const { isOpen: isFilterOpen, onOpen: onFilterOpen, onClose: onFilterClose } = useDisclosure();
    const { isOpen: isStatusModalOpen, onOpen: onStatusModalOpen, onClose: onStatusModalClose } = useDisclosure();
    const [selectedRows, setSelectedRows] = React.useState([]);
    const [selectedStatus, setSelectedStatus] = React.useState('');
    const [searchTerm, setSearchTerm] = React.useState('');
    const [isAllSelected, setIsAllSelected] = React.useState(false);
  
    const [newUser, setNewUser] = React.useState({
      name: '',
      password: '',
      role: '',
      fullName: '',
      age: '',
      gender: '',
      phone: '',
      email: '',
      apartmentId: '',
    });
  
    // Debounce search term
    const debounce = (func, wait) => {
      let timeout;
      return (...args) => {
        clearTimeout(timeout);
        timeout = setTimeout(() => func(...args), wait);
      };
    };
  
    const handleFilterSuccess = (filters) => {
      if (onFilterChange) {
        onFilterChange(filters || {});
      }
      setCurrentPage(1);
    };
  
    const handleSubmit = async (formData) => {
      setError('');
      try {
        if (mode === 'create') {
          await create.mutateAsync(formData);
          toast({
            title: 'Tạo thành công!',
            status: 'success',
            duration: 2000,
            isClosable: true,
          });
          onClose();
        } else if (mode === 'edit') {
          await update.mutateAsync({ id: idEdit, payload: formData });
          toast({
            title: 'Cập nhật thành công!',
            status: 'success',
            duration: 2000,
            isClosable: true,
          });
          onClose();
        }
      } catch (err) {
        console.error('API Error:', err);
        setError(getApiErrorMessage(err));
      }
    };

    const handleView = async (id) => {
      try {
        const data = await billsApi.view(id);
        setNewUser(data);
        setMode('view');
        onOpen();
      } catch (error) {
        console.error('Error viewing bill:', error);
        toast({
          title: 'Thất bại!',
          description: getApiErrorMessage(error),
          status: 'error',
          duration: 2000,
          isClosable: true,
        });
      }
    };

    const handleEdit = async (id) => {
      try {
        const data = await billsApi.view(id);
        setNewUser(data);
        setMode('edit');
        setIdEdit(id);
        onOpen();
      } catch (error) {
        console.error('Error editing bill:', error);
        toast({
          title: 'Thất bại!',
          description: getApiErrorMessage(error),
          status: 'error',
          duration: 2000,
          isClosable: true,
        });
      }
    };
  
    const handleToggleSelectAll = () => {
      if (isAllSelected) {
        setSelectedRows([]);
        setIsAllSelected(false);
      } else {
        setSelectedRows(data.map((item) => item.id));
        setIsAllSelected(true);
      }
    };
  
    const handleSetStatus = async () => {
      if (!selectedRows.length) {
        toast({
          title: 'Chưa chọn hóa đơn nào!',
          description: 'Vui lòng chọn ít nhất một hóa đơn để cập nhật trạng thái.',
          status: 'warning',
          duration: 2000,
          isClosable: true,
        });
        return;
      }
      onStatusModalOpen();
    };
  
    const handleStatusSubmit = async () => {
      if (!selectedStatus) {
        toast({
          title: 'Chưa chọn trạng thái!',
          description: 'Vui lòng chọn trạng thái để cập nhật.',
          status: 'warning',
          duration: 2000,
          isClosable: true,
        });
        return;
      }

      try {
        await batchUpdateStatus.mutateAsync({
          ids: selectedRows,
          status: selectedStatus,
        });

        toast({
          title: 'Đã cập nhật trạng thái!',
          description: `Đã cập nhật trạng thái cho ${selectedRows.length} hóa đơn thành ${formatEnumLabel(selectedStatus)}.`,
          status: 'success',
          duration: 2000,
          isClosable: true,
        });

        setData((prevData) =>
          prevData.map((item) =>
            selectedRows.includes(item.id) ? { ...item, status: selectedStatus } : item,
          ),
        );
        setOriginalData((prevData) =>
          prevData.map((item) =>
            selectedRows.includes(item.id) ? { ...item, status: selectedStatus } : item,
          ),
        );
        setSelectedRows([]);
        onStatusModalClose();
      } catch (error) {
        console.error('Error updating status:', error);
        toast({
          title: 'Cập nhật thất bại!',
          description: getApiErrorMessage(error),
          status: 'error',
          duration: 2000,
          isClosable: true,
        });
      }
    };
  
    // Debounced search handler
    const debouncedSetSearchTerm = React.useCallback(
      debounce((value) => {
        setSearchTerm(value);
        setCurrentPage(1);
      }, 300),
      [],
    );
  
    React.useEffect(() => {
      if (Array.isArray(tableData)) {
        setOriginalData(tableData);
        setData(tableData);
      } else {
        console.warn('tableData is not an array, skipping update');
      }
    }, [tableData]);
  
    const columns = React.useMemo(
      () =>
        generateColumns(
          columnsConfig,
          textColor,
          setData,
          toast,
          handleEdit,
          handleView,
          selectedRows,
          setSelectedRows,
          removeBill,
          confirmPayment,
        ),
      [columnsConfig, textColor, selectedRows, removeBill, confirmPayment],
    );
  
    const table = useReactTable({
      data,
      columns,
      state: { sorting },
      onSortingChange: setSorting,
      getCoreRowModel: getCoreRowModel(),
      getSortedRowModel: getSortedRowModel(),
    });
  
    const totalPages = Math.ceil(table.getRowModel().rows.length / rowsPerPage);
    const paginatedRows = table
      .getRowModel()
      .rows.slice((currentPage - 1) * rowsPerPage, currentPage * rowsPerPage);
  
    const maxPageNumbers = 5;
    const startPage = Math.max(1, currentPage - 2);
    const endPage = Math.min(totalPages, startPage + maxPageNumbers - 1);
    const pageNumbers = [];
    for (let i = startPage; i <= endPage; i++) {
      pageNumbers.push(i);
    }
  
    return (
      <Card
        flexDirection="column"
        w="100%"
        px="0px"
        overflowX={{ sm: 'scroll', lg: 'hidden' }}
      >
        <Flex px="25px" mb="8px" justifyContent="space-between" align="center">
          <Flex align="center">
            <Text
              color={textColor}
              fontSize="22px"
              fontWeight="700"
              lineHeight="100%"
              mr="12px"
            >
              Bảng hóa đơn
            </Text>
          </Flex>
        </Flex>
        <Flex px="25px" mb="8px" justifyContent="space-between" align="center">
          <Flex align="center" gap="8px" flexWrap="wrap">
            <ActionButton
              leftIcon={<FiPlus />}
              onClick={() => {
                onOpen();
                setMode('create');
                setNewUser({
                  name: '',
                  password: '',
                  role: '',
                  fullName: '',
                  age: '',
                  gender: '',
                  phone: '',
                  email: '',
                  apartmentId: '',
                });
              }}
            >
              Hóa đơn mới
            </ActionButton>
            <ActionButton
              leftIcon={isAllSelected ? <FiXSquare /> : <FiCheckSquare />}
              onClick={handleToggleSelectAll}
            >
              {isAllSelected ? 'Bỏ chọn tất cả' : 'Chọn tất cả'}
            </ActionButton>
          </Flex>
          <Box w={{ base: '100%', md: '300px' }}>
            <Input
              placeholder="Tìm theo tên hóa đơn..."
              onChange={(e) => debouncedSetSearchTerm(e.target.value)}
              size="md"
              bg="whiteAlpha.800"
              borderRadius="8px"
              _placeholder={{ color: 'gray.500' }}
            />
          </Box>
        </Flex>
  
        {isVisible && (
          <>
            {queryLoading ? (
              <Flex
                justify="center"
                align="center"
                py="20px"
                minH="200px"
                flexDirection="column"
                gap="4"
              >
                <Spinner
                  thickness="4px"
                  speed="0.65s"
                  emptyColor="gray.200"
                  color="blue.500"
                  size="xl"
                />
                <Text color={textColor} fontSize="md">
                  Đang tải dữ liệu hóa đơn...
                </Text>
              </Flex>
            ) : (
              <>
                <Table variant="simple" color="gray.500" mb="24px" mt="12px">
                  <Thead>
                    {table.getHeaderGroups().map((headerGroup) => (
                      <Tr key={headerGroup.id}>
                        {headerGroup.headers.map((header) => (
                          <Th
                            key={header.id}
                            pe="10px"
                            borderColor={borderColor}
                            cursor="pointer"
                            onClick={header.column.getToggleSortingHandler()}
                          >
                            <Flex
                              justifyContent="space-between"
                              align="center"
                              fontSize={{ sm: '10px', lg: '12px' }}
                              color="gray.400"
                            >
                              {flexRender(
                                header.column.columnDef.header,
                                header.getContext(),
                              )}
                            </Flex>
                          </Th>
                        ))}
                      </Tr>
                    ))}
                  </Thead>
                  <Tbody>
                    {paginatedRows.map((row) => (
                      <Tr key={row.id}>
                        {row.getVisibleCells().map((cell) => (
                          <Td
                            key={cell.id}
                            fontSize={{ sm: '14px' }}
                            minW={{ sm: '150px', md: '200px', lg: 'auto' }}
                            borderColor="transparent"
                          >
                            {flexRender(
                              cell.column.columnDef.cell,
                              cell.getContext(),
                            )}
                          </Td>
                        ))}
                      </Tr>
                    ))}
                  </Tbody>
                </Table>
                <Flex justifyContent="center" mt={4} mb={4}>
                  <Button
                    onClick={() => setCurrentPage((prev) => Math.max(prev - 1, 1))}
                    isDisabled={currentPage === 1}
                    mr={2}
                    variant="outline"
                    size="sm"
                  >
                    Trước
                  </Button>
                  {pageNumbers.map((page) => (
                    <Button
                      key={page}
                      onClick={() => setCurrentPage(page)}
                      variant={currentPage === page ? 'solid' : 'outline'}
                      mx={1}
                      size="sm"
                    >
                      {page}
                    </Button>
                  ))}
                  <Button
                    onClick={() =>
                      setCurrentPage((prev) => Math.min(prev + 1, totalPages))
                    }
                    isDisabled={currentPage === totalPages}
                    ml={2}
                    variant="outline"
                    size="sm"
                  >
                    Sau
                  </Button>
                </Flex>
              </>
            )}
          </>
        )}
  
        <BillModal
          isOpen={isOpen}
          onClose={onClose}
          userData={newUser}
          mode={mode}
          onSubmit={handleSubmit}
          error={error}
        />
        <UserListModal
          isOpen={isUserListOpen}
          onClose={() => setUserListOpen(false)}
          users={userList}
        />
        <BillFilterModal
          isOpen={isFilterOpen}
          onClose={onFilterClose}
          onFilterSuccess={handleFilterSuccess}
        />
        <ConfirmModal
          isOpen={isStatusModalOpen}
          onClose={onStatusModalClose}
          title="Thiết lập trạng thái hóa đơn"
          confirmLabel="Xác nhận"
          cancelLabel="Hủy"
          onConfirm={handleStatusSubmit}
        >
          <Text mb={4}>
            Bạn đang thiết lập trạng thái cho {selectedRows.length} hóa đơn.
          </Text>
          <Select
            placeholder="Chọn trạng thái"
            value={selectedStatus}
            onChange={(e) => setSelectedStatus(e.target.value)}
          >
            <option value="PAID">{formatEnumLabel('PAID')}</option>
            <option value="UNPAID">{formatEnumLabel('UNPAID')}</option>
            <option value="PENDING">{formatEnumLabel('PENDING')}</option>
          </Select>
        </ConfirmModal>
      </Card>
    );
  }
