import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import { getObligation, listObligations } from 'services/billingApi';
import ObligationsList from './ObligationsList';

jest.mock('services/billingApi', () => {
  const actual = jest.requireActual('services/billingApi');
  return { ...actual, listObligations: jest.fn(), getObligation: jest.fn() };
});

describe('ObligationsList (boilerplate)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    listObligations.mockResolvedValue(billing.obligationPage);
    getObligation.mockResolvedValue(billing.obligation);
  });

  it('renders obligation row + status; clicking row shows detail snapshot amount', async () => {
    renderWithProviders(<ObligationsList />);
    expect(await screen.findByText(formatVnd(billing.obligation.amountDue))).toBeInTheDocument();
    // status label via formatEnumLabel (Vietnamese for UNPAID) — find cell containing it
    fireEvent.click(screen.getByRole('button', { name: billing.obligation.apartment.code }));
    // Detail snapshot renders the server-sourced amount and remaining balance.
    await screen.findByText(/còn lại:/i);
    expect(screen.getAllByText(formatVnd(billing.obligation.amountDue)).length).toBeGreaterThan(0);
    expect(getObligation).toHaveBeenCalledWith(billing.obligation.id);
  });

  it('sends documented upper-case status values to the obligations API', async () => {
    renderWithProviders(<ObligationsList />);
    await screen.findByText(formatVnd(billing.obligation.amountDue));
    expect(screen.getByRole('option', { name: 'Chưa nộp' })).toHaveValue('UNPAID');
    expect(screen.getByRole('option', { name: 'Nộp một phần' })).toHaveValue('PARTIAL');
    expect(screen.getByRole('option', { name: 'Đã nộp' })).toHaveValue('PAID');

    fireEvent.change(screen.getByLabelText('Lọc theo trạng thái'), {
      target: { value: 'PARTIAL' },
    });

    await waitFor(() => expect(listObligations).toHaveBeenLastCalledWith({
      page: 0,
      size: 20,
      status: 'PARTIAL',
    }));
  });

  it('filters obligations by apartmentId (billing.md:285-295)', async () => {
    renderWithProviders(<ObligationsList />);
    await screen.findByText(formatVnd(billing.obligation.amountDue));
    fireEvent.change(screen.getByLabelText('Mã căn hộ cần lọc'), { target: { value: '2' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    await waitFor(() => expect(listObligations).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 0,
      size: 20,
      apartmentId: '2',
    })));
  });
});
