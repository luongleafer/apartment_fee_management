import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Flex,
  Heading,
  HStack,
  Spinner,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Tr,
  useDisclosure,
} from '@chakra-ui/react';
import BaseModal from 'components/modals/BaseModal';
import ServerTable from 'components/tables/ServerTable';
import { getPageRange } from 'services/pagination';
import { parseApiError } from 'services/apiErrors';
import { formatDate, formatEnumLabel, formatVnd } from 'utils/formatters';
import {
  usePeriodFeesQuery,
  usePeriodMutations,
  usePeriodQuery,
  usePeriodsQuery,
} from 'hooks/admin/useAdminFee';
import { usePeriodNoticesQuery } from 'hooks/admin/useAdminBilling';
import PeriodActions from 'views/admin/billing/PeriodActions';
import PeriodNoticePrintView from 'views/admin/billing/PeriodNoticePrintView';
import PeriodModal from './PeriodModal';
import { PeriodFilterModal } from './FilterModal';
import { periodColumns } from './ColumnsData';

function feeTypeId(fee) {
  return fee.feeTypeId ?? fee.id;
}

function buildFeeChanges(currentFees, requestedFees) {
  const currentById = new Map(currentFees.map((fee) => [Number(feeTypeId(fee)), fee]));
  const requestedById = new Map(requestedFees.map((fee) => [Number(fee.feeTypeId), fee]));
  const changes = [];

  currentFees.forEach((fee) => {
    const id = Number(feeTypeId(fee));
    if (!requestedById.has(id)) changes.push({ feeTypeId: id, action: 'delete' });
  });
  requestedFees.forEach((fee) => {
    const id = Number(fee.feeTypeId);
    const previous = currentById.get(id);
    if (!previous) {
      changes.push({
        feeTypeId: id,
        action: 'update',
        ...(fee.overrideUnitPrice === null ? {} : { overrideUnitPrice: fee.overrideUnitPrice }),
      });
      return;
    }
    if (fee.overrideUnitPrice !== null && Number(fee.overrideUnitPrice) !== Number(previous.unitPrice)) {
      changes.push({ feeTypeId: id, action: 'update', overrideUnitPrice: fee.overrideUnitPrice });
    }
  });
  return changes;
}

