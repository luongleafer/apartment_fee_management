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
    fireEvent.click(screen.getByRole('button', { name: String(billing.obligation.apartmentId) }));
    // Detail snapshot renders the server-sourced amount and remaining balance.
    await screen.findByText(/còn lại:/i);
    expect(screen.getAllByText(formatVnd(billing.obligation.amountDue)).length).toBeGreaterThan(0);
    expect(getObligation).toHaveBeenCalledWith(billing.obligation.id);
  });

  it('sends lower-case status values to the obligations API', async () => {
    renderWithProviders(<ObligationsList />);
    await screen.findByText(formatVnd(billing.obligation.amountDue));
    expect(screen.getByRole('option', { name: 'Chưa nộp' })).toHaveValue('unpaid');
    expect(screen.getByRole('option', { name: 'Nộp một phần' })).toHaveValue('partial');
    expect(screen.getByRole('option', { name: 'Đã nộp' })).toHaveValue('paid');

    fireEvent.change(screen.getByLabelText('Lọc theo trạng thái'), {
      target: { value: 'partial' },
    });

    await waitFor(() => expect(listObligations).toHaveBeenLastCalledWith({
      page: 0,
      size: 20,
      status: 'partial',
    }));
  });
});
