// Chakra imports
import { SimpleGrid, Text, useColorModeValue, useDisclosure } from "@chakra-ui/react";
// Custom components
import Card from "components/card/Card.js";
import React from "react";
import { useToast } from '@chakra-ui/react';
import Information from "components/profile/Information";
import ChangePassModal from "./ChangePassModal";
import ActionButton from 'components/buttons/ActionButton';
import api from 'services/apiConfig';

// Assets
export default function GeneralInformation({ user = {}, ...rest }) {
  const toast = useToast(); // 🔹 Hook để hiển thị thông báo
  const [error, setError] = React.useState('');
  const { isOpen, onOpen, onClose } = useDisclosure(); // Điều khiển modal
  // Chakra Color Mode

  const handleSubmit = async (formData) => {
    try {
      // Lấy userId hiện tại rồi gửi yêu cầu đổi mật khẩu
      const responseGet = await api.get('/user/change-password');
      const updatedFormData = { ...formData, userId: responseGet.data.userId };

      await api.post('/user/change-password', updatedFormData);

      onClose();

      toast({
        title: 'Changing Password Successful!',
        status: 'success',
        duration: 4000,
        isClosable: true,
      });
    } catch (error) {
      console.error('Lỗi khi gọi API:', error);
      setError(
        error.response?.data?.error ||
          error.response?.data?.message ||
          'Lỗi kết nối đến server!',
      );
    }
  };

  const textColorPrimary = useColorModeValue("secondaryGray.900", "white");
  const textColorSecondary = "gray.400";
  const cardShadow = useColorModeValue(
    "0px 18px 40px rgba(112, 144, 176, 0.12)",
    "unset"
  );
  return (
    <Card mb={{ base: "0px", "2xl": "20px" }} {...rest}>
      <Text
        color={textColorPrimary}
        fontWeight='bold'
        fontSize='2xl'
        mt='10px'
        mb='4px'>
        Your Information
      </Text>
      <SimpleGrid columns='2' gap='20px'>
          <Information boxShadow={cardShadow} title='Full Name' value={user.fullName} />
          <Information boxShadow={cardShadow} title='Email' value={user.email} />
          <Information boxShadow={cardShadow} title='Phone' value={user.phone} />
          <Information boxShadow={cardShadow} title='Age' value={user.age} />
          <ActionButton
            onClick={onOpen}
          >
                  Change password
                </ActionButton>
      </SimpleGrid>
              <ChangePassModal
                isOpen={isOpen}
                onClose={onClose}
                onSubmit={handleSubmit}
                error={error}
              />
    </Card>
  );
}
