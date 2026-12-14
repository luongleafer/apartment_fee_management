import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Code,
  HStack,
  Spinner,
  Text,
} from '@chakra-ui/react';
import { getPageRange } from 'services/pagination';
import { parseApiError } from 'services/apiErrors';
import { usePaymentsQuery } from 'hooks/admin/useAdminBilling';

export default function PaymentsList() {
  const [params, setParams] = useState({ page: 0, size: 20 });
  const query = usePaymentsQuery(params);
  const rows = query.data?.content || [];
  const pageRange = getPageRange(query.data || params);

  if (query.isLoading) return <Spinner aria-label="Đang tải danh sách thanh toán" />;
  if (query.isError) {
    return <Alert status="error">{parseApiError(query.error).message || 'Không tải được danh sách thanh toán.'}</Alert>;
  }

  return (
    <Box>
      <Alert status="info" mb={3}>
        Cấu trúc phản hồi của danh sách thanh toán chưa được mô tả; dữ liệu tạm hiển thị nguyên dạng, chưa bật thao tác.
      </Alert>
      {rows.length === 0 ? (
        <Text>Chưa có thanh toán nào</Text>
      ) : (
        rows.map((row, index) => (
          <Code
            as="pre"
            key={`${params.page}-${index}`}
            display="block"
            whiteSpace="pre-wrap"
            mb={3}
            p={3}
          >
            {JSON.stringify(row, null, 2)}
          </Code>
        ))
      )}
      <HStack mt={3}>
        <Button size="sm" isDisabled={params.page === 0} onClick={() => setParams((p) => ({ ...p, page: p.page - 1 }))}>Trước</Button>
        <Text aria-live="polite">{pageRange.from}–{pageRange.to} / {query.data?.totalElements || 0}</Text>
        <Button size="sm" isDisabled={(query.data?.totalPages || 0) <= params.page + 1} onClick={() => setParams((p) => ({ ...p, page: p.page + 1 }))}>Sau</Button>
      </HStack>
    </Box>
  );
}
