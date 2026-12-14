import React from 'react';
import { Box, Button, Heading, Text, VStack } from '@chakra-ui/react';
import { formatDateTime, formatEnumLabel, formatVnd } from 'utils/formatters';

// Primary GET /payments/{id} shape per billing.md only (no legacy fallbacks).
export default function ReceiptPrintView({ receipt }) {
  const payment = receipt || {};
  const paidFor = payment.paidFor || {};
  const apartment = paidFor.apartment || {};
  const obligation = paidFor.obligation || {};
  const handlePrint = () => {
    if (typeof window !== 'undefined' && window.print) window.print();
  };

  return (
    <Box className="receipt-print-view">
      <Heading size="md">Phiếu thu</Heading>
      <VStack align="stretch" spacing={2} mt={3}>
        {payment.id !== undefined && <Text>Mã thanh toán: {payment.id}</Text>}
        {payment.status && <Text>Trạng thái: {formatEnumLabel(payment.status)}</Text>}
        {apartment.code && <Text>Căn hộ: {apartment.code}</Text>}
        {payment.amount !== undefined && <Text>Số tiền: {formatVnd(payment.amount)}</Text>}
        {payment.method && <Text>Phương thức: {formatEnumLabel(payment.method)}</Text>}
        {payment.paidAt && <Text>Thời gian thanh toán: {formatDateTime(payment.paidAt)}</Text>}
        {payment.payerName && <Text>Người nộp tiền: {payment.payerName}</Text>}
        {payment.collectedBy?.fullName && <Text>Người thu tiền: {payment.collectedBy.fullName}</Text>}
        {paidFor.feeType?.name && <Text>Khoản phí: {paidFor.feeType.name}</Text>}
        {paidFor.collectionPeriod?.name && <Text>Đợt thu: {paidFor.collectionPeriod.name}</Text>}
        {obligation.quantity !== undefined && <Text>Số lượng: {obligation.quantity}</Text>}
        {obligation.unitPrice !== undefined && <Text>Đơn giá: {formatVnd(obligation.unitPrice)}</Text>}
        {obligation.amountDue !== undefined && <Text>Thành tiền: {formatVnd(obligation.amountDue)}</Text>}
        {payment.note && <Text>Ghi chú: {payment.note}</Text>}
        {payment.cancelReason && <Text>Lý do hủy: {payment.cancelReason}</Text>}
      </VStack>
      <Button mt={4} onClick={handlePrint}>In</Button>
    </Box>
  );
}
