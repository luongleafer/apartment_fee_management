import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { fee } from 'test/fixtures';
import { getPeriod, listPeriods } from 'services/feeApi';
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
    createPeriod: jest.fn(),
    updatePeriod: jest.fn(),
  };
});

const openPeriod = {
  ...fee.period,
  id: 8,
  name: 'Tháng 1/2027',
  status: 'OPEN',
};

describe('PeriodList (boilerplate)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    listPeriods.mockResolvedValue({
      content: [fee.period, openPeriod],
      page: 0,
      size: 20,
      totalElements: 2,
      totalPages: 1,
    });
    getPeriod.mockResolvedValue(fee.period);
  });

  it('with canWrite, DRAFT row shows Edit and OPEN row does not', async () => {
    renderWithProviders(<PeriodList canWrite />);
    expect(await screen.findByText(fee.period.name)).toBeInTheDocument();
    expect(await screen.findByText(openPeriod.name)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /^tạo mới$/i })).toBeInTheDocument();
    // Exactly one Edit button: the DRAFT one only.
    expect(screen.getAllByRole('button', { name: /^sửa$/i })).toHaveLength(1);
  });
});
