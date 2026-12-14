import React from 'react';
import { Box, Button, Heading, Text, VStack } from '@chakra-ui/react';
import { formatDate, formatEnumLabel, formatVnd } from 'utils/formatters';

// Renders the documented paginated notices payload (billing.md
// "GET /periods/{id}/notices"):
// { content: [{ collectionPeriod, apartment, householdId, recipient,
//   items: [{obligationId, feeType, unitPrice, quantity, amountDue,
//   amountPaid, amountRemaining, status}], totalAmountDue, totalAmountPaid,
//   totalAmountRemaining }], page, size, totalElements, totalPages }
function noticeRows(data) {
  if (Array.isArray(data)) return data;
  if (Array.isArray(data?.content)) return data.content;
  return [];
}

export default function PeriodNoticePrintView({ period, notices, noticeData }) {
  const payload = noticeData === undefined ? notices : noticeData;
  const rows = noticeRows(payload);
  const headerPeriod = rows[0]?.collectionPeriod || period;
  const handlePrint = () => {
    if (typeof window !== 'undefined' && window.print) window.print();
  };

  return (
    <Box className="period-notice-print-view">
      <Heading size="md">Thông báo thu tiền</Heading>
      <VStack align="stretch" spacing={2} mt={3}>
        {headerPeriod?.name && <Text>Đợt thu: {headerPeriod.name}</Text>}
        {headerPeriod?.paymentDueDate && <Text>Hạn nộp: {formatDate(headerPeriod.paymentDueDate)}</Text>}
        {headerPeriod?.type && <Text>Loại đợt thu: {formatEnumLabel(headerPeriod.type)}</Text>}
        {rows.length === 0 ? (
          <Text>Chưa có thông báo thu tiền nào.</Text>
        ) : (
          rows.map((row, index) => (
            <Box key={row.householdId ?? row.apartment?.id ?? index} borderWidth="1px" borderRadius="md" p={3}>
              <Text fontWeight="semibold">
                Căn hộ: {row.apartment?.code ?? row.apartment?.id ?? ''}
                {row.recipient?.fullName ? ` — Người nhận: ${row.recipient.fullName}` : ''}
              </Text>
              {(row.items || []).map((item) => (
                <Text key={item.obligationId} fontSize="sm">
                  {item.feeType?.name || ''}: {formatVnd(item.amountDue)} (đã nộp {formatVnd(item.amountPaid)}, còn lại {formatVnd(item.amountRemaining)})
                  {item.status ? ` — ${formatEnumLabel(item.status)}` : ''}
                </Text>
              ))}
              <Text fontSize="sm" fontWeight="semibold">
                Tổng phải nộp: {formatVnd(row.totalAmountDue)} · Đã nộp: {formatVnd(row.totalAmountPaid)} · Còn lại: {formatVnd(row.totalAmountRemaining)}
              </Text>
            </Box>
          ))
        )}
      </VStack>
      <Button mt={4} onClick={handlePrint}>In</Button>
    </Box>
  );
}
