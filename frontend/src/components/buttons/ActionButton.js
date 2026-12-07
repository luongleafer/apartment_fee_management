import React from 'react';
import { Button } from '@chakra-ui/react';

export default function ActionButton({
  variant = 'darkBrand',
  color,
  ...rest
}) {
  const resolvedColor = color || (variant === 'whiteBrand' ? 'secondaryGray.900' : 'white');

  return (
    <Button
      variant={variant}
      color={resolvedColor}
      fontSize="sm"
      fontWeight="500"
      borderRadius="10px"
      px="15px"
      py="5px"
      {...rest}
    />
  );
}
