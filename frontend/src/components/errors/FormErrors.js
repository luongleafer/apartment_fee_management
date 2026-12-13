import { Box, Text } from '@chakra-ui/react';
import { WarningIcon } from '@chakra-ui/icons';

const toMessages = (errors) => {
  if (!errors) return [];
  if (typeof errors === 'string') return errors ? [errors] : [];
  if (Array.isArray(errors)) {
    return errors
      .map((item) => {
        if (typeof item === 'string') return item;
        if (item && typeof item === 'object' && item.message) {
          return item.field ? `${item.field}: ${item.message}` : item.message;
        }
        return null;
      })
      .filter(Boolean);
  }
  if (typeof errors === 'object') {
    // fieldErrors map: { field: message }
    return Object.entries(errors)
      .filter(([, message]) => Boolean(message))
      .map(([field, message]) => `${field}: ${message}`);
  }
  return [];
};

/**
 * Renders form / API errors with a warning icon per line.
 * Accepts a string, a string array, `errors[]` objects `{field, message}`,
 * or a `fieldErrors` object `{field: message}`.
 */
export default function FormErrors({ errors, ...boxProps }) {
  const messages = toMessages(errors);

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
