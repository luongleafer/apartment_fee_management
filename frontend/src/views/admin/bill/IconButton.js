import { useState } from 'react';
import { MdDelete, MdCheckCircle, MdEdit, MdVisibility } from 'react-icons/md';
import { Icon, IconButton, Spinner, Flex, Text, Button, useDisclosure } from '@chakra-ui/react';
import { createColumnHelper } from '@tanstack/react-table';
import ConfirmModal from 'components/modals/ConfirmModal';
import { getApiErrorMessage } from 'services/apiConfig';

const columnHelper = createColumnHelper();

const ActionsCell = ({
  row,
  setData,
  toast,
  handleEdit,
  handleView,
  removeBill,
  confirmPayment,
}) => {
  const [status, setStatus] = useState('idle'); // "idle" | "loading" | "success"
  const [verifyStatus, setVerifyStatus] = useState('idle'); // For verify button
  const { isOpen, onOpen, onClose } = useDisclosure();

  const handleDelete = async () => {
    try {
      setStatus('loading');
      await removeBill.mutateAsync(row.id);

      setStatus('success');
      setTimeout(() => {
        setData((prevData) => prevData.filter((user) => user.id !== row.id));
      }, 1000);

      toast({
        title: 'Đã xóa hóa đơn',
        description: `Hóa đơn có ID: ${row.id} đã được xóa thành công.`,
        status: 'success',
        duration: 500,
        isClosable: true,
      });
    } catch (error) {
      console.error('Error deleting user:', error);
      setStatus('idle');
      toast({
        title: 'Xóa thất bại!',
        description: getApiErrorMessage(error),
        status: 'error',
        duration: 2000,
        isClosable: true,
      });
    }
  };

  const handleVerify = async () => {
    try {
      setVerifyStatus('loading');
      await confirmPayment.mutateAsync(row.id);

      setVerifyStatus('success');
      setData((prevData) =>
        prevData.map((item) =>
          item.id === row.id ? { ...item, status: 'PAID' } : item
        )
      );

      toast({
        title: 'Đã xác nhận thanh toán',
        description: `Thanh toán cho hóa đơn ID: ${row.id} đã được xác nhận thành công.`,
        status: 'success',
        duration: 2000,
        isClosable: true,
      });
    } catch (error) {
      console.error('Error confirming payment:', error);
      setVerifyStatus('idle');
      toast({
        title: 'Xác nhận thất bại!',
        description: getApiErrorMessage(error),
        status: 'error',
        duration: 2000,
        isClosable: true,
      });
    } finally {
      onClose();
    }
  };

  return (
    <>
      <Flex gap={2} alignItems="center">
        <IconButton
          aria-label="Xem hóa đơn"
          icon={<Icon as={MdVisibility} w="24px" h="24px" color="black.600" />}
          size="sm"
          variant="ghost"
          onClick={() => handleView(row.id)}
        />
        <IconButton
          aria-label="Sửa hóa đơn"
          icon={<Icon as={MdEdit} w="24px" h="24px" color="blue.500" />}
          size="sm"
          variant="ghost"
          onClick={() => handleEdit(row.id)}
        />
        <IconButton
          aria-label="Xóa hóa đơn"
          icon={
            status === 'loading' ? (
              <Spinner size="sm" color="red.500" />
            ) : status === 'success' ? (
              <Icon as={MdCheckCircle} w="24px" h="24px" color="green.500" />
            ) : (
              <Icon as={MdDelete} w="24px" h="24px" color="red.500" />
            )
          }
          size="sm"
          variant="ghost"
          onClick={handleDelete}
          isDisabled={status === 'loading'}
        />
        {row.status === 'UNPAID' ? (
          <Button
            fontSize="sm"
            fontWeight="500"
            borderRadius="10px"
            px="15px"
            py="5px"

            colorScheme="green"
            onClick={onOpen}
            isLoading={verifyStatus === 'loading'}
          >
            Xác thực
          </Button>
        ) : (
          <Button             fontSize="sm"
          fontWeight="500"
          borderRadius="10px"
          px="15px"
          py="5px" colorScheme="green" 
 isDisabled>
            Đã xác thực
          </Button>
        )}
      </Flex>

      <ConfirmModal
        isOpen={isOpen}
        onClose={onClose}
        title="Xác nhận thanh toán"
        message="Bạn có muốn xác nhận thanh toán cho hóa đơn này không?"
        confirmLabel="Xác nhận"
        cancelLabel="Hủy"
        onConfirm={handleVerify}
        confirmProps={{
          variant: 'solid',
          colorScheme: 'green',
          isLoading: verifyStatus === 'loading',
        }}
      />
    </>
  );
};

const columnsBillIcon = ({
  setData,
  toast,
  handleEdit,
  handleView,
  removeBill,
  confirmPayment,
}) => {
  return [
    columnHelper.display({
      id: 'actions',
      header: () => (
        <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
          Thao tác
        </Text>
      ),
      cell: (info) => (
        <ActionsCell
          row={info.row.original}
          setData={setData}
          toast={toast}
          handleEdit={handleEdit}
          handleView={handleView}
          removeBill={removeBill}
          confirmPayment={confirmPayment}
        />
      ),
    }),
  ];
};

export default columnsBillIcon;