import React from 'react';
import { Box, Tab, TabList, TabPanel, TabPanels, Tabs } from '@chakra-ui/react';
import { useMeQuery } from 'hooks/useMe';
import { ACTIONS, can } from 'constants/policy';
import { getStoredUser } from 'services/session';
import FeeTypeList from './FeeTypeList';
import PeriodList from './PeriodList';

export default function FeeManagement() {
  const { data: user } = useMeQuery();
  const role = (user || getStoredUser())?.role;
  const canWrite = can(role, ACTIONS.FEE_WRITE);
  const canManagePeriods = can(role, ACTIONS.PERIOD_MANAGE);
  const canPublishClose = can(role, ACTIONS.BILLING_PUBLISH);
  const canPrintNotices = can(role, ACTIONS.BILLING_PRINT);

  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <Tabs>
        <TabList>
          <Tab>Loại phí</Tab>
          <Tab>Đợt thu</Tab>
        </TabList>
        <TabPanels>
          <TabPanel px={0}>
            <FeeTypeList canWrite={canWrite} />
          </TabPanel>
          <TabPanel px={0}>
            <PeriodList
              canWrite={canManagePeriods}
              canPublishClose={canPublishClose}
              canPrintNotices={canPrintNotices}
            />
          </TabPanel>
        </TabPanels>
      </Tabs>
    </Box>
  );
}

export { default as FeeTypeList } from './FeeTypeList';
export { default as FeeTypeModal } from './FeeTypeModal';
export { default as PeriodList } from './PeriodList';
export { default as PeriodModal } from './PeriodModal';
