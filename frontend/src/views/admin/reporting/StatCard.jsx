import React from 'react';
import { Box, Text } from '@chakra-ui/react';

export default function StatCard({ label, value }) {
  return (
    <Box bg="white" borderRadius="lg" shadow="sm" p={4}>
      <Text fontSize="sm" color="gray.600">{label}</Text>
      <Text fontSize="xl" fontWeight="700" mt={1}>{value}</Text>
    </Box>
  );
}
