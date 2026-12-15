import { useQuery } from '@tanstack/react-query';
import { adminKeys } from 'services/adminKeys';
import { getObligationReport, getPaymentReport, getReportSummary } from 'services/reportingApi';

export function useReportSummaryQuery() {
  return useQuery({
    queryKey: adminKeys.reports.summary,
    queryFn: () => getReportSummary(),
  });
}

export function useObligationReportQuery(filters) {
  return useQuery({
    queryKey: adminKeys.reports.obligations(filters),
    queryFn: () => getObligationReport(filters),
  });
}

export function usePaymentReportQuery(filters) {
  return useQuery({
    queryKey: adminKeys.reports.payments(filters),
    queryFn: () => getPaymentReport(filters),
  });
}
