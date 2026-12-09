import React from 'react';
import {
  FormControl,
  FormLabel,
  Input,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';

export default function FormInput({
  label,
  isRequired = false,
  showRequired = isRequired,
  labelColor,
  mb = '24px',
  ...rest
}) {
  const defaultLabelColor = useColorModeValue('secondaryGray.900', 'white');
  const brandStars = useColorModeValue('brand.500', 'brand.400');

  return (
    <FormControl isRequired={isRequired}>
      <FormLabel
        display="flex"
        ms="4px"
        fontSize="sm"
        fontWeight="500"
        color={labelColor || defaultLabelColor}
        mb="8px"
      >
        {label}
        {showRequired && <Text color={brandStars}>*</Text>}
      </FormLabel>
      <Input
        isRequired={isRequired}
        variant="auth"
        fontSize="sm"
        fontWeight="500"
        size="lg"
        mb={mb}
        {...rest}
      />
    </FormControl>
  );
}
