import React, { useState } from 'react';
import { Alert, Box, Button, HStack } from '@chakra-ui/react';
import ConfirmModal from 'components/modals/ConfirmModal';
import { parseApiError } from 'services/apiErrors';
import { useBillingMutations } from 'hooks/admin/useAdminBilling';

// M4-01/M4-02 boilerplate. Display gating only (status/canPublishClose).
// Server 409 PERIOD_ALREADY_PUBLISHED is shown and the dialog closes.
export default function PeriodActions({ period, canPublishClose = true, onPublished, onClosed }) {
  const [pending, setPending] = useState(null); // 'publish' | 'close'
  const [errorMessage, setErrorMessage] = useState(null);
  const mutations = useBillingMutations();
  if (!period || !canPublishClose) return null;

  const showPublish = period.status === 'DRAFT';
  const showClose = period.status === 'OPEN';
  if (!showPublish && !showClose) return null;

  const handleConfirm = async () => {
    const action = pending;
    setPending(null);
    setErrorMessage(null);
    try {
      if (action === 'publish') {
        await mutations.publishPeriod.mutateAsync(period.id);
        onPublished?.(period);
      } else {
        await mutations.closePeriod.mutateAsync(period.id);
        onClosed?.(period);
      }
    } catch (error) {
      const parsed = parseApiError(error);
      if (parsed.code === 'PERIOD_ALREADY_PUBLISHED' || parsed.status === 409) {
        setErrorMessage(parsed.message || 'Đợt thu đã được phát hành.');
      } else {
        setErrorMessage(parsed.message);
      }
    }
  };

  return (
    <Box>
      {errorMessage && (
        <Alert status="error" mb={3}>{errorMessage}</Alert>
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
