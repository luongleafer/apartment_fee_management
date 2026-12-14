import {
  Flex,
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
  useToast,
} from '@chakra-ui/react';
import * as React from 'react';
import { FiPlus } from 'react-icons/fi';
import { parseApiError } from 'services/apiErrors';
import { getPageRange } from 'services/pagination';
import { useUserMutations } from 'hooks/admin/useAdminUsers';
import { getAdminUser } from 'services/identityApi';
import { can } from 'constants/policy';
import { ACTIONS } from 'constants/policy';
import Card from 'components/card/Card';
import ActionButton from 'components/buttons/ActionButton';
import ConfirmModal from 'components/modals/ConfirmModal';
import FormErrors from 'components/errors/FormErrors';
import UserModal, { ChangeRoleModal, ResetPasswordModal } from './UserModal';
import UserFilterModal from './FilterModal';
import UserRowActions from './IconButton';
import { formatDateTime, formatEnumLabel } from 'utils/formatters';

const EMPTY_ACCOUNT = {};

function cellValue(account, accessor) {
  if (accessor === 'lastLoginAt' || accessor === 'createdAt') {
    return account[accessor] ? formatDateTime(account[accessor]) : '';
  }
  if (accessor === 'role' || accessor === 'status') {
    return formatEnumLabel(account[accessor]);
  }
  return account[accessor] ?? '';
}

function toFormError(error) {
  const parsed = parseApiError(error);
  const hasFields = Object.keys(parsed.fieldErrors).length > 0;
  return {
    fieldErrors: parsed.fieldErrors,
    // Field errors render per-field; otherwise surface the server message
    // (incl. 409 CONFLICT and 422 SELF_MODIFICATION_NOT_ALLOWED / LAST_ADMIN).
    message: hasFields ? null : parsed.message,
  };
}

// Windowed page list: first/last plus current ±2, with ellipsis markers for
// gaps. Keeps the control count bounded for large totalPages.
function getPaginationItems(currentPage, totalPages) {
  if (!totalPages || totalPages <= 1) {
    return totalPages === 1 ? [0] : [];
  }
  const pages = new Set([
    0,
    totalPages - 1,
    currentPage - 2,
    currentPage - 1,
    currentPage,
    currentPage + 1,
    currentPage + 2,
  ]);
  const sorted = [...pages]
    .filter((p) => p >= 0 && p < totalPages)
    .sort((a, b) => a - b);
  const items = [];
  sorted.forEach((p, index) => {
    if (index > 0 && p - sorted[index - 1] > 1) items.push('ellipsis');
    items.push(p);
  });
  return items;
}

