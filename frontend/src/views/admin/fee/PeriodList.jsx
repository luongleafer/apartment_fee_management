import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Heading,
  HStack,
  Select,
  Spinner,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Tr,
} from '@chakra-ui/react';
import BaseModal from 'components/modals/BaseModal';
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
  const query = usePeriodsQuery(params);
  const detail = usePeriodQuery(selectedId);
  const detailFees = usePeriodFeesQuery(selectedId);
  const notices = usePeriodNoticesQuery(selectedId, noticeParams, noticesOpen);
  const noticePageRange = getPageRange(notices.data || noticeParams);
  const mutations = usePeriodMutations();
  const rows = query.data?.content || [];
  const pageRange = getPageRange(query.data || { page: params.page, size: params.size });
  const currentPeriod = detail.data || rows.find((row) => row.id === selectedId);

  const applyFilter = (key, value) =>
    setParams((current) => ({ ...current, page: 0, [key]: value || undefined }));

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

  if (query.isLoading) return <Spinner aria-label="Đang tải đợt thu" />;
  if (query.isError) {
    return <Alert status="error">{parseApiError(query.error).message || 'Không tải được danh sách đợt thu.'}</Alert>;
  }

  return (
    <Box>
      <HStack mb={4} wrap="wrap">
        <Select
          aria-label="Lọc loại đợt thu"
          value={params.type || ''}
          maxW="220px"
          onChange={(event) => applyFilter('type', event.target.value)}
        >
          <option value="">Tất cả loại đợt</option>
          <option value="MONTHLY">{formatEnumLabel('MONTHLY')}</option>
          <option value="CAMPAIGN">{formatEnumLabel('CAMPAIGN')}</option>
        </Select>
        <Select
          aria-label="Lọc trạng thái đợt thu"
          value={params.status || ''}
          maxW="220px"
          onChange={(event) => applyFilter('status', event.target.value)}
        >
          <option value="">Tất cả trạng thái</option>
          {['DRAFT', 'OPEN', 'CLOSED'].map((status) => (
            <option key={status} value={status}>{formatEnumLabel(status)}</option>
          ))}
        </Select>
        {canWrite && <Button onClick={openCreate}>Tạo đợt thu</Button>}
      </HStack>
      {canWrite && formError && !modalOpen && <Alert status="error" mb={3}>{formError.message}</Alert>}
      <Table variant="simple">
        <Thead>
          <Tr>
            <Th>Tên</Th><Th>Loại</Th><Th>Ngày bắt đầu</Th><Th>Ngày kết thúc</Th><Th>Hạn nộp</Th><Th>Trạng thái</Th>
            {(canWrite || canPublishClose) && <Th>Thao tác</Th>}
          </Tr>
        </Thead>
        <Tbody>
          {rows.length === 0 && (
            <Tr><Td colSpan={canWrite || canPublishClose ? 7 : 6}>Chưa có đợt thu nào</Td></Tr>
          )}
          {rows.map((row) => (
            <Tr key={row.id}>
              <Td>
                <Button variant="link" onClick={() => setSelectedId(row.id)}>{row.name}</Button>
              </Td>
              <Td>{formatEnumLabel(row.type)}</Td>
              <Td>{formatDate(row.startDate)}</Td>
              <Td>{formatDate(row.endDate)}</Td>
              <Td>{formatDate(row.paymentDueDate)}</Td>
              <Td>{formatEnumLabel(row.status)}</Td>
              {(canWrite || canPublishClose) && (
                <Td>
                  {canPublishClose && <PeriodActions period={row} canPublishClose={canPublishClose} />}
                  {canWrite && row.status === 'DRAFT' && (
                    <Button size="sm" onClick={() => setSelectedId(row.id)}>Chi tiết để sửa</Button>
                  )}
                  {canWrite && row.status === 'OPEN' && (
                    <Button size="sm" onClick={() => setSelectedId(row.id)}>Sửa tên/hạn nộp</Button>
                  )}
                </Td>
              )}
            </Tr>
          ))}
        </Tbody>
      </Table>
      <HStack mt={3}>
        <Button size="sm" isDisabled={params.page === 0} onClick={() => setParams((p) => ({ ...p, page: p.page - 1 }))}>
          Trước
        </Button>
        <Text aria-live="polite">
          {pageRange.from}–{pageRange.to} / {query.data?.totalElements || 0}
        </Text>
        <Button size="sm" isDisabled={(query.data?.totalPages || 0) <= params.page + 1} onClick={() => setParams((p) => ({ ...p, page: p.page + 1 }))}>
          Sau
        </Button>
      </HStack>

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
