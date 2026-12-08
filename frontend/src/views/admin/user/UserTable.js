import {
  Flex,
  Box,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Icon,
  Tr,
  Input,
  useColorModeValue,
  Button,
  useDisclosure,
  Checkbox,
  Spinner,
} from '@chakra-ui/react';
import * as React from 'react';
import { 
  FiPlus, 
  FiCheckSquare, 
  FiXSquare, 
  FiUserCheck, 
  FiTrash2 
} from 'react-icons/fi';
import { useToast } from '@chakra-ui/react';
import {
  createColumnHelper,
  flexRender,
  getCoreRowModel,
  getSortedRowModel,
  useReactTable,
} from '@tanstack/react-table';
import { getApiErrorMessage } from 'services/apiConfig';
import { usersApi } from 'services/adminApi';
import { useUserMutations } from 'hooks/admin/useAdminUsers';
// Custom components
import Card from 'components/card/Card';
import { IconButton } from '@chakra-ui/react';
import { MdCancel, MdCheckCircle } from 'react-icons/md';
import UserModal from './UserModal';
import UserFilterModal from './FilterModal';
import NotificationModal from './NotifModal';
import columnsIcon from './IconButton';
import ActionButton from 'components/buttons/ActionButton';
import ConfirmModal from 'components/modals/ConfirmModal';

const columnHelper = createColumnHelper();

const toggleStatus = (id, accessor, setOriginalData, setData, tableData, toast) => {
  const user = tableData.find(user => user.id === id);
  if (user && user.name === 'admin') {
      toast({
          title: 'Action blocked!',
          description: 'Cannot modify admin account status.',
          status: 'warning',
          duration: 2000,
          isClosable: true,
      });
      return;
  }

  setOriginalData((prevData) =>
      prevData.map((item) =>
          item.id === id ? { ...item, [accessor]: !item[accessor] } : item,
      ),
  );

  setData((prevData) =>
      prevData.map((item) =>
          item.id === id ? { ...item, [accessor]: !item[accessor] } : item,
      ),
  );
};

