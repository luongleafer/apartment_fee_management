import {
  Modal,
  ModalOverlay,
  ModalContent,
  ModalHeader,
  ModalBody,
  ModalFooter,
  ModalCloseButton,
} from '@chakra-ui/react';

/**
 * Shared modal shell.
 *
 * - `title`    Header content
 * - `footer`   Footer content (omitted entirely when undefined)
 * - `formProps` When provided, wraps the body + footer in a <form {...formProps}>
 * - `showCloseButton` Toggles the header close button
 */
export default function BaseModal({
  isOpen,
  onClose,
  title,
  size = '5xl',
  footer,
  formProps,
  showCloseButton = true,
  isCloseButtonDisabled = false,
  children,
}) {
  const body = <ModalBody>{children}</ModalBody>;
  const footerNode =
    footer !== undefined ? <ModalFooter>{footer}</ModalFooter> : null;

  return (
    <Modal isOpen={isOpen} onClose={onClose} size={size}>
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>{title}</ModalHeader>
        {showCloseButton && <ModalCloseButton isDisabled={isCloseButtonDisabled} />}
        {formProps ? (
          <form {...formProps}>
            {body}
            {footerNode}
          </form>
        ) : (
          <>
            {body}
            {footerNode}
          </>
        )}
      </ModalContent>
    </Modal>
  );
}
