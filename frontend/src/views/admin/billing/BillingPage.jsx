import React from 'react';
import {
  Alert,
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
import PaymentsList from './PaymentsList';

export default function BillingPage() {
  const { data: user } = useMeQuery();
  const role = (user || getStoredUser())?.role;
  const canPrintReceipt = can(role, ACTIONS.BILLING_PRINT);
  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <Tabs>
        <TabList>
          <Tab>Công nợ</Tab>
          <Tab>Thanh toán</Tab>
        </TabList>
        <TabPanels>
          <TabPanel px={0}>
            <ObligationsList />
          </TabPanel>
          <TabPanel px={0}>
            <Alert status="info" mb={4}>
              Chức năng ghi nhận thanh toán đang chờ phụ trách hợp đồng thống nhất mã căn hộ trong API.
            </Alert>
            <PaymentsList canPrintReceipt={canPrintReceipt} />
          </TabPanel>
        </TabPanels>
      </Tabs>
    </Box>
  );
}
