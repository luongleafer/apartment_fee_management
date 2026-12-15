import {
  Button,
  Flex,
  Input,
  Spinner,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Tr,
  useColorModeValue,
} from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import Card from 'components/card/Card';
import FormErrors from 'components/errors/FormErrors';
import { parseApiError } from 'services/apiErrors';
import { getPageRange } from 'services/pagination';

// Windowed page list copied from views/admin/user/UserTable.js: first/last
// plus current +/-2 with ellipsis markers. Server-side pagination only —
// this component renders the fetched page and never slices/searches/sorts
// client-side. Pagination uses onPageChange when passed (decoupled from the
// search box, which renders only with onSearch), else falls back to onSearch.
export function getPaginationItems(currentPage, totalPages) {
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

export function toFormError(error, isMappedField) {
  const parsed = parseApiError(error);
  const hasFields = Object.keys(parsed.fieldErrors).length > 0;
  // Callers that remap nested server paths (e.g. head.idNumber -> headIdNumber)
  // pass isMappedField: the summary message survives whenever any errors[]
  // entry has no form field, so nothing is silently swallowed. Without a
  // predicate the legacy behaviour is kept (per-field errors only).
  const hasUnmapped = isMappedField
    ? parsed.errors.some((item) => !item.field || !isMappedField(item.field))
    : false;
  return {
    fieldErrors: parsed.fieldErrors,
    // Field errors render per-field; otherwise surface the server message
    // (incl. 409 CONFLICT overlaps).
    message: hasFields && !hasUnmapped ? null : parsed.message,
  };
}

export function isFormError(result) {
  return (
    result &&
    typeof result === 'object' &&
    ('fieldErrors' in result || 'message' in result)
  );
}

export default function ServerTable({
  title,
  columnsConfig = [],
  tableData = [],
  pageMeta,
  queryLoading = false,
  queryError = null,
  emptyText = 'Không tìm thấy bản ghi nào.',
  searchLabel = 'Tìm kiếm',
  searchPlaceholder = 'Tìm kiếm',
  onSearch,
  onPageChange,
  createLabel,
  onCreate,
  onFilter,
  formatCell,
  renderActions,
  headerExtra,
}) {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const borderColor = useColorModeValue('gray.200', 'whiteAlpha.100');
  const [searchTerm, setSearchTerm] = React.useState('');
  const searchTimer = React.useRef(null);

  React.useEffect(() => () => clearTimeout(searchTimer.current), []);

  const page = pageMeta?.page ?? 0;
  const size = pageMeta?.size ?? 20;
  const totalPages = pageMeta?.totalPages ?? 0;
  const totalElements = pageMeta?.totalElements ?? tableData.length;
  const { from, to } = getPageRange({ page, size, totalElements });

  const changePage = (nextPage) =>
    onPageChange ? onPageChange(nextPage) : onSearch?.({ page: nextPage });

  const debouncedSearch = (value) => {
    clearTimeout(searchTimer.current);
    searchTimer.current = setTimeout(() => {
      onSearch?.({ keyword: value, page: 0 });
    }, 300);
  };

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
          {title}
        </Text>
      </Flex>

      <Flex
        px="25px"
        mb="12px"
        justifyContent="space-between"
        align="center"
        flexWrap="wrap"
        gap="8px"
      >
        <Flex align="center" gap="8px" flexWrap="wrap">
          {createLabel && onCreate && (
            <ActionButton onClick={onCreate}>{createLabel}</ActionButton>
          )}
          {onFilter && (
            <ActionButton variant="whiteBrand" onClick={onFilter}>
              Lọc
            </ActionButton>
          )}
          {headerExtra}
        </Flex>
        {onSearch && (
          <Input
            aria-label={searchLabel}
            placeholder={searchPlaceholder}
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
        )}
      </Flex>

      {queryError && (
        <Flex px="25px" mb="8px">
          <FormErrors errors={parseApiError(queryError).message} />
        </Flex>
      )}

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
              <Tr>
                {columnsConfig.map(({ Header, accessor }) => (
                  <Th key={accessor} pe="10px" borderColor={borderColor}>
                    <Text
                      fontSize={{ sm: '10px', lg: '12px' }}
                      color="gray.400"
                    >
                      {Header}
                    </Text>
                  </Th>
                ))}
                {renderActions && (
                  <Th pe="10px" borderColor={borderColor}>
                    <Text
                      fontSize={{ sm: '10px', lg: '12px' }}
                      color="gray.400"
                    >
                      Thao tác
                    </Text>
                  </Th>
                )}
              </Tr>
            </Thead>
            <Tbody>
              {tableData.length === 0 && (
                <Tr>
                  <Td
                    colSpan={columnsConfig.length + (renderActions ? 1 : 0)}
                    textAlign="center"
                  >
                    <Text color={textColor} fontSize="sm" py="16px">
                      {emptyText}
                    </Text>
                  </Td>
                </Tr>
              )}
              {tableData.map((row, rowIndex) => (
                <Tr key={row.id ?? rowIndex}>
                  {columnsConfig.map(({ accessor }) => (
                    <Td
                      key={accessor}
                      fontSize={{ sm: '14px' }}
                      borderColor="transparent"
                    >
                      <Text color={textColor} fontSize="sm" fontWeight="700">
                        {formatCell
                          ? formatCell(row, accessor)
                          : (row[accessor] ?? '')}
                      </Text>
                    </Td>
                  ))}
                  {renderActions && (
                    <Td fontSize={{ sm: '14px' }} borderColor="transparent">
                      {renderActions(row)}
                    </Td>
                  )}
                </Tr>
              ))}
            </Tbody>
          </Table>

          <Flex
            justifyContent="center"
            align="center"
            gap="8px"
            mt={4}
            mb={4}
            flexWrap="wrap"
          >
            <Text fontSize="sm" color={textColor}>
              {totalElements === 0
                ? '0 trong 0'
                : `${from}–${to} trong ${totalElements}`}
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
              onClick={() =>
                changePage(Math.min(page + 1, Math.max(totalPages - 1, 0)))
              }
              isDisabled={totalPages === 0 || page >= totalPages - 1}
              size="sm"
              variant="outline"
            >
              Sau
            </Button>
          </Flex>
        </>
      )}
    </Card>
  );
}
