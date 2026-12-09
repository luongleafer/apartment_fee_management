import { Box, Text } from '@chakra-ui/react';
import { WarningIcon } from '@chakra-ui/icons';

/**
 * Renders a list of form / API errors with a warning icon per line.
 * Accepts an array of strings (or a single string for convenience).
 */
export default function FormErrors({ errors, ...boxProps }) {
  const messages = Array.isArray(errors) ? errors : errors ? [errors] : [];

  if (messages.length === 0) return null;

  return (
    <Box ms="4px" mb="8px" {...boxProps}>
      {messages.map((errMsg, index) => (
        <Text
          key={index}
          fontSize="sm"
          fontWeight="bold"
          color="red.500"
          display="flex"
          alignItems="center"
        >
          <WarningIcon boxSize={4} color="red.500" mr={2} />
          {errMsg}
        </Text>
      ))}
    </Box>
  );
}
