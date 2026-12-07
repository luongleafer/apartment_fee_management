import { Button, Text } from '@chakra-ui/react';
import BaseModal from './BaseModal';
import ActionButton from 'components/buttons/ActionButton';

/**
 * Generic confirmation modal used for batch actions, payment verification, etc.
 *
 * - `children`     Custom body content (e.g. a <Select />); falls back to `message`
 * - `confirmProps` Extra props forwarded to the confirm ActionButton
 * - `cancelProps`  Extra props forwarded to the cancel Button
 */
export default function ConfirmModal({
  isOpen,
  onClose,
  title,
  message,
  children,
  confirmLabel = 'Confirm',
  cancelLabel = 'Cancel',
  onConfirm,
  isConfirming = false,
  confirmProps,
  cancelProps,
  size = 'md',
}) {
  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title={title}
      size={size}
      footer={
        <>
          <Button variant="ghost" mr={3} onClick={onClose} {...cancelProps}>
            {cancelLabel}
          </Button>
          <ActionButton
            onClick={onConfirm}
            isLoading={isConfirming}
            {...confirmProps}
          >
            {confirmLabel}
          </ActionButton>
        </>
      }
    >
      {children || <Text>{message}</Text>}
    </BaseModal>
  );
}
