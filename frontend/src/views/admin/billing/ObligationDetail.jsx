import React from 'react';
import { Box, Heading, Text, VStack } from '@chakra-ui/react';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { remainingForObligation } from './paymentValidation';

// M4-04: nested apartment {id,code} per billing.md:259-262 is primary;
// flat apartmentCode/apartmentId are defensive fallbacks only (the
// documented householdId snapshot field is never shown as the apartment).
export default function ObligationDetail({ obligation }) {
  if (!obligation) return <Text>Chọn một khoản phải nộp</Text>;
  const apartmentLabel = obligation.apartment?.code ?? obligation.apartment?.id
    ?? obligation.apartmentCode ?? obligation.apartmentId;
  return (
    <Box mt={6}>
      <Heading size="md">Chi tiết khoản phải nộp</Heading>
      <VStack align="stretch" spacing={2} mt={3}>
        <Text>Đợt thu: {obligation.collectionPeriod?.name ?? obligation.periodId ?? '—'}</Text>
        <Text>Loại phí: {obligation.feeType?.name ?? obligation.feeTypeId ?? '—'}</Text>
        <Text>Mã căn hộ: {apartmentLabel ?? '—'}</Text>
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
