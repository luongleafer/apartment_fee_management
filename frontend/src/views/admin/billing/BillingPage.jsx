import React, { useState } from 'react';
import {
  Box,
  Tab,
  TabList,
  TabPanel,
  TabPanels,
  Tabs,
} from '@chakra-ui/react';
import { useMeQuery } from 'hooks/useMe';
import { ACTIONS, can } from 'constants/policy';
import { getStoredUser } from 'services/session';
import ObligationsList from './ObligationsList';
import PaymentDetailLookup from './PaymentDetailLookup';
import PaymentForm from './PaymentForm';
import PaymentsList from './PaymentsList';

export default function BillingPage() {
  const { data: user } = useMeQuery();
  const role = (user || getStoredUser())?.role;
  const canRecordPayment = can(role, ACTIONS.PAYMENT_RECORD);
  const canCancel = can(role, ACTIONS.PAYMENT_CANCEL);
  const [createdPaymentId, setCreatedPaymentId] = useState(null);
  const [pickedObligation, setPickedObligation] = useState(null);
  const [lookupPaymentId, setLookupPaymentId] = useState(null);
  const lookupId = lookupPaymentId ?? createdPaymentId;
  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <Tabs>
        <TabList>
          <Tab>Công nợ</Tab>
          <Tab>Thanh toán</Tab>
        </TabList>
        <TabPanels>
          <TabPanel px={0}>
            <ObligationsList onSelect={setPickedObligation} />
          </TabPanel>
          <TabPanel px={0}>
            {canRecordPayment && (
              <PaymentForm
                selectedObligation={pickedObligation}
                onCreated={(detail) => {
                  if (detail?.id !== undefined && detail?.id !== null) {
                    setCreatedPaymentId(detail.id);
                    // Created payment wins over any earlier row-click lookup.
                    setLookupPaymentId(detail.id);
                  }
                }}
              />
            )}
            <Box mt={canRecordPayment ? 6 : 0}>
              <PaymentsList
                onSelect={(payment) => {
                  if (payment?.id !== undefined && payment?.id !== null) setLookupPaymentId(payment.id);
                }}
              />
            </Box>
            <Box mt={6}>
              <PaymentDetailLookup canCancel={canCancel} initialId={lookupId} />
            </Box>
          </TabPanel>
        </TabPanels>
      </Tabs>
    </Box>
  );
}
