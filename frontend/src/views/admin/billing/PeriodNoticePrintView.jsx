import React from 'react';
import { Box, Button, Heading, Text, VStack } from '@chakra-ui/react';
import { formatDate, formatVnd } from 'utils/formatters';

// M4-11 boilerplate: period notices rendered + printed in browser.
// Notice JSON fields are still TODO in billing.md — the names read here are
// guessed/ERD-backed placeholders pending the real contract, not established.
export default function PeriodNoticePrintView({ period, notices, noticeData }) {
  const p = period || noticeData?.period || {};
  const list = notices || noticeData?.notices || noticeData?.obligations || noticeData || [];
  const rows = Array.isArray(list) ? list : [];
  const handlePrint = () => {
    if (typeof window !== 'undefined' && window.print) window.print();
  };
  return (
    <Box className="period-notice-print-view">
      <Heading size="md">Thông báo thu tiền</Heading>
      <VStack align="stretch" spacing={2} mt={3}>
        {p.name && <Text>Đợt thu: {p.name}</Text>}
        {p.dueDate && <Text>Hạn nộp: {formatDate(p.dueDate)}</Text>}
        {rows.map((n, i) => (
          <Text key={i}>
            {n.apartmentCode ?? n.apartmentId ?? n.householdId ?? `Thông báo ${i + 1}`}
            {n.amountDue !== undefined ? `: ${formatVnd(n.amountDue)}` : ''}
          </Text>
        ))}
      </VStack>
      <Button mt={4} onClick={handlePrint}>In</Button>
    </Box>
  );
}
