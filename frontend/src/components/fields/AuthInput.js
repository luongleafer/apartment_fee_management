import React, { useState } from 'react';
import {
  FormControl,
  FormLabel,
  Icon,
  IconButton,
  Input,
  InputGroup,
  InputRightElement,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';
import { MdOutlineRemoveRedEye } from 'react-icons/md';
import { RiEyeCloseLine } from 'react-icons/ri';

export default function AuthInput({
  label,
  isRequired = false,
  secure = false,
  type = 'text',
  mb = '24px',
  ...rest
}) {
  const [show, setShow] = useState(false);
  const textColor = useColorModeValue('navy.700', 'white');
  const brandStars = useColorModeValue('brand.500', 'brand.400');
  const textColorSecondary = 'gray.400';

  const input = (
    <Input
      isRequired={isRequired}
      variant="auth"
      fontSize="sm"
      fontWeight="500"
      size="lg"
      mb={mb}
      type={secure ? (show ? 'text' : 'password') : type}
      {...rest}
    />
  );

  return (
    <FormControl>
      <FormLabel
        display="flex"
        ms="4px"
        fontSize="sm"
        fontWeight="500"
        color={textColor}
        mb="8px"
      >
        {label}
        {isRequired && <Text color={brandStars}>*</Text>}
      </FormLabel>
      {secure ? (
        <InputGroup size="md">
          {input}
          <InputRightElement display="flex" alignItems="center" mt="4px">
            <IconButton
              aria-label={show ? 'Ẩn mật khẩu' : 'Hiển thị mật khẩu'}
              variant="ghost"
              size="sm"
              icon={
                <Icon
                  color={textColorSecondary}
                  as={show ? RiEyeCloseLine : MdOutlineRemoveRedEye}
                />
              }
              onClick={() => setShow((prev) => !prev)}
            />
          </InputRightElement>
        </InputGroup>
      ) : (
        input
      )}
    </FormControl>
  );
}