const generateColumns = (
  columnsConfig,
  textColor,
  setData,
  setOriginalData,
  toggleStatus,
  activate,
  deactivate,
  toast,
  handleEdit,
  handleView,
  formData,
  selectedRows,
  setSelectedRows,
  tableData,
  removeUser,
) => {
  return [
      columnHelper.display({
          id: 'select',
          header: () => (
              <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
                  Select
              </Text>
          ),
          cell: ({ row }) => {
              const isAdmin = row.original.name === 'admin';
              // Defensive check to ensure selectedRows is an array
              const safeSelectedRows = Array.isArray(selectedRows) ? selectedRows : [];
              return (
                  <Checkbox
                      isChecked={safeSelectedRows.includes(row.original.id)}
                      onChange={() => {
                          if (isAdmin) {
                              toast({
                                  title: 'Selection blocked!',
                                  description: 'Cannot select admin account.',
                                  status: 'warning',
                                  duration: 2000,
                                  isClosable: true,
                              });
                              return;
                          }
                          setSelectedRows((prev) => {
                              // Ensure prev is an array
                              const safePrev = Array.isArray(prev) ? prev : [];
                              return safePrev.includes(row.original.id)
                                  ? safePrev.filter((id) => id !== row.original.id)
                                  : [...safePrev, row.original.id];
                          });
                      }}
                      isDisabled={isAdmin}
                  />
              );
          },
      }),
      ...columnsConfig.map(({ Header, accessor }) =>
          columnHelper.accessor(accessor, {
              id: accessor,
              header: () => (
                  <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
                      {Header}
                  </Text>
              ),
              cell: (info) => {
                  const row = info.row.original;
                  const cellValue = info.getValue();
                  const isAdmin = row.name === 'admin';

                  if (typeof cellValue === 'boolean') {
                      return (
                          <Flex
                              align="center"
                              cursor={isAdmin ? 'not-allowed' : 'pointer'}
                              onClick={() => {
                                  if (isAdmin) {
                                      toast({
                                          title: 'Action blocked!',
                                          description: 'Cannot modify admin account status.',
                                          status: 'warning',
                                          duration: 2000,
                                          isClosable: true,
                                      });
                                      return;
                                  }
                                  const mutation = cellValue ? deactivate : activate;
                                  mutation.mutate(row.id, {
                                      onSuccess: () =>
                                          toast({
                                              title: cellValue
                                                  ? 'Account deactivated!'
                                                  : 'Account activated!',
                                              description: `Account with ID: ${row.id} has been successfully ${
                                                  cellValue ? 'deactivated' : 'activated'
                                              }.`,
                                              status: 'success',
                                              duration: 2000,
                                              isClosable: true,
                                          }),
                                      onError: (error) => {
                                          toggleStatus(
                                              row.id,
                                              accessor,
                                              setOriginalData,
                                              setData,
                                              tableData,
                                              toast,
                                          );
                                          toast({
                                              title: cellValue
                                                  ? 'Deactivation failed!'
                                                  : 'Activation failed!',
                                              description: getApiErrorMessage(error),
                                              status: 'error',
                                              duration: 2000,
                                              isClosable: true,
                                          });
                                      },
                                  });
                                  toggleStatus(row.id, accessor, setOriginalData, setData, tableData, toast);
                              }}
                          >
                              <IconButton
                                  aria-label={cellValue ? 'Activated' : 'Unactivated'}
                                  icon={
                                      <Icon
                                          w="24px"
                                          h="24px"
                                          me="5px"
                                          color={cellValue ? 'green.500' : 'red.500'}
                                          as={cellValue ? MdCheckCircle : MdCancel}
                                      />
                                  }
                                  size="sm"
                                  variant="ghost"
                                  mr="8px"
                                  isDisabled={isAdmin}
                              />
                              <Text color={textColor} fontSize="sm" fontWeight="700">
                                  {cellValue ? 'Activated' : 'Unactivated'}
                              </Text>
                          </Flex>
                      );
                  }

                  return (
                      <Text color={textColor} fontSize="sm" fontWeight="700">
                          {cellValue}
                      </Text>
                  );
              },
          }),
      ),
      ...columnsIcon({ setData, toast, handleEdit, handleView, removeUser }),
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
      activate,
      deactivate,
      batchActivate,
      batchDelete,
      remove: removeUser,
  } = useUserMutations();
  const [sorting, setSorting] = React.useState([]);
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const borderColor = useColorModeValue('gray.200', 'whiteAlpha.100');
  const toast = useToast();
  const [data, setData] = React.useState([]);
  const [originalData, setOriginalData] = React.useState([]);
  const [error, setError] = React.useState([]);
  const [currentPage, setCurrentPage] = React.useState(1);
  const [isVisible, setIsVisible] = React.useState(true);
  const rowsPerPage = 5;
  const [idEdit, setIdEdit] = React.useState(0);
  const [mode, setMode] = React.useState('');
  const { isOpen, onOpen, onClose } = useDisclosure();
  const { isOpen: isFilterOpen, onOpen: onFilterOpen, onClose: onFilterClose } = useDisclosure();
  const [newUser, setNewUser] = React.useState({
      name: '',
      password: '',
      role: '',
      fullName: '',
      age: '',
      phone: '',
      email: '',
      status: '',
      apartmentNumbers: '',
  });
  const [selectedRows, setSelectedRows] = React.useState([]);
  const [isAllSelected, setIsAllSelected] = React.useState(false);
  const {
      isOpen: isActivateModalOpen,
      onOpen: onActivateModalOpen,
      onClose: onActivateModalClose,
  } = useDisclosure();
  const {
      isOpen: isDeleteModalOpen,
      onOpen: onDeleteModalOpen,
      onClose: onDeleteModalClose,
  } = useDisclosure();
  const {
      isOpen: isNotifyModalOpen,
      onOpen: onNotifyModalOpen,
      onClose: onNotifyModalClose,
  } = useDisclosure();
  const {
      isOpen: isNotificationModalOpen,
      onOpen: onNotificationModalOpen,
      onClose: onNotificationModalClose,
  } = useDisclosure();
  const [searchTerm, setSearchTerm] = React.useState('');

  // Debounce search term to prevent excessive filtering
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
      setError([]);
      const formattedData = {
          ...formData,
          apartmentNumbers: formData.apartmentNumbers
              ? formData.apartmentNumbers
                  .split(',')
                  .map((num) => num.trim())
                  .filter((num) => num)
              : null,
      };

      try {
          if (mode === 'create') {
              await create.mutateAsync(formattedData);
              toast({
                  title: 'Creation Successful!',
                  status: 'success',
                  duration: 2000,
                  isClosable: true,
              });
              onClose();
              return true;
          } else if (mode === 'edit') {
              if (formattedData.name === 'admin') {
                  toast({
                      title: 'Action blocked!',
                      description: 'Cannot edit admin account.',
                      status: 'warning',
                      duration: 2000,
                      isClosable: true,
                  });
                  return false;
              }
              await update.mutateAsync({ id: idEdit, payload: formattedData });
              toast({
                  title: 'Updating Successful!',
                  status: 'success',
                  duration: 2000,
                  isClosable: true,
              });
              onClose();
              return true;
          }
          return false;
      } catch (err) {
          console.error('API Error:', err);
          setError(getApiErrorMessage(err));
          return false;
      }
  };

  const handleView = async (id) => {
      try {
          const data = await usersApi.view(id);
          setNewUser({ ...data, status: data.status });
          setMode('view');
          onOpen();
      } catch (error) {
          console.error('Error viewing user:', error);
          toast({
              title: 'Failed!',
              description: getApiErrorMessage(error),
              status: 'error',
              duration: 2000,
              isClosable: true,
          });
      }
  };

  const handleEdit = async (id) => {
      try {
          const data = await usersApi.editDetail(id);
          if (data.name === 'admin') {
              toast({
                  title: 'Action blocked!',
                  description: 'Cannot edit admin account.',
                  status: 'warning',
                  duration: 2000,
                  isClosable: true,
              });
              return;
          }
          setNewUser({ ...data, status: data.status });
          setMode('edit');
          setIdEdit(id);
          onOpen();
      } catch (error) {
          console.error('Error editing user:', error);
          toast({
              title: 'Failed!',
              description: getApiErrorMessage(error),
              status: 'error',
              duration: 2000,
              isClosable: true,
          });
      }
  };

  // Debounced search handler
  const debouncedSetSearch = React.useCallback(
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

  const toggleStatusHandler = (id, accessor) =>
      toggleStatus(id, accessor, setOriginalData, setData, tableData, toast);

  const handleToggleSelectAll = () => {
      if (isAllSelected) {
          setSelectedRows([]);
          setIsAllSelected(false);
      } else {
          const validRows = data.filter(row => row.name !== 'admin').map(row => row.id);
          setSelectedRows(validRows);
          setIsAllSelected(true);
          if (data.some(row => row.name === 'admin')) {
              toast({
                  title: 'Selection limited!',
                  description: 'Admin account cannot be selected.',
                  status: 'warning',
                  duration: 2000,
                  isClosable: true,
              });
          }
      }
  };

  const handleBatchActivate = async () => {
      if (selectedRows.length === 0) {
          toast({
              title: 'No users selected!',
              description: 'Please select at least one user to activate.',
              status: 'warning',
              duration: 2000,
              isClosable: true,
          });
          return;
      }
      onActivateModalOpen();
  };

  const confirmBatchActivate = async () => {
      const ids = selectedRows.filter((id) => {
          const user = tableData.find((item) => item.id === id);
          return user && user.name !== 'admin';
      });

      if (ids.length === 0) {
          toast({
              title: 'No valid users selected!',
              description: 'Cannot activate admin account.',
              status: 'warning',
              duration: 2000,
              isClosable: true,
          });
          return;
      }

      try {
          await batchActivate.mutateAsync(ids);
          toast({
              title: 'Accounts activated!',
              description: `${ids.length} accounts have been successfully activated.`,
              status: 'success',
              duration: 2000,
              isClosable: true,
          });
          setSelectedRows([]);
          onActivateModalClose();
      } catch (error) {
          console.error('Error batch activating accounts:', error);
          toast({
              title: 'Batch activation failed!',
              description: getApiErrorMessage(error),
              status: 'error',
              duration: 2000,
              isClosable: true,
          });
      }
  };

  const handleBatchDelete = async () => {
      if (selectedRows.length === 0) {
          toast({
              title: 'No users selected!',
              description: 'Please select at least one user to delete.',
              status: 'warning',
              duration: 2000,
              isClosable: true,
          });
          return;
      }
      onDeleteModalOpen();
  };

  const confirmBatchDelete = async () => {
      const ids = selectedRows.filter((id) => {
          const user = tableData.find((item) => item.id === id);
          return user && user.name !== 'admin';
      });

      if (ids.length === 0) {
          toast({
              title: 'No valid users selected!',
              description: 'Cannot delete admin account.',
              status: 'warning',
              duration: 2000,
              isClosable: true,
          });
          return;
      }

      try {
          await batchDelete.mutateAsync(ids);
          toast({
              title: 'Accounts deleted!',
              description: `${ids.length} accounts have been successfully deleted.`,
              status: 'success',
              duration: 2000,
              isClosable: true,
          });
          setSelectedRows([]);
          onDeleteModalClose();
      } catch (error) {
          console.error('Error batch deleting accounts:', error);
          toast({
              title: 'Batch deletion failed!',
              description: getApiErrorMessage(error),
              status: 'error',
              duration: 2000,
              isClosable: true,
          });
      }
  };

  const handleBatchNotify = async () => {
      if (selectedRows.length === 0) {
          toast({
              title: 'No users selected!',
              description: 'Please select at least one user to notify.',
              status: 'warning',
              duration: 2000,
              isClosable: true,
          });
          return;
      }
      onNotifyModalOpen();
  };

  const handleConfirmNotify = () => {
      // Save selected user IDs to localStorage
      localStorage.setItem('ids', JSON.stringify(selectedRows));
      // Close the confirmation modal and open NotificationModal
      onNotifyModalClose();
      onNotificationModalOpen();
  };

  const columns = generateColumns(
      columnsConfig,
      textColor,
      setData,
      setOriginalData,
      toggleStatusHandler,
      activate,
      deactivate,
      toast,
      handleEdit,
      handleView,
      newUser,
      selectedRows,
      setSelectedRows,
      tableData,
      removeUser,
  );

  const filteredData = React.useMemo(() => {
      if (searchTerm.trim() === '') {
          return originalData;
      }
      return originalData.filter((item) =>
          Object.values(item).some((value) =>
              String(value).toLowerCase().includes(searchTerm.toLowerCase()),
          ),
      );
  }, [searchTerm, originalData]);

  const table = useReactTable({
      data: filteredData,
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

  return (
      <Card
          flexDirection="column"
          w="100%"
          px="0px"
          overflowX={{ sm: 'scroll', lg: 'hidden' }}
      >
          <Flex px="25px" mb="8px" justifyContent="space-between" align="center">
              <Text
                  color={textColor}
                  fontSize="22px"
                  fontWeight="700"
                  lineHeight="100%"
              >
                  User Account Table
              </Text>
          </Flex>

          <Flex px="25px" mb="12px" justifyContent="space-between" align="center">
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
                              phone: '',
                              email: '',
                              status: '',
                              apartmentNumbers: '',
                          });
                      }}
                  >
                      New Account
                  </ActionButton>
                  <ActionButton
                    leftIcon={isAllSelected ? <FiXSquare /> : <FiCheckSquare />}
                    onClick={handleToggleSelectAll}
                  >
                      {isAllSelected ? 'Deselect All' : 'Select All'}
                  </ActionButton>
                  <ActionButton
                    leftIcon={<FiUserCheck />}
                    onClick={handleBatchActivate}
                  >
                      Activate
                  </ActionButton>
                  <ActionButton
                    leftIcon={<FiTrash2 />}
                    onClick={handleBatchDelete}
                  >
                      Delete
                  </ActionButton>
              </Flex>
              <Box w={{ base: '100%', md: '300px' }}>
                  <Input
                      placeholder="Search by username..."
                      onChange={(e) => debouncedSetSearch(e.target.value)}
                      size="sm"
                      bg="whiteAlpha.800"
                      borderRadius="8px"
                      _placeholder={{ color: 'gray.500' }}
                  />
              </Box>
          </Flex>

          {isVisible && (
              <>
                  {queryLoading ? (
                      <Flex justify="center" align="center" py="20px">
                          <Spinner
                              thickness="4px"
                              speed="0.65s"
                              emptyColor="gray.200"
                              color="blue.500"
                              size="xl"
                          />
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
                                  size="sm"
                                  variant="outline"
                              >
                                  Previous
                              </Button>
                              {[...Array(totalPages)].map((_, index) => (
                                  <Button
                                      key={index + 1}
                                      onClick={() => setCurrentPage(index + 1)}
                                      variant={currentPage === index + 1 ? 'solid' : 'outline'}
                                      mx={1}
                                      size="sm"
                                  >
                                      {index + 1}
                                  </Button>
                              ))}
                              <Button
                                  onClick={() =>
                                      setCurrentPage((prev) => Math.min(prev + 1, totalPages))
                                  }
                                  isDisabled={currentPage === totalPages}
                                  ml={2}
                                  size="sm"
                                  variant="outline"
                              >
                                  Next
                              </Button>
                          </Flex>
                      </>
                  )}
              </>
          )}

          <UserModal
              isOpen={isOpen}
              onClose={onClose}
              userData={newUser}
              mode={mode}
              onSubmit={handleSubmit}
              error={error}
          />

          <UserFilterModal
              isOpen={isFilterOpen}
              onClose={onFilterClose}
              onFilterSuccess={handleFilterSuccess}
          />

          <ConfirmModal
              isOpen={isActivateModalOpen}
              onClose={onActivateModalClose}
              title="Confirm Activation"
              message={`Are you sure you want to activate ${selectedRows.length} users?`}
              confirmLabel="Activate"
              onConfirm={confirmBatchActivate}
          />

          <ConfirmModal
              isOpen={isDeleteModalOpen}
              onClose={onDeleteModalClose}
              title="Confirm Deletion"
              message={`Are you sure you want to delete ${selectedRows.length} users?`}
              confirmLabel="Delete"
              onConfirm={confirmBatchDelete}
          />

          <ConfirmModal
              isOpen={isNotifyModalOpen}
              onClose={onNotifyModalClose}
              title="Confirm Notification"
              message={`Are you sure you want to send notifications to ${selectedRows.length} users?`}
              confirmLabel="Notify"
              onConfirm={handleConfirmNotify}
          />

          <NotificationModal
              isOpen={isNotificationModalOpen}
              onClose={() => {
                  onNotificationModalClose();
                  setSelectedRows([]);
              }}
              tableData={tableData}
          />
      </Card>
  );
}
