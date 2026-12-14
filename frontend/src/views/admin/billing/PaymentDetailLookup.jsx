import React, { useEffect, useState } from 'react';
import { Alert, Box, Button, FormControl, FormLabel, HStack, Input, Spinner, VStack } from '@chakra-ui/react';
import { parseApiError } from 'services/apiErrors';
import { useBillingMutations, useReceiptQuery } from 'hooks/admin/useAdminBilling';
import PaymentCancelModal from './PaymentCancelModal';
import ReceiptPrintView from './ReceiptPrintView';

// Lookup by payment id (GET /payments/{id} per billing.md, role=all — no BILLING_PRINT
// gate). ADMIN may cancel a non-cancelled payment via PaymentCancelModal.
export default function PaymentDetailLookup({ canCancel = false, initialId, onCancelled }) {
  const [inputId, setInputId] = useState(initialId ?? '');
  const [lookupId, setLookupId] = useState(initialId ?? null);
  const [cancelOpen, setCancelOpen] = useState(false);
  const [cancelError, setCancelError] = useState(null);
  const mutations = useBillingMutations();
  // Sync when a created payment id arrives after mount (BillingPage handoff):
  // a later non-null initialId different from the last synced value triggers
  // a lookup; null/empty never clears a manual lookup.
  const [syncedInitialId, setSyncedInitialId] = useState(initialId ?? null);
  useEffect(() => {
    if (initialId === null || initialId === undefined || initialId === '') return;
    if (String(initialId) === String(syncedInitialId)) return;
    setSyncedInitialId(initialId);
    setInputId(String(initialId));
    setLookupId(initialId);
  }, [initialId, syncedInitialId]);
  const receipt = useReceiptQuery(lookupId);
  const detail = receipt.data;
  const isCancelled = detail?.status === 'CANCELLED';

  const handleLookup = (e) => {
    if (e) e.preventDefault();
    const trimmed = String(inputId).trim();
    setLookupId(trimmed === '' ? null : trimmed);
  };

  const handleCancel = async ({ reason }) => {
    setCancelError(null);
    try {
      await mutations.cancelPayment.mutateAsync({ id: detail.id, reason });
      setCancelOpen(false);
      receipt.refetch?.();
      onCancelled?.(detail.id);
    } catch (error) {
      setCancelError(error);
    }
  };

  return (
    <Box>
      <form onSubmit={handleLookup}>
        <HStack align="end" spacing={2}>
          <FormControl>
            <FormLabel htmlFor="payment-lookup-id">Mã thanh toán</FormLabel>
            <Input id="payment-lookup-id" aria-label="Mã thanh toán" type="number" value={inputId} onChange={(e) => setInputId(e.target.value)} placeholder="Mã thanh toán" />
          </FormControl>
          <Button type="submit" size="sm">Tra cứu</Button>
        </HStack>
      </form>
      <VStack align="stretch" spacing={3} mt={4}>
        {lookupId !== null && lookupId !== '' && receipt.isLoading && (
          <Spinner aria-label="Đang tải phiếu thu" />
        )}
        {lookupId !== null && lookupId !== '' && receipt.isError && (
          <Alert status="error">{parseApiError(receipt.error).message}</Alert>
        )}
        {detail && (
          <>
            <ReceiptPrintView receipt={detail} />
            {canCancel && !isCancelled && (
              <Button size="sm" colorScheme="red" onClick={() => setCancelOpen(true)}>Hủy thanh toán</Button>
            )}
          </>
        )}
      </VStack>
      <PaymentCancelModal
        isOpen={cancelOpen}
        onClose={() => setCancelOpen(false)}
        payment={detail}
        onConfirm={handleCancel}
        isCancelling={mutations.cancelPayment.isPending}
        canCancel={canCancel && !isCancelled}
        serverError={cancelError ? parseApiError(cancelError) : null}
      />
    </Box>
  );
}
