import * as React from 'react';
import { useToast } from '@chakra-ui/react';
import { parseExportError } from 'services/residenceApi';
import { saveBlobAsFile } from 'utils/download';

/**
 * Shared blob-export UX for the admin tables (apartment/resident Excel
 * exports). This is the one hooks/ exception to the "no toasts in hooks"
 * rule in hooks/AGENTS.md: the toast here is export UX only, not
 * server-state orchestration — the request itself stays in the caller
 * (services/residenceApi export* functions take the current filters).
 *
 * Usage:
 *   const { isExporting, runBlobExport } = useBlobExport();
 *   const handleExport = () => runBlobExport(() => exportApartments(filters));
 *   <ActionButton onClick={handleExport} isDisabled={isExporting}>
 *
 * `successMessage`, when given, replaces the default
 * "Downloading <filename>" success description.
 */
export function useBlobExport({ successMessage } = {}) {
  const toast = useToast();
  const [isExporting, setIsExporting] = React.useState(false);

  const runBlobExport = React.useCallback(
    async (requestFn) => {
      setIsExporting(true);
      try {
        const { blob, filename } = await requestFn();
        saveBlobAsFile(blob, filename);
        toast({
          title: 'Bắt đầu xuất tệp',
          description: successMessage ?? `Đang tải xuống ${filename}`,
          status: 'success',
          duration: 3000,
          isClosable: true,
        });
      } catch (error) {
        const parsed = await parseExportError(error);
        toast({
          title: 'Thất bại!',
          description: parsed.message,
          status: 'error',
          duration: 3000,
          isClosable: true,
        });
      } finally {
        setIsExporting(false);
      }
    },
    [successMessage, toast],
  );

  return { isExporting, runBlobExport };
}

export default useBlobExport;
