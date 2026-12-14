import React from 'react';
import { Box, Button, Heading, Text, VStack } from '@chakra-ui/react';
import { formatDate } from 'utils/formatters';

function serializedNoticeData(data) {
  if (data === undefined) return 'Không có dữ liệu thông báo.';
  try {
    return JSON.stringify(data, null, 2);
  } catch {
    return String(data);
  }
}

export default function PeriodNoticePrintView({ period, notices, noticeData }) {
  const noticePayload = noticeData === undefined ? notices : noticeData;
  const handlePrint = () => {
    if (typeof window !== 'undefined' && window.print) window.print();
  };

  return (
    <Box className="period-notice-print-view">
      <Heading size="md">Thông báo thu tiền</Heading>
      <VStack align="stretch" spacing={2} mt={3}>
        {period?.name && <Text>Đợt thu: {period.name}</Text>}
        {period?.paymentDueDate && <Text>Hạn nộp: {formatDate(period.paymentDueDate)}</Text>}
        <Text fontWeight="semibold">Dữ liệu thông báo từ máy chủ</Text>
        <Box as="pre" whiteSpace="pre-wrap" overflowWrap="anywhere" fontSize="sm">
          {serializedNoticeData(noticePayload)}
        </Box>
      </VStack>
      <Button mt={4} onClick={handlePrint}>In</Button>
    </Box>
  );
}
