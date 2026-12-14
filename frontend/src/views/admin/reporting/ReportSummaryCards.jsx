import React from 'react';
import { Alert, Box, SimpleGrid, Spinner, Text } from '@chakra-ui/react';
import { useReportSummaryQuery } from 'hooks/admin/useAdminReporting';
import { parseApiError } from 'services/apiErrors';
import { formatCount, formatVnd } from 'utils/formatters';
import StatCard from './StatCard';

export default function ReportSummaryCards() {
  const query = useReportSummaryQuery();

  if (query.isLoading) {
    return (
      <Box aria-label="Đang tải tổng hợp báo cáo">
        <Spinner aria-label="Đang tải tổng hợp báo cáo" />{' '}
        <Text as="span">Đang tải tổng hợp…</Text>
      </Box>
    );
  }
  if (query.isError) {
    return (
      <Alert status="error">
        {parseApiError(query.error).message || 'Không tải được tổng hợp báo cáo.'}
      </Alert>
    );
  }

  const { periods, obligations, payments } = query.data || {};
  if (!periods && !obligations && !payments) {
    return <Alert status="info">Chưa có dữ liệu tổng hợp báo cáo.</Alert>;
  }

  return (
    <Box>
      <SimpleGrid columns={{ base: 1, sm: 2, lg: 4 }} spacing={4}>
        <StatCard label="Tổng số đợt thu" value={formatCount(periods?.total)} />
        <StatCard label="Đợt thu nháp" value={formatCount(periods?.draft)} />
        <StatCard label="Đợt thu đang mở" value={formatCount(periods?.open)} />
        <StatCard label="Đợt thu đã đóng" value={formatCount(periods?.closed)} />
        <StatCard label="Tổng số công nợ" value={formatCount(obligations?.totalCount)} />
        <StatCard label="Công nợ đã nộp" value={formatCount(obligations?.paidCount)} />
        <StatCard label="Công nợ nộp một phần" value={formatCount(obligations?.partialCount)} />
        <StatCard label="Công nợ chưa nộp" value={formatCount(obligations?.unpaidCount)} />
        <StatCard label="Công nợ quá hạn" value={formatCount(obligations?.overdueCount)} />
        <StatCard label="Tổng phải thu" value={formatVnd(obligations?.totalAmountDue)} />
        <StatCard label="Tổng đã thu" value={formatVnd(obligations?.totalAmountPaid)} />
        <StatCard label="Tổng còn nợ" value={formatVnd(obligations?.totalAmountRemaining)} />
        <StatCard label="Còn nợ quá hạn" value={formatVnd(obligations?.overdueAmountRemaining)} />
        <StatCard label="Khoản nộp hợp lệ" value={formatCount(payments?.validCount)} />
        <StatCard label="Khoản nộp đã hủy" value={formatCount(payments?.cancelledCount)} />
        <StatCard label="Tổng tiền đã nộp" value={formatVnd(payments?.totalAmount)} />
        <StatCard label="Tiền nộp bắt buộc" value={formatVnd(payments?.mandatoryAmount)} />
        <StatCard label="Tiền đóng góp tự nguyện" value={formatVnd(payments?.voluntaryAmount)} />
      </SimpleGrid>
    </Box>
  );
}