export default function PeriodList({
  canWrite = false,
  canPublishClose = false,
  canPrintNotices = false,
}) {
  const [params, setParams] = useState({ page: 0, size: 20 });
  const [selectedId, setSelectedId] = useState(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [pendingCreatedPeriodId, setPendingCreatedPeriodId] = useState(null);
  const [formError, setFormError] = useState(null);
  const [noticesOpen, setNoticesOpen] = useState(false);
  const [noticeParams, setNoticeParams] = useState({
    apartmentId: '',
    onlyUnpaid: true,
    page: 0,
    size: 20,
    sort: 'apartmentId,asc',
  });
  const periodFilterModal = useDisclosure();
  const query = usePeriodsQuery(params);
  const detail = usePeriodQuery(selectedId);
  const detailFees = usePeriodFeesQuery(selectedId);
  const notices = usePeriodNoticesQuery(selectedId, noticeParams, noticesOpen);
  const noticePageRange = getPageRange(notices.data || noticeParams);
  const mutations = usePeriodMutations();
  const rows = query.data?.content || [];
  const currentPeriod = detail.data || rows.find((row) => row.id === selectedId);

  // Pick only known keys (the modal also sends filterLogic, never forwarded).
  const handleFilterSuccess = (values = {}) =>
    setParams((current) => ({
      ...current,
      page: 0,
      type: values.type || undefined,
      status: values.status || undefined,
    }));

  const handlePageChange = (page) =>
    setParams((current) => ({ ...current, page }));

  const formatCell = (row, accessor) => {
    switch (accessor) {
      case 'name':
        return row.name ?? '';
      case 'type':
      case 'status':
        return formatEnumLabel(row[accessor]);
      case 'startDate':
      case 'endDate':
      case 'paymentDueDate':
        return formatDate(row[accessor]);
      default:
        return row[accessor] ?? '';
    }
  };

  const selectionLabel = (row) => {
    if (canWrite && row.status === 'DRAFT') return 'Chi tiết để sửa';
    if (canWrite && row.status === 'OPEN') return 'Sửa tên/hạn nộp';
    return 'Xem';
  };

  const openCreate = () => {
    setEditing(null);
    setPendingCreatedPeriodId(null);
    setFormError(null);
    setModalOpen(true);
  };
  const openEdit = () => {
    if (!currentPeriod || !detailFees.isSuccess) return;
    setEditing({ ...currentPeriod, periodFees: detailFees.data || [] });
    setPendingCreatedPeriodId(null);
    setFormError(null);
    setModalOpen(true);
  };

  const handleSave = async (payload) => {
    setFormError(null);
    let periodCreatedInThisSave = false;
    try {
      let period;
      if (editing?.id) {
        const { fees, ...periodFields } = payload;
        const editableFields = editing.status === 'OPEN'
          ? { name: periodFields.name, paymentDueDate: periodFields.paymentDueDate }
          : periodFields;
        await mutations.update.mutateAsync({ id: editing.id, payload: editableFields });
        if (editing.status === 'DRAFT') {
          const changes = buildFeeChanges(editing.periodFees || [], fees || []);
          if (changes.length > 0) {
            await mutations.updateFees.mutateAsync({ id: editing.id, fees: changes });
          }
        }
        period = editing;
      } else if (pendingCreatedPeriodId !== null) {
        const { fees, ...periodFields } = payload;
        await mutations.update.mutateAsync({
          id: pendingCreatedPeriodId,
          payload: periodFields,
        });
        period = { id: pendingCreatedPeriodId };
        const feeChanges = (fees || []).map((fee) => ({
          feeTypeId: fee.feeTypeId,
          action: 'update',
          ...(fee.overrideUnitPrice === null ? {} : { overrideUnitPrice: fee.overrideUnitPrice }),
        }));
        if (feeChanges.length > 0) {
          await mutations.updateFees.mutateAsync({ id: period.id, fees: feeChanges });
        }
      } else {
        period = await mutations.create.mutateAsync(payload);
        periodCreatedInThisSave = true;
        if (period?.id === undefined || period?.id === null) {
          throw new Error('Không nhận được mã đợt thu mới.');
        }
        const feeChanges = (payload.fees || []).map((fee) => ({
          feeTypeId: fee.feeTypeId,
          action: 'update',
          ...(fee.overrideUnitPrice === null ? {} : { overrideUnitPrice: fee.overrideUnitPrice }),
        }));
        if (feeChanges.length > 0) {
          setPendingCreatedPeriodId(period.id);
          await mutations.updateFees.mutateAsync({ id: period.id, fees: feeChanges });
        }
      }
      if (period.id !== undefined) setSelectedId(period.id);
      setPendingCreatedPeriodId(null);
      setModalOpen(false);
    } catch (error) {
      const parsedError = parseApiError(error);
      setFormError(periodCreatedInThisSave || pendingCreatedPeriodId !== null
        ? {
          ...parsedError,
          message: `Đợt thu đã được tạo; chưa lưu được danh sách phí. Hãy lưu lại để thử tiếp. ${parsedError.message || ''}`.trim(),
        }
        : parsedError);
    }
  };

  return (
    <Box>
      {canWrite && formError && !modalOpen && <Alert status="error" mb={3}>{formError.message}</Alert>}
      <ServerTable
        title="Đợt thu"
        columnsConfig={periodColumns}
        tableData={rows}
        pageMeta={query.data}
        queryLoading={query.isLoading}
        queryError={query.error}
        emptyText="Chưa có đợt thu nào"
        onPageChange={handlePageChange}
        createLabel={canWrite ? 'Tạo đợt thu' : undefined}
        onCreate={openCreate}
        onFilter={periodFilterModal.onOpen}
        formatCell={formatCell}
        renderActions={(row) => (
          <Flex gap="4px" flexWrap="wrap">
            <Button size="sm" onClick={() => setSelectedId(row.id)}>
              {selectionLabel(row)}
            </Button>
            {canPublishClose && <PeriodActions period={row} canPublishClose={canPublishClose} />}
          </Flex>
        )}
      />

      <PeriodFilterModal
        key={String(periodFilterModal.isOpen)}
        isOpen={periodFilterModal.isOpen}
        onClose={periodFilterModal.onClose}
        onFilterSuccess={handleFilterSuccess}
        initialValues={{
          type: params.type ?? 'None',
          status: params.status ?? 'None',
        }}
      />

      {selectedId !== null && (
        <Box mt={6} borderWidth="1px" borderRadius="md" p={4}>
          {detail.isLoading ? (
            <Spinner aria-label="Đang tải chi tiết đợt thu" />
          ) : detail.isError ? (
            <Alert status="error">{parseApiError(detail.error).message || 'Không tải được chi tiết đợt thu.'}</Alert>
          ) : currentPeriod ? (
            <>
              <HStack justify="space-between" wrap="wrap">
                <Heading size="md">{currentPeriod.name}</Heading>
                <HStack>
                  {canWrite && ['DRAFT', 'OPEN'].includes(currentPeriod.status) && (
                    <Button size="sm" onClick={openEdit} isDisabled={!detailFees.isSuccess}>
                      {currentPeriod.status === 'DRAFT' ? 'Sửa đợt thu' : 'Sửa tên/hạn nộp'}
                    </Button>
                  )}
                  {canPublishClose && <PeriodActions period={currentPeriod} canPublishClose={canPublishClose} />}
                  {canPrintNotices && currentPeriod.status !== 'DRAFT' && (
                    <Button size="sm" onClick={() => setNoticesOpen(true)}>In thông báo thu tiền</Button>
                  )}
                </HStack>
              </HStack>
              {detailFees.isLoading ? (
                <Spinner mt={3} aria-label="Đang tải các loại phí trong đợt" />
              ) : detailFees.isError ? (
                <Alert status="error" mt={3}>{parseApiError(detailFees.error).message || 'Không tải được danh sách phí của đợt.'}</Alert>
              ) : (
                <Table variant="simple" mt={3}>
                  <Thead><Tr><Th>Loại phí</Th><Th>Cách tính</Th><Th>Đơn giá áp dụng</Th></Tr></Thead>
                  <Tbody>
                    {(detailFees.data || []).length === 0 && (
                      <Tr><Td colSpan={3}>Chưa có loại phí trong đợt thu</Td></Tr>
                    )}
                    {(detailFees.data || []).map((fee) => (
                      <Tr key={feeTypeId(fee)}>
                        <Td>{fee.name || `Mã loại phí ${feeTypeId(fee)}`}</Td>
                        <Td>{formatEnumLabel(fee.calcMethod)}</Td>
                        <Td>{formatVnd(fee.unitPrice)}</Td>
                      </Tr>
                    ))}
                  </Tbody>
                </Table>
              )}
            </>
          ) : null}
        </Box>
      )}

      {canWrite && (
        <PeriodModal
          key={`${editing?.id ?? 'new'}-${modalOpen}`}
          isOpen={modalOpen}
          onClose={() => {
            setModalOpen(false);
            setPendingCreatedPeriodId(null);
          }}
          initialValues={editing || {}}
          onSave={handleSave}
          isSaving={mutations.create.isPending || mutations.update.isPending || mutations.updateFees.isPending}
          serverErrors={formError}
        />
      )}
      {canPrintNotices && currentPeriod && (
        <BaseModal
          isOpen={noticesOpen}
          onClose={() => setNoticesOpen(false)}
          title="Thông báo thu tiền"
          size="xl"
        >
          <HStack mb={3} wrap="wrap">
            <label>
              <input
                type="checkbox"
                aria-label="Chỉ hiển thị căn hộ còn nợ"
                checked={noticeParams.onlyUnpaid}
                onChange={(event) => setNoticeParams((p) => ({ ...p, onlyUnpaid: event.target.checked, page: 0 }))}
              />{' '}
              Chỉ căn còn nợ
            </label>
            <input
              aria-label="Mã căn hộ thông báo"
              type="number"
              placeholder="Mã căn hộ (tùy chọn)"
              value={noticeParams.apartmentId}
              onChange={(event) => setNoticeParams((p) => ({ ...p, apartmentId: event.target.value, page: 0 }))}
            />
          </HStack>
          {notices.isLoading ? (
            <Spinner aria-label="Đang tải thông báo thu tiền" />
          ) : notices.isError ? (
            <Alert status="error">{parseApiError(notices.error).message || 'Không tải được thông báo thu tiền.'}</Alert>
          ) : (
            <>
              <PeriodNoticePrintView period={currentPeriod} noticeData={notices.data} />
              <HStack mt={3}>
                <Button size="sm" isDisabled={noticeParams.page === 0} onClick={() => setNoticeParams((p) => ({ ...p, page: p.page - 1 }))}>Trước</Button>
                <Text aria-live="polite">{noticePageRange.from}–{noticePageRange.to} / {notices.data?.totalElements || 0}</Text>
                <Button size="sm" isDisabled={(notices.data?.totalPages || 0) <= noticeParams.page + 1} onClick={() => setNoticeParams((p) => ({ ...p, page: p.page + 1 }))}>Sau</Button>
              </HStack>
            </>
          )}
        </BaseModal>
      )}
    </Box>
  );
}