export default function ColumnTable({
  tableData = [],
  columnsConfig = [],
  pageMeta,
  queryLoading = false,
  queryError = null,
  currentUser = null,
  currentFilters = {},
  onParamsChange,
  onFilterChange,
}) {
  const mutations = useUserMutations();
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const borderColor = useColorModeValue('gray.200', 'whiteAlpha.100');
  const toast = useToast();
  const canManage = can(currentUser?.role, ACTIONS.ACCOUNT_MANAGE);

  const [mode, setMode] = React.useState('');
  const [selected, setSelected] = React.useState(null);
  const [searchTerm, setSearchTerm] = React.useState('');
  const [statusTarget, setStatusTarget] = React.useState(null);
  const [statusError, setStatusError] = React.useState(null);
  const [detailError, setDetailError] = React.useState(null);

  const accountModal = useDisclosure();
  const filterModal = useDisclosure();
  const roleModal = useDisclosure();
  const resetModal = useDisclosure();
  const statusModal = useDisclosure();

  const page = pageMeta?.page ?? 0;
  const size = pageMeta?.size ?? 20;
  const totalPages = pageMeta?.totalPages ?? 0;
  const totalElements = pageMeta?.totalElements ?? tableData.length;
  const { from, to } = getPageRange({ page, size, totalElements });

  const changePage = (nextPage) => {
    onParamsChange?.({ page: nextPage });
  };

  const searchTimer = React.useRef(null);

  React.useEffect(() => {
    return () => clearTimeout(searchTimer.current);
  }, []);

  const handleFilterSuccess = (filters = {}) => {
    clearTimeout(searchTimer.current);
    const picked = {
      keyword: filters.keyword || '',
      role: filters.role || '',
      status: filters.status || '',
    };
    // Keep the search box in sync with the applied query (incl. reset/empty).
    setSearchTerm(picked.keyword);
    if (onFilterChange) onFilterChange(picked);
    else onParamsChange?.({ ...picked, page: 0 });
  };
  const debouncedSearch = (value) => {
    clearTimeout(searchTimer.current);
    searchTimer.current = setTimeout(() => {
      if (onFilterChange) onFilterChange({ keyword: value, page: 0 });
      else onParamsChange?.({ keyword: value, page: 0 });
    }, 300);
  };

  const openCreate = () => {
    setMode('create');
    setSelected(null);
    accountModal.onOpen();
  };

  const openWithDetail = async (account, nextMode) => {
    try {
      const detail = await getAdminUser(account.id);
      setDetailError(null);
      setSelected(detail || account);
      setMode(nextMode);
      accountModal.onOpen();
    } catch (error) {
      const parsed = parseApiError(error);
      toast({
        title: 'Thất bại!',
        description: parsed.message,
        status: 'error',
        duration: 3000,
        isClosable: true,
      });
      setDetailError(parsed.message);
    }
  };

  const handleAccountSubmit = async (formData) => {
    try {
      if (mode === 'create') {
        return await mutations.create.mutateAsync({
          username: formData.username?.trim(),
          fullName: formData.fullName?.trim(),
          email: formData.email?.trim() || null,
          phone: formData.phone?.trim() || null,
          role: formData.role,
          ...(typeof formData.temporaryPassword === 'string' &&
          formData.temporaryPassword !== ''
            ? { temporaryPassword: formData.temporaryPassword }
            : {}),
        });
      } else if (mode === 'edit') {
        await mutations.update.mutateAsync({
          id: selected.id,
          payload: {
            fullName: formData.fullName?.trim(),
            email: formData.email?.trim() || null,
            phone: formData.phone?.trim() || null,
          },
        });
      }
      return null;
    } catch (error) {
      return toFormError(error);
    }
  };

  const handleRoleSubmit = async ({ role }) => {
    try {
      await mutations.changeRole.mutateAsync({ id: selected.id, role });
      return null;
    } catch (error) {
      return toFormError(error);
    }
  };

  const handleResetSubmit = async (payload = {}) => {
    try {
      return await mutations.resetPassword.mutateAsync({
        id: selected.id,
        temporaryPassword: payload?.temporaryPassword,
      });
    } catch (error) {
      return toFormError(error);
    }
  };

  const statusInFlight = React.useRef(false);
  const confirmStatusToggle = async () => {
    if (!statusTarget || mutations.changeStatus.isPending || statusInFlight.current) return;
    statusInFlight.current = true;
    const nextStatus = statusTarget.status === 'ACTIVE' ? 'LOCKED' : 'ACTIVE';
    try {
      await mutations.changeStatus.mutateAsync({
        id: statusTarget.id,
        status: nextStatus,
      });
      setStatusError(null);
      statusModal.onClose();
    } catch (error) {
      const parsed = parseApiError(error);
      setStatusError(parsed.message);
      toast({
        title: 'Thao tác thất bại!',
        description: parsed.message,
        status: 'error',
        duration: 3000,
        isClosable: true,
      });
    } finally {
      statusInFlight.current = false;
    }
  };

  return (
    <Card flexDirection="column" w="100%" px="0px" overflowX={{ sm: 'scroll', lg: 'hidden' }}>
      <Flex px="25px" mb="8px" justifyContent="space-between" align="center">
        <Text color={textColor} fontSize="22px" fontWeight="700" lineHeight="100%">
          Bảng tài khoản người dùng
        </Text>
      </Flex>

      <Flex px="25px" mb="12px" justifyContent="space-between" align="center" flexWrap="wrap" gap="8px">
        <Flex align="center" gap="8px" flexWrap="wrap">
          {canManage && (
            <ActionButton leftIcon={<FiPlus />} onClick={openCreate}>
              Tài khoản mới
            </ActionButton>
          )}
          <ActionButton variant="whiteBrand" onClick={filterModal.onOpen}>
            Lọc
          </ActionButton>
        </Flex>
        <Input
          aria-label="Tìm kiếm tài khoản"
          placeholder="Tìm theo tên đăng nhập hoặc họ và tên"
          value={searchTerm}
          onChange={(e) => {
            setSearchTerm(e.target.value);
            debouncedSearch(e.target.value);
          }}
          size="sm"
          w={{ base: '100%', md: '300px' }}
          bg="whiteAlpha.800"
          borderRadius="8px"
          _placeholder={{ color: 'gray.500' }}
        />
      </Flex>

      {detailError && (
        <Flex px="25px" mb="8px">
          <FormErrors errors={detailError} />
        </Flex>
      )}
      {statusError && (
        <Flex px="25px" mb="8px">
          <FormErrors errors={statusError} />
        </Flex>
      )}
      {queryError && (
        <Flex px="25px" mb="8px">
          <FormErrors errors={parseApiError(queryError).message} />
        </Flex>
      )}

      {queryLoading ? (
        <Flex justify="center" align="center" py="20px">
          <Spinner thickness="4px" speed="0.65s" emptyColor="gray.200" color="blue.500" size="xl" />
        </Flex>
      ) : (
        <>
          <Table variant="simple" color="gray.500" mb="24px" mt="12px">
            <Thead>
              <Tr>
                {columnsConfig.map(({ Header, accessor }) => (
                  <Th key={accessor} pe="10px" borderColor={borderColor}>
                    <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
                      {Header}
                    </Text>
                  </Th>
                ))}
                <Th pe="10px" borderColor={borderColor}>
                  <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
                    Thao tác
                  </Text>
                </Th>
              </Tr>
            </Thead>
            <Tbody>
              {tableData.length === 0 && (
                <Tr>
                  <Td colSpan={columnsConfig.length + 1} textAlign="center">
                    <Text color={textColor} fontSize="sm" py="16px">
                      Không tìm thấy tài khoản nào.
                    </Text>
                  </Td>
                </Tr>
              )}
              {tableData.map((account) => (
                <Tr key={account.id}>
                  {columnsConfig.map(({ accessor }) => (
                    <Td key={accessor} fontSize={{ sm: '14px' }} borderColor="transparent">
                      <Text color={textColor} fontSize="sm" fontWeight="700">
                        {cellValue(account, accessor)}
                      </Text>
                    </Td>
                  ))}
                  <Td fontSize={{ sm: '14px' }} borderColor="transparent">
                    <UserRowActions
                      account={account}
                      rows={tableData}
                      currentUser={currentUser}
                      canManage={canManage}
                      onView={(row) => openWithDetail(row, 'view')}
                      onEdit={(row) => openWithDetail(row, 'edit')}
                      onChangeRole={(row) => {
                        setSelected(row);
                        roleModal.onOpen();
                      }}
                      onToggleStatus={(row) => {
                        setStatusTarget(row);
                        setStatusError(null);
                        statusModal.onOpen();
                      }}
                      onResetPassword={(row) => {
                        setSelected(row);
                        resetModal.onOpen();
                      }}
                    />
                  </Td>
                </Tr>
              ))}
            </Tbody>
          </Table>

          <Flex justifyContent="center" align="center" gap="8px" mt={4} mb={4} flexWrap="wrap">
            <Text fontSize="sm" color={textColor}>
              {totalElements === 0 ? '0 trong 0' : `${from}–${to} trong ${totalElements}`}
            </Text>
            <Button
              onClick={() => changePage(Math.max(page - 1, 0))}
              isDisabled={page <= 0}
              size="sm"
              variant="outline"
            >
              Trước
            </Button>
            {getPaginationItems(page, totalPages).map((item, index) =>
              item === 'ellipsis' ? (
                <Button
                  key={`ellipsis-${index}`}
                  isDisabled
                  size="sm"
                  variant="outline"
                  aria-label="Thêm trang"
                >
                  …
                </Button>
              ) : (
                <Button
                  key={item}
                  onClick={() => changePage(item)}
                  variant={page === item ? 'solid' : 'outline'}
                  size="sm"
                  aria-label={`Trang ${item + 1}`}
                  aria-current={page === item ? 'page' : undefined}
                >
                  {item + 1}
                </Button>
              ),
            )}
            <Button
              onClick={() => changePage(Math.min(page + 1, Math.max(totalPages - 1, 0)))}
              isDisabled={totalPages === 0 || page >= totalPages - 1}
              size="sm"
              variant="outline"
            >
              Sau
            </Button>
          </Flex>
        </>
      )}

      <UserModal
        isOpen={accountModal.isOpen}
        onClose={accountModal.onClose}
        mode={mode}
        userData={selected || EMPTY_ACCOUNT}
        onSubmit={handleAccountSubmit}
      />
      <ChangeRoleModal
        isOpen={roleModal.isOpen}
        onClose={roleModal.onClose}
        userData={selected || EMPTY_ACCOUNT}
        onSubmit={handleRoleSubmit}
      />
      <ResetPasswordModal
        isOpen={resetModal.isOpen}
        onClose={resetModal.onClose}
        userData={selected || EMPTY_ACCOUNT}
        onSubmit={handleResetSubmit}
      />
      <UserFilterModal
        key={String(filterModal.isOpen)}
        isOpen={filterModal.isOpen}
        onClose={filterModal.onClose}
        onFilterSuccess={handleFilterSuccess}
        initialValues={{
          keyword: searchTerm || currentFilters.keyword || '',
          role: currentFilters.role || '',
          status: currentFilters.status || '',
        }}
      />
      <ConfirmModal
        isOpen={statusModal.isOpen}
        onClose={statusModal.onClose}
        title={statusTarget?.status === 'ACTIVE' ? 'Xác nhận khóa' : 'Xác nhận mở khóa'}
        message={
          statusTarget?.status === 'ACTIVE'
            ? `Khóa tài khoản ${statusTarget?.username || ''}?`
            : `Mở khóa tài khoản ${statusTarget?.username || ''}?`
        }
        confirmLabel={statusTarget?.status === 'ACTIVE' ? 'Khóa' : 'Mở khóa'}
        cancelLabel="Hủy"
        onConfirm={confirmStatusToggle}
        isConfirming={mutations.changeStatus.isPending}
      />
    </Card>
  );
}
