import React from 'react';
import { Box, Tab, TabList, TabPanel, TabPanels, Tabs } from '@chakra-ui/react';
import ObligationReport from './ObligationReport';
import PaymentReport from './PaymentReport';

export default function ReportingPage() {
  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <Tabs isLazy>
        <TabList>
          <Tab>Báo cáo công nợ</Tab>
          <Tab>Báo cáo khoản nộp</Tab>
        </TabList>
        <TabPanels>
          <TabPanel px={0}>
            <ObligationReport />
          </TabPanel>
          <TabPanel px={0}>
            <PaymentReport />
          </TabPanel>
        </TabPanels>
      </Tabs>
    </Box>
  );
}

export { default as ObligationReport } from './ObligationReport';
export { default as PaymentReport } from './PaymentReport';
export { default as ReportSummaryCards } from './ReportSummaryCards';
export { default as StatCard } from './StatCard';
