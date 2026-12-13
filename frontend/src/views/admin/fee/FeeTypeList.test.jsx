import React from 'react';
import { screen, waitFor } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { fee } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import { listFeeTypes } from 'services/feeApi';
import FeeTypeList from './FeeTypeList';

jest.mock('services/feeApi', () => {
  const actual = jest.requireActual('services/feeApi');
  return { ...actual, listFeeTypes: jest.fn(), createFeeType: jest.fn(), updateFeeType: jest.fn(), deactivateFeeType: jest.fn(), listPeriods: jest.fn(), getPeriod: jest.fn(), createPeriod: jest.fn(), updatePeriod: jest.fn() };
});

describe('FeeTypeList (boilerplate)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    listFeeTypes.mockResolvedValue(fee.feeTypePage);
  });

  it('renders fee type name and formatted price', async () => {
    renderWithProviders(<FeeTypeList />);
    expect(await screen.findByText(fee.feeType.name)).toBeInTheDocument();
    expect(await screen.findByText(formatVnd(fee.feeType.unitPrice))).toBeInTheDocument();
  });

  it('canWrite=false hides Create/Edit/Deactivate', async () => {
    renderWithProviders(<FeeTypeList canWrite={false} />);
    await screen.findByText(fee.feeType.name);
    expect(screen.queryByRole('button', { name: /create/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /edit/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /deactivate/i })).not.toBeInTheDocument();
  });

  it('canWrite=true shows Create/Edit/Deactivate', async () => {
    renderWithProviders(<FeeTypeList canWrite />);
    await screen.findByText(fee.feeType.name);
    await waitFor(() => {
      expect(screen.getByRole('button', { name: /create/i })).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /edit/i })).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /deactivate/i })).toBeInTheDocument();
    });
  });
});
