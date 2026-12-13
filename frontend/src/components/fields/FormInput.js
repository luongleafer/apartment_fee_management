import React from 'react';
import {
  FormControl,
  FormErrorMessage,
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
  isInvalid = false,
  errorText,
  ...rest
}) {
  const defaultLabelColor = useColorModeValue('secondaryGray.900', 'white');
  const brandStars = useColorModeValue('brand.500', 'brand.400');

  return (
    <FormControl isRequired={isRequired} isInvalid={isInvalid || Boolean(errorText)}>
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
        isInvalid={isInvalid || Boolean(errorText)}
        variant="auth"
        fontSize="sm"
        fontWeight="500"
        size="lg"
        mb={errorText ? '8px' : mb}
        {...rest}
      />
      {errorText && <FormErrorMessage mb={mb}>{errorText}</FormErrorMessage>}
    </FormControl>
  );
}
