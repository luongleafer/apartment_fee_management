import React from 'react';
import { Box, Heading, Text, VStack } from '@chakra-ui/react';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { remainingForObligation } from './paymentValidation';

// M4-04 boilerplate: snapshot layout. ADR 0009 — apartmentId ?? householdId.
export default function ObligationDetail({ obligation }) {
  if (!obligation) return <Text>Select an obligation</Text>;
  const hasApartment = obligation.apartmentId !== null && obligation.apartmentId !== undefined;
  const scopeId = hasApartment ? obligation.apartmentId : obligation.householdId;
  return (
    <Box mt={6}>
      <Heading size="md">Obligation Detail</Heading>
      <VStack align="stretch" spacing={2} mt={3}>
        <Text>Period ID: {obligation.periodId ?? '—'}</Text>
        <Text>Fee Type ID: {obligation.feeTypeId ?? '—'}</Text>
        {hasApartment ? (
          <Text>Apartment ID: {scopeId ?? '—'}</Text>
        ) : (
          <Text>Household ID (snapshot): {scopeId ?? '—'}</Text>
        )}
        <Text>Quantity: {obligation.quantity ?? '—'}</Text>
        <Text>Unit Price: {formatVnd(obligation.unitPrice)}</Text>
        <Text>Amount Due: {formatVnd(obligation.amountDue)}</Text>
        <Text>Amount Paid: {formatVnd(obligation.amountPaid)}</Text>
        <Text>Remaining: {formatVnd(remainingForObligation(obligation))}</Text>
        <Text>Status: {formatEnumLabel(obligation.status)}</Text>
      </VStack>
    </Box>
  );
}
