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
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from 'components/modals/BaseModal';
import { getPageRange } from 'services/pagination';
import { parseApiError } from 'services/apiErrors';
import { usePaymentsQuery, useReceiptQuery } from 'hooks/admin/useAdminBilling';
import ReceiptPrintView from './ReceiptPrintView';

export default function PaymentsList({ canPrintReceipt = false } = {}) {
  const [params, setParams] = useState({ page: 0, size: 20 });
  const [selectedReceiptId, setSelectedReceiptId] = useState(null);
  const query = usePaymentsQuery(params);
  const receipt = useReceiptQuery(selectedReceiptId);
  const rows = query.data?.content || [];
  const pageRange = getPageRange(query.data || params);

  if (query.isLoading) return <Spinner aria-label="Đang tải danh sách thanh toán" />;
  if (query.isError) {
    return <Alert status="error">{parseApiError(query.error).message || 'Không tải được danh sách thanh toán.'}</Alert>;
  }

  return (
    <Box>
      <Alert status="info" mb={3}>
        Cấu trúc phản hồi của danh sách thanh toán chưa được mô tả; dữ liệu tạm hiển thị nguyên dạng.
      </Alert>
      {rows.length === 0 ? (
        <Text>Chưa có thanh toán nào</Text>
      ) : (
        rows.map((row, index) => (
          <Box key={`${params.page}-${index}`} mb={3}>
            <Code
              as="pre"
              display="block"
              whiteSpace="pre-wrap"
              mb={2}
              p={3}
            >
              {JSON.stringify(row, null, 2)}
            </Code>
            {canPrintReceipt && row?.id !== null && row?.id !== undefined && (
              <Button size="sm" onClick={() => setSelectedReceiptId(row.id)}>
                Xem/in phiếu thu
              </Button>
            )}
          </Box>
        ))
      )}
      <HStack mt={3}>
        <Button size="sm" isDisabled={params.page === 0} onClick={() => setParams((p) => ({ ...p, page: p.page - 1 }))}>Trước</Button>
        <Text aria-live="polite">{pageRange.from}–{pageRange.to} / {query.data?.totalElements || 0}</Text>
        <Button size="sm" isDisabled={(query.data?.totalPages || 0) <= params.page + 1} onClick={() => setParams((p) => ({ ...p, page: p.page + 1 }))}>Sau</Button>
      </HStack>
      <BaseModal
        isOpen={selectedReceiptId !== null}
        onClose={() => setSelectedReceiptId(null)}
        title="Phiếu thu"
        size="2xl"
        footer={<ActionButton onClick={() => setSelectedReceiptId(null)}>Đóng</ActionButton>}
      >
        {receipt.isLoading ? (
          <Spinner aria-label="Đang tải phiếu thu" />
        ) : receipt.isError ? (
          <Alert status="error">{parseApiError(receipt.error).message}</Alert>
        ) : (
          <ReceiptPrintView receipt={receipt.data} />
        )}
      </BaseModal>
    </Box>
  );
}
