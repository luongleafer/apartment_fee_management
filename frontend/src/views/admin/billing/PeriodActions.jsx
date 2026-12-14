import React, { useState } from 'react';
import { Alert, Box, Button, HStack } from '@chakra-ui/react';
import ConfirmModal from 'components/modals/ConfirmModal';
import { parseApiError } from 'services/apiErrors';
import { useBillingMutations } from 'hooks/admin/useAdminBilling';

// M4-01/M4-02 boilerplate. Display gating only (status/canPublishClose).
export default function PeriodActions({ period, canPublishClose = true, onPublished, onClosed }) {
  const [pending, setPending] = useState(null); // 'publish' | 'close'
  const [errorMessage, setErrorMessage] = useState(null);
  const [successMessage, setSuccessMessage] = useState(null);
  const mutations = useBillingMutations();
  if (!period || !canPublishClose) return null;

  const showPublish = period.status === 'DRAFT';
  const showClose = period.status === 'OPEN';
  if (!showPublish && !showClose) return null;

  const handleConfirm = async () => {
    const action = pending;
    setPending(null);
    setErrorMessage(null);
    setSuccessMessage(null);
    try {
      if (action === 'publish') {
        const result = await mutations.publishPeriod.mutateAsync(period.id);
        if (result && typeof result.publishedObligations === 'number') {
          setSuccessMessage(`Đã phát hành đợt thu, tạo ${result.publishedObligations} khoản phải nộp.`);
        }
        onPublished?.(period);
      } else {
        await mutations.closePeriod.mutateAsync(period.id);
        onClosed?.(period);
      }
    } catch (error) {
      const parsed = parseApiError(error);
      setErrorMessage(parsed.message);
    }
  };

  return (
    <Box>
      {errorMessage && (
        <Alert status="error" mb={3}>{errorMessage}</Alert>
      )}
      {successMessage && (
        <Alert status="success" mb={3}>{successMessage}</Alert>
      )}
      <HStack spacing={2}>
        {showPublish && <Button size="sm" onClick={() => setPending('publish')}>Phát hành</Button>}
        {showClose && <Button size="sm" onClick={() => setPending('close')}>Đóng đợt</Button>}
      </HStack>
      <ConfirmModal
        isOpen={pending !== null}
        onClose={() => setPending(null)}
        title={pending === 'publish' ? 'Phát hành đợt thu' : 'Đóng đợt'}
        message={pending === 'publish'
          ? 'Phát hành đợt thu này? Các khoản phải nộp sẽ được tạo.'
          : 'Đóng đợt thu này?'}
        cancelLabel="Hủy"
        confirmLabel={pending === 'publish' ? 'Phát hành' : 'Đóng đợt'}
        onConfirm={handleConfirm}
        isConfirming={mutations.publishPeriod.isPending || mutations.closePeriod.isPending}
      />
    </Box>
  );
}
