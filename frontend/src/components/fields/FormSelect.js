import React from 'react';
import {
  FormControl,
  FormErrorMessage,
  FormLabel,
  Select,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';

export default function FormSelect({
  label,
  isRequired = false,
  showRequired = isRequired,
  labelColor,
  mb = '24px',
  isInvalid = false,
  errorText,
  children,
  ...rest
}) {
  const defaultLabelColor = useColorModeValue('secondaryGray.900', 'white');
  const brandStars = useColorModeValue('brand.500', 'brand.400');
  const invalid = isInvalid || Boolean(errorText);

  return (
    <FormControl isRequired={isRequired} isInvalid={invalid}>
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
      <Select
        isRequired={isRequired}
        isInvalid={invalid}
        variant="auth"
        fontSize="sm"
        fontWeight="500"
        size="lg"
        mb={errorText ? '8px' : mb}
        {...rest}
      >
        {children}
      </Select>
      {errorText && <FormErrorMessage mb={mb}>{errorText}</FormErrorMessage>}
    </FormControl>
  );
}
