import React from 'react';
import { Box, Button, Heading, Text, VStack } from '@chakra-ui/react';
import { formatDateTime, formatEnumLabel, formatVnd } from 'utils/formatters';

// M4-10 boilerplate: render receipt JSON in browser; fields optional-chained.
// Receipt JSON fields are still TODO in billing.md — the names read here are
// guessed/ERD-backed placeholders pending the real contract, not established.
export default function ReceiptPrintView({ receipt }) {
  const r = receipt || {};
  const paymentId = r.paymentId ?? r.id;
  const scope = r.apartmentCode ?? r.apartmentId ?? r.householdId;
  const handlePrint = () => {
    if (typeof window !== 'undefined' && window.print) window.print();
  };
  return (
    <Box className="receipt-print-view">
      <Heading size="md">Phiếu thu</Heading>
      <VStack align="stretch" spacing={2} mt={3}>
        {paymentId !== undefined && paymentId !== null && <Text>Mã thanh toán: {paymentId}</Text>}
        {scope !== undefined && scope !== null && <Text>Căn hộ: {scope}</Text>}
        {r.amount !== undefined && r.amount !== null && <Text>Số tiền: {formatVnd(r.amount)}</Text>}
        {r.method && <Text>Phương thức: {formatEnumLabel(r.method)}</Text>}
        {r.paidAt && <Text>Thời gian thanh toán: {formatDateTime(r.paidAt)}</Text>}
        {r.collectedBy !== undefined && r.collectedBy !== null && <Text>Người thu tiền: {r.collectedBy}</Text>}
        {r.payerName && <Text>Người nộp tiền: {r.payerName}</Text>}
        {r.note && <Text>Ghi chú: {r.note}</Text>}
        {Array.isArray(r.items) && r.items.map((item, i) => (
          <Text key={i}>
            Khoản mục {i + 1}: {item.description || item.obligationId || ''} {item.amount !== undefined ? formatVnd(item.amount) : ''}
          </Text>
        ))}
      </VStack>
      <Button mt={4} onClick={handlePrint}>In</Button>
    </Box>
  );
}
