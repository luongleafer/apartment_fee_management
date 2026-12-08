import React from 'react';
import { Flex, Text, useColorModeValue } from '@chakra-ui/react';

export default function Footer({ variant = 'admin' }) {
  const isAuth = variant === 'auth';
  const textColor = useColorModeValue('gray.400', 'white');

  return (
    <Flex
      zIndex='3'
      alignItems='center'
      justifyContent='center'
      px={{ base: '30px', md: isAuth ? '0px' : '50px' }}
      pb='30px'>
      <Text color={textColor} textAlign='center'>
        &copy; {new Date().getFullYear()} BlueMoon. All Rights Reserved.
      </Text>
    </Flex>
  );
}
