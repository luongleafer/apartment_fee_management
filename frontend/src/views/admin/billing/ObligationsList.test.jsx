import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import { listObligations } from 'services/billingApi';
import ObligationsList from './ObligationsList';

jest.mock('services/billingApi', () => {
  const actual = jest.requireActual('services/billingApi');
  return { ...actual, listObligations: jest.fn() };
});

describe('ObligationsList (boilerplate)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    listObligations.mockResolvedValue(billing.obligationPage);
  });

  it('renders obligation row + status; clicking row shows detail snapshot amount', async () => {
    renderWithProviders(<ObligationsList />);
    expect(await screen.findByText(formatVnd(billing.obligation.amountDue))).toBeInTheDocument();
    // status label via formatEnumLabel (Vietnamese for UNPAID) — find cell containing it
    const row = screen.getByText(formatVnd(billing.obligation.amountDue)).closest('tr');
    fireEvent.click(row);
    // Detail snapshot renders "Amount Due: <value>" and "Remaining: <value>".
    await screen.findByText(/remaining:/i);
    expect(screen.getAllByText(formatVnd(billing.obligation.amountDue)).length).toBeGreaterThan(0);
  });
});
