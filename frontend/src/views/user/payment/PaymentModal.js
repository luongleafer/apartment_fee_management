import {
  Modal,
  ModalOverlay,
  ModalContent,
  ModalHeader,
  ModalBody,
  ModalFooter,
  ModalCloseButton,
  Flex,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';
import ActionButton from 'components/buttons/ActionButton';

const PaymentModal = ({ isOpen, onClose }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');

  return (
    <Modal isOpen={isOpen} onClose={onClose} size="lg">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>
          <Text fontSize="lg" fontWeight="700" color={textColor}>
            Payment
          </Text>
        </ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          <Flex justify="center" align="center" h="150px">
            <Text fontSize="md" fontWeight="500" color={textColor}>
              Các bạn hãy hoàn thiện tiếp chức năng thanh toán
            </Text>
          </Flex>
        </ModalBody>
        <ModalFooter>
          <ActionButton
            variant="whiteBrand"
            onClick={onClose}
          >
            Close
          </ActionButton>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
};

export default PaymentModal;
