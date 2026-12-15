import React from 'react';
import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing, fee } from 'test/fixtures';
import {
  createPeriod,
  getPeriod,
  getPeriodFees,
  listFeeTypes,
  listPeriods,
  updatePeriod,
  updatePeriodFees,
} from 'services/feeApi';
import { getPeriodNotices } from 'services/billingApi';
import PeriodList from './PeriodList';

jest.mock('services/feeApi', () => {
  const actual = jest.requireActual('services/feeApi');
  return {
    ...actual,
    listFeeTypes: jest.fn(),
    createFeeType: jest.fn(),
    updateFeeType: jest.fn(),
    deactivateFeeType: jest.fn(),
    listPeriods: jest.fn(),
    getPeriod: jest.fn(),
    getPeriodFees: jest.fn(),
    createPeriod: jest.fn(),
    updatePeriod: jest.fn(),
    updatePeriodFees: jest.fn(),
  };
});

jest.mock('services/billingApi', () => ({
  ...jest.requireActual('services/billingApi'),
  getPeriodNotices: jest.fn(),
}));

const openPeriod = { ...fee.period, id: 8, name: 'Đợt đang mở', status: 'OPEN' };
const closedPeriod = { ...fee.period, id: 9, name: 'Đợt đã đóng', status: 'CLOSED' };

