import React from 'react';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing } from 'test/fixtures';
import { formatVnd } from 'utils/formatters';
import { getObligation, listObligations } from 'services/billingApi';
import ObligationsList from './ObligationsList';

jest.mock('services/billingApi', () => {
  const actual = jest.requireActual('services/billingApi');
  return { ...actual, listObligations: jest.fn(), getObligation: jest.fn() };
});

// Open the shared FilterModal via the ServerTable "Lọc" trigger. While it is
// open there are two "Lọc" buttons (trigger + modal submit), so always scope
// modal queries within the dialog. Labels carry a trailing "*" from
// showRequired, hence the regex label queries.
async function openFilterModal() {
  fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
  return screen.findByRole('dialog');
}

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
    const row = screen.getByText(billing.obligation.apartment.code).closest('tr');
    fireEvent.click(within(row).getByRole('button', { name: 'Xem' }));
    // Detail snapshot renders the server-sourced amount and remaining balance.
    await screen.findByText(/còn lại:/i);
    expect(screen.getAllByText(formatVnd(billing.obligation.amountDue)).length).toBeGreaterThan(0);
    expect(getObligation).toHaveBeenCalledWith(billing.obligation.id);
  });

  it('sends documented upper-case status values to the obligations API', async () => {
    renderWithProviders(<ObligationsList />);
    await screen.findByText(formatVnd(billing.obligation.amountDue));
    const dialog = await openFilterModal();
    expect(within(dialog).getByRole('option', { name: 'Chưa nộp' })).toHaveValue('UNPAID');
    expect(within(dialog).getByRole('option', { name: 'Nộp một phần' })).toHaveValue('PARTIAL');
    expect(within(dialog).getByRole('option', { name: 'Đã nộp' })).toHaveValue('PAID');

    fireEvent.change(within(dialog).getByLabelText(/Trạng thái/), {
      target: { value: 'PARTIAL' },
    });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Lọc' }));

    // FilterModal delays onFilterSuccess by 300 ms of fake progress.
    await waitFor(
      () => expect(listObligations).toHaveBeenLastCalledWith({
        page: 0,
        size: 20,
        status: 'PARTIAL',
      }),
      { timeout: 3000 },
    );
  });

  it('pages via ServerTable onPageChange and keeps the applied apartmentId filter', async () => {
    listObligations.mockResolvedValue({ ...billing.obligationPage, totalElements: 35, totalPages: 2 });
    renderWithProviders(<ObligationsList />);
    await screen.findByText(formatVnd(billing.obligation.amountDue));
    const dialog = await openFilterModal();
    fireEvent.change(within(dialog).getByLabelText(/Mã căn hộ/), { target: { value: '2' } });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Lọc' }));
    // FilterModal delays onFilterSuccess by 300 ms of fake progress.
    await waitFor(() => expect(listObligations).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 0,
      size: 20,
      apartmentId: '2',
    })), { timeout: 3000 });
    await screen.findByText(formatVnd(billing.obligation.amountDue));
    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    await waitFor(() => expect(listObligations).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 1,
      size: 20,
      apartmentId: '2',
    })));
  });

  it('filters obligations by apartmentId (billing.md:285-295)', async () => {
    renderWithProviders(<ObligationsList />);
    await screen.findByText(formatVnd(billing.obligation.amountDue));
    const dialog = await openFilterModal();
    fireEvent.change(within(dialog).getByLabelText(/Mã căn hộ/), { target: { value: '2' } });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Lọc' }));
    // FilterModal delays onFilterSuccess by 300 ms of fake progress.
    await waitFor(() => expect(listObligations).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 0,
      size: 20,
      apartmentId: '2',
    })), { timeout: 3000 });
  });
});
