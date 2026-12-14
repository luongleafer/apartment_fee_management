import React, { useEffect, useState } from 'react';
import { Button, Textarea, VStack } from '@chakra-ui/react';
import BaseModal from 'components/modals/BaseModal';
import FormErrors from 'components/errors/FormErrors';

// M4-12 boilerplate: ADMIN-only via canCancel prop (M4-16). Mandatory reason.
export default function PaymentCancelModal({
  isOpen,
  onClose,
  payment,
  onConfirm,
  isCancelling = false,
  canCancel = false,
  serverError,
}) {
  const [reason, setReason] = useState('');
  // Reset the mandatory reason whenever the dialog (re)opens or a different
  // payment is targeted, so a stale reason never enables Confirm.
  useEffect(() => {
    setReason('');
  }, [isOpen, payment?.id]);
  if (!canCancel) return null;
  const trimmed = reason.trim();
  const handleConfirm = () => {
    if (!trimmed) return;
    onConfirm?.({ reason: trimmed });
  };
  return (
    <BaseModal
      isOpen={isOpen} onClose={onClose} title="Hủy thanh toán" size="md"
      footer={
        <>
          <Button variant="ghost" mr={3} onClick={onClose}>Hủy</Button>
          <Button colorScheme="red" onClick={handleConfirm} isLoading={isCancelling} isDisabled={!trimmed}>Xác nhận hủy</Button>
        </>
      }
    >
      <VStack align="stretch" spacing={3}>
        {serverError && <FormErrors errors={serverError.errors || serverError.message || serverError} />}
        {payment && <div>Thanh toán {payment.id ?? payment.paymentId ?? ''}</div>}
        <Textarea aria-label="Lý do hủy" placeholder="Lý do hủy" value={reason} onChange={(e) => setReason(e.target.value)} />
      </VStack>
    </BaseModal>
  );
}
