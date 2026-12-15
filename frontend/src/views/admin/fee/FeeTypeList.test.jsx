import React from 'react';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { fee } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import { listFeeTypes } from 'services/feeApi';
import FeeTypeList from './FeeTypeList';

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
    createPeriod: jest.fn(),
    updatePeriod: jest.fn(),
  };
});

describe('FeeTypeList', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    listFeeTypes.mockResolvedValue(fee.feeTypePage);
  });

  it('renders fee type name and formatted price', async () => {
    renderWithProviders(<FeeTypeList />);
    expect(await screen.findByText(fee.feeType.name)).toBeInTheDocument();
    expect(
      await screen.findByText(formatVnd(fee.feeType.unitPrice)),
    ).toBeInTheDocument();
  });

  it('canWrite=false hides create/edit/deactivation actions', async () => {
    renderWithProviders(<FeeTypeList canWrite={false} />);
    await screen.findByText(fee.feeType.name);
    expect(screen.queryByRole('button', { name: /^tạo loại phí$/i })).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: /^sửa$/i }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: /^vô hiệu hóa$/i }),
    ).not.toBeInTheDocument();
  });

  it('canWrite=true shows create/edit/deactivation actions', async () => {
    renderWithProviders(<FeeTypeList canWrite />);
    await screen.findByText(fee.feeType.name);
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: /^tạo loại phí$/i }),
      ).toBeInTheDocument();
    });
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: /^sửa$/i }),
      ).toBeInTheDocument();
    });
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: /^vô hiệu hóa$/i }),
      ).toBeInTheDocument();
    });
  });

  it('search maps the trimmed keyword to the name param, never keyword', async () => {
    renderWithProviders(<FeeTypeList />);
    await screen.findByText(fee.feeType.name);
    fireEvent.change(screen.getByLabelText('Tên loại phí'), {
      target: { value: '  Phí quản  ' },
    });
    // ServerTable debounces search input by 300 ms.
    await waitFor(
      () => {
        expect(listFeeTypes).toHaveBeenLastCalledWith(
          expect.objectContaining({ page: 0, size: 20, name: 'Phí quản' }),
        );
      },
      { timeout: 3000 },
    );
    listFeeTypes.mock.calls.forEach(([params]) => {
      expect(params).not.toHaveProperty('keyword');
    });
  });

  it('filters calcMethod and active via the shared FilterModal', async () => {
    renderWithProviders(<FeeTypeList />);
    await screen.findByText(fee.feeType.name);
    // Apply a name search first: the modal handler must merge into current
    // params, so the name filter survives (never replace-set params).
    fireEvent.change(screen.getByLabelText('Tên loại phí'), {
      target: { value: 'Phí quản' },
    });
    // ServerTable debounces search input by 300 ms.
    await waitFor(
      () => {
        expect(listFeeTypes).toHaveBeenLastCalledWith(
          expect.objectContaining({ page: 0, size: 20, name: 'Phí quản' }),
        );
      },
      { timeout: 3000 },
    );
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    const dialog = await screen.findByRole('dialog');
    fireEvent.change(within(dialog).getByLabelText(/Cách tính/), {
      target: { value: 'PER_M2' },
    });
    fireEvent.change(within(dialog).getByLabelText(/Trạng thái/), {
      target: { value: 'false' },
    });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Lọc' }));
    // FilterModal delays onFilterSuccess by 300 ms of fake progress.
    await waitFor(
      () => {
        expect(listFeeTypes).toHaveBeenLastCalledWith(
          expect.objectContaining({
            page: 0,
            size: 20,
            name: 'Phí quản',
            calcMethod: 'PER_M2',
            active: false,
          }),
        );
      },
      { timeout: 3000 },
    );
  });

  it('paging keeps the name filter applied through search', async () => {
    listFeeTypes.mockResolvedValue({
      ...fee.feeTypePage,
      totalElements: 21,
      totalPages: 2,
    });
    renderWithProviders(<FeeTypeList />);
    await screen.findByText(fee.feeType.name);
    fireEvent.change(screen.getByLabelText('Tên loại phí'), {
      target: { value: 'Phí quản' },
    });
    await waitFor(
      () => {
        expect(listFeeTypes).toHaveBeenLastCalledWith(
          expect.objectContaining({ page: 0, size: 20, name: 'Phí quản' }),
        );
      },
      { timeout: 3000 },
    );
    // The search refetch swaps the table for ServerTable's spinner, so
    // wait for the pagination controls to remount before clicking.
    fireEvent.click(await screen.findByRole('button', { name: 'Sau' }));
    await waitFor(() => {
      expect(listFeeTypes).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 1, size: 20, name: 'Phí quản' }),
      );
    });
  });
});
