import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { fee } from 'test/fixtures';
import { listFeeTypes } from 'services/feeApi';
import PeriodModal from './PeriodModal';

jest.mock('services/feeApi', () => ({
  ...jest.requireActual('services/feeApi'),
  listFeeTypes: jest.fn(),
}));

describe('PeriodModal API fields and state rules', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    listFeeTypes.mockResolvedValue({
      content: [fee.feeType],
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 1,
    });
  });

  it('submits fee selection and override separately using paymentDueDate', async () => {
    const onSave = jest.fn();
    renderWithProviders(
      <PeriodModal isOpen onClose={jest.fn()} onSave={onSave} initialValues={{}} />,
    );
    await screen.findByRole('option', { name: fee.feeType.name });
    fireEvent.change(screen.getByLabelText('Tên đợt thu'), { target: { value: 'Đợt tháng 1' } });
    fireEvent.change(screen.getByLabelText('Ngày bắt đầu'), { target: { value: '2027-01-01' } });
    fireEvent.change(screen.getByLabelText('Ngày kết thúc'), { target: { value: '2027-01-31' } });
    fireEvent.change(screen.getByLabelText('Hạn nộp'), { target: { value: '2027-02-05' } });
    fireEvent.change(screen.getByLabelText('Loại phí 1'), { target: { value: String(fee.feeType.id) } });
    fireEvent.change(screen.getByLabelText('Đơn giá đợt 1 (VND)'), { target: { value: '8000' } });
    fireEvent.click(screen.getByRole('button', { name: /^lưu$/i }));

    expect(onSave).toHaveBeenCalledWith({
      name: 'Đợt tháng 1',
      type: 'MONTHLY',
      startDate: '2027-01-01',
      endDate: '2027-01-31',
      paymentDueDate: '2027-02-05',
      fees: [{ feeTypeId: fee.feeType.id, overrideUnitPrice: 8000 }],
    });
    expect(onSave.mock.calls[0][0]).not.toHaveProperty('dueDate');
  });

  it('limits OPEN period editing to name and paymentDueDate', () => {
    const onSave = jest.fn();
    renderWithProviders(
      <PeriodModal
        isOpen
        onClose={jest.fn()}
        onSave={onSave}
        initialValues={{ ...fee.period, status: 'OPEN' }}
      />,
    );
    fireEvent.change(screen.getByLabelText('Tên đợt thu'), { target: { value: 'Đợt đã phát hành - đổi tên' } });
    fireEvent.change(screen.getByLabelText('Hạn nộp'), { target: { value: '2027-01-10' } });
    expect(screen.queryByLabelText('Ngày bắt đầu')).not.toBeInTheDocument();
    expect(screen.queryByText('Các loại phí trong đợt')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /^lưu$/i }));
    expect(onSave).toHaveBeenCalledWith({
      name: 'Đợt đã phát hành - đổi tên',
      paymentDueDate: '2027-01-10',
    });
  });

  it('blocks clearing the period price of a fee already in a DRAFT period', async () => {
    const onSave = jest.fn();
    renderWithProviders(
      <PeriodModal
        isOpen
        onClose={jest.fn()}
        onSave={onSave}
        initialValues={{
          ...fee.period,
          status: 'DRAFT',
          periodFees: [{ ...fee.feeType, feeTypeId: fee.feeType.id, unitPrice: 8000 }],
        }}
      />,
    );
    await screen.findByRole('option', { name: fee.feeType.name });
    fireEvent.change(screen.getByLabelText('Đơn giá đợt 1 (VND)'), { target: { value: '' } });
    fireEvent.click(screen.getByRole('button', { name: /^lưu$/i }));
    expect(await screen.findByText(/không thể xóa đơn giá đợt của loại phí đã có trong đợt/i)).toBeInTheDocument();
    expect(onSave).not.toHaveBeenCalled();
  });

  it('shows a parsed server message when the errors array is empty', () => {
    renderWithProviders(
      <PeriodModal
        isOpen
        onClose={jest.fn()}
        initialValues={{}}
        serverErrors={{ errors: [], message: 'Không thể cập nhật danh sách phí.' }}
      />,
    );
    expect(screen.getByText('Không thể cập nhật danh sách phí.')).toBeInTheDocument();
  });
});
