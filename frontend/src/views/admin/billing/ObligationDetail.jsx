import React from 'react';
import { Box, Heading, Text, VStack } from '@chakra-ui/react';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { remainingForObligation } from './paymentValidation';

// M4-04 boilerplate: snapshot layout. ADR 0009 — apartmentId ?? householdId.
export default function ObligationDetail({ obligation }) {
  if (!obligation) return <Text>Chọn một khoản phải nộp</Text>;
  const hasApartment = obligation.apartmentId !== null && obligation.apartmentId !== undefined;
  const scopeId = hasApartment ? obligation.apartmentId : obligation.householdId;
  return (
    <Box mt={6}>
      <Heading size="md">Chi tiết khoản phải nộp</Heading>
      <VStack align="stretch" spacing={2} mt={3}>
        <Text>Đợt thu: {obligation.collectionPeriod?.name ?? obligation.periodId ?? '—'}</Text>
        <Text>Loại phí: {obligation.feeType?.name ?? obligation.feeTypeId ?? '—'}</Text>
        {hasApartment ? (
          <Text>Mã căn hộ: {scopeId ?? '—'}</Text>
        ) : (
          <Text>Mã hộ gia đình (bản chụp): {scopeId ?? '—'}</Text>
        )}
        <Text>Số lượng: {obligation.quantity ?? '—'}</Text>
        <Text>Đơn giá: {formatVnd(obligation.unitPrice)}</Text>
        <Text>Số tiền phải nộp: {formatVnd(obligation.amountDue)}</Text>
        <Text>Số tiền đã nộp: {formatVnd(obligation.amountPaid)}</Text>
        <Text>Còn lại: {formatVnd(remainingForObligation(obligation))}</Text>
        <Text>Trạng thái: {formatEnumLabel(obligation.status)}</Text>
      </VStack>
    </Box>
  );
}
