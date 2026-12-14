import React from 'react';
import { screen, waitFor } from '@testing-library/react';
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
});