describe('PeriodList state rules', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    listFeeTypes.mockResolvedValue(fee.feeTypePage);
    listPeriods.mockResolvedValue({
      content: [fee.period, openPeriod, closedPeriod],
      page: 0,
      size: 20,
      totalElements: 3,
      totalPages: 1,
    });
    getPeriod.mockImplementation((id) => Promise.resolve(id === openPeriod.id ? openPeriod : fee.period));
    getPeriodFees.mockResolvedValue([{ ...fee.feeType, unitPrice: 8000 }]);
    getPeriodNotices.mockResolvedValue(billing.periodNoticePage);
  });

  it('allows full edit only for DRAFT, limited edit for OPEN, and read-only CLOSED', async () => {
    renderWithProviders(<PeriodList canWrite />);
    expect(await screen.findByText(fee.period.name)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /chi tiết để sửa/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /sửa tên\/hạn nộp/i })).toBeInTheDocument();
    const closedRow = screen.getByText(closedPeriod.name).closest('tr');
    expect(within(closedRow).queryByRole('button', { name: /sửa|chi tiết để sửa/i })).not.toBeInTheDocument();
    expect(within(closedRow).getByRole('button', { name: 'Xem' })).toBeInTheDocument();

    const draftRow = screen.getByText(fee.period.name).closest('tr');
    fireEvent.click(within(draftRow).getByRole('button', { name: 'Chi tiết để sửa' }));
    expect(await screen.findByText('Đơn giá áp dụng')).toBeInTheDocument();
    expect(await screen.findByRole('button', { name: /^sửa đợt thu$/i })).toBeInTheDocument();
    expect(getPeriod).toHaveBeenCalledWith(fee.period.id);
    expect(getPeriodFees).toHaveBeenCalledWith(fee.period.id);
  });

  it('filters type and status via the shared FilterModal', async () => {
    renderWithProviders(<PeriodList canWrite />);
    await screen.findByText(fee.period.name);
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    const dialog = await screen.findByRole('dialog');
    fireEvent.change(within(dialog).getByLabelText(/Loại/), {
      target: { value: 'MONTHLY' },
    });
    fireEvent.change(within(dialog).getByLabelText(/Trạng thái/), {
      target: { value: 'DRAFT' },
    });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Lọc' }));
    // FilterModal delays onFilterSuccess by 300 ms of fake progress.
    await waitFor(
      () => {
        expect(listPeriods).toHaveBeenLastCalledWith(
          expect.objectContaining({ page: 0, size: 20, type: 'MONTHLY', status: 'DRAFT' }),
        );
      },
      { timeout: 3000 },
    );
  });

  it('paginates via the Sau button through onPageChange', async () => {
    listPeriods.mockResolvedValue({
      content: [fee.period],
      page: 0,
      size: 20,
      totalElements: 21,
      totalPages: 2,
    });
    renderWithProviders(<PeriodList canWrite />);
    await screen.findByText(fee.period.name);
    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    await waitFor(() => {
      expect(listPeriods).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 1, size: 20 }),
      );
    });
  });

  it('hides all period writes when canWrite is false', async () => {
    renderWithProviders(<PeriodList canWrite={false} />);
    await screen.findByText(fee.period.name);
    expect(screen.queryByRole('button', { name: /tạo đợt thu/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /chi tiết để sửa|sửa tên\/hạn nộp/i })).not.toBeInTheDocument();
  });

  it('retries fee assignment on the created period instead of creating a duplicate', async () => {
    const createdPeriod = { ...fee.period, id: 11 };
    createPeriod.mockResolvedValue(createdPeriod);
    updatePeriod.mockResolvedValue(createdPeriod);
    updatePeriodFees
      .mockRejectedValueOnce(new Error('Temporary fee update failure'))
      .mockResolvedValue(createdPeriod.periodFees);

    renderWithProviders(<PeriodList canWrite />);
    fireEvent.click(await screen.findByRole('button', { name: /tạo đợt thu/i }));
    await screen.findByRole('option', { name: fee.feeType.name });
    fireEvent.change(screen.getByLabelText('Tên đợt thu'), { target: { value: 'Đợt tháng 2' } });
    fireEvent.change(screen.getByLabelText('Ngày bắt đầu'), { target: { value: '2027-02-01' } });
    fireEvent.change(screen.getByLabelText('Ngày kết thúc'), { target: { value: '2027-02-28' } });
    fireEvent.change(screen.getByLabelText('Hạn nộp'), { target: { value: '2027-03-05' } });
    fireEvent.change(screen.getByLabelText('Loại phí 1'), { target: { value: String(fee.feeType.id) } });
    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: /^lưu$/i }));
      await waitFor(() => expect(updatePeriodFees).toHaveBeenCalledTimes(1));
    });
    expect(await screen.findByText(/đợt thu đã được tạo; chưa lưu được danh sách phí/i)).toBeInTheDocument();
    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: /^lưu$/i }));
      await waitFor(() => {
        expect(createPeriod).toHaveBeenCalledTimes(1);
        expect(updatePeriod).toHaveBeenCalledWith(
          createdPeriod.id,
          expect.objectContaining({ name: 'Đợt tháng 2' }),
        );
        expect(updatePeriodFees).toHaveBeenCalledTimes(2);
      });
    });
  }, 15000);

  it('does not send a fee update when the existing period price is cleared in DRAFT edit', async () => {
    updatePeriodFees.mockResolvedValue([]);
    updatePeriod.mockResolvedValue(fee.period);
    renderWithProviders(<PeriodList canWrite />);
    await screen.findByText(fee.period.name);
    const draftRow = screen.getByText(fee.period.name).closest('tr');
    fireEvent.click(within(draftRow).getByRole('button', { name: 'Chi tiết để sửa' }));
    fireEvent.click(await screen.findByRole('button', { name: /^sửa đợt thu$/i }));
    await screen.findByLabelText('Đơn giá đợt 1 (VND)');
    fireEvent.change(screen.getByLabelText('Đơn giá đợt 1 (VND)'), { target: { value: '' } });
    fireEvent.click(screen.getByRole('button', { name: /^lưu$/i }));
    expect(await screen.findByText(/không thể xóa đơn giá đợt của loại phí đã có trong đợt/i)).toBeInTheDocument();
    expect(updatePeriodFees).not.toHaveBeenCalled();
  });

  it('loads period notices and opens the browser-print view for authorized roles', async () => {
    renderWithProviders(<PeriodList canPrintNotices />);
    await screen.findByText(openPeriod.name);
    const openRow = screen.getByText(openPeriod.name).closest('tr');
    fireEvent.click(within(openRow).getByRole('button', { name: 'Xem' }));
    fireEvent.click(await screen.findByRole('button', { name: /in thông báo thu tiền/i }));
    expect(await screen.findByText('Thông báo thu tiền')).toBeInTheDocument();
    expect(getPeriodNotices).toHaveBeenCalledWith(openPeriod.id, expect.objectContaining({ onlyUnpaid: true, sort: 'apartmentId,asc', page: 0, size: 20 }));
    // Documented paginated rendering, not a raw dump.
    expect(await screen.findByText(/nguyễn văn a/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/chỉ hiển thị căn hộ còn nợ/i)).toBeChecked();
    expect(screen.getByLabelText(/mã căn hộ thông báo/i)).toBeInTheDocument();
  });
});
