import React from 'react';

// Chakra imports
import { Flex, Text, useColorModeValue } from '@chakra-ui/react';

export function SidebarBrand({ collapsed = false } = {}) {
  //   Chakra color mode
  const logoColor = useColorModeValue('navy.700', 'white');

  return (
    <Flex align='center' direction='column' my='32px'>
      {collapsed ? (
        <Flex h='32px' />
      ) : (
        <Text fontSize='2xl' fontWeight='bold' color={logoColor} letterSpacing='wide'>
          BlueMoon
        </Text>
      )}
    </Flex>
  );
}

export default SidebarBrand;
