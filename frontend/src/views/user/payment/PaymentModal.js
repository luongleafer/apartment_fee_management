import { Flex, Text, useColorModeValue } from '@chakra-ui/react';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from 'components/modals/BaseModal';

const PaymentModal = ({ isOpen, onClose }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      size="lg"
      title={
        <Text fontSize="lg" fontWeight="700" color={textColor}>
          Thanh toán
        </Text>
      }
      footer={
        <ActionButton variant="whiteBrand" onClick={onClose}>
          Đóng
        </ActionButton>
      }
    >
      <Flex justify="center" align="center" h="150px">
        <Text fontSize="md" fontWeight="500" color={textColor}>
          Các bạn hãy hoàn thiện tiếp chức năng thanh toán
        </Text>
      </Flex>
    </BaseModal>
  );
};

export default PaymentModal;
