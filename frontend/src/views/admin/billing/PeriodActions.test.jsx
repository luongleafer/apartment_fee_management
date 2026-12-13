import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { errors } from 'test/fixtures';
import { closePeriod, publishPeriod } from 'hooks/admin/useAdminBilling';
import PeriodActions from './PeriodActions';

jest.mock('hooks/admin/useAdminBilling', () => ({
  __esModule: true,
  useBillingMutations: jest.fn(),
}));

const { useBillingMutations } = jest.requireMock('hooks/admin/useAdminBilling');

function mockMutations({ publishImpl, closeImpl } = {}) {
  useBillingMutations.mockReturnValue({
    publishPeriod: { mutateAsync: publishImpl || jest.fn().mockResolvedValue({}), isPending: false },
    closePeriod: { mutateAsync: closeImpl || jest.fn().mockResolvedValue({}), isPending: false },
  });
}

describe('PeriodActions (boilerplate)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    mockMutations();
  });

  it('DRAFT shows Publish only', async () => {
    renderWithProviders(<PeriodActions period={{ id: 7, status: 'DRAFT' }} />);
    expect(await screen.findByRole('button', { name: /^phát hành$/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^đóng đợt$/i })).not.toBeInTheDocument();
  });

  it('OPEN shows Close only', async () => {
    renderWithProviders(<PeriodActions period={{ id: 7, status: 'OPEN' }} />);
    expect(await screen.findByRole('button', { name: /^đóng đợt$/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^phát hành$/i })).not.toBeInTheDocument();
  });

  it('CLOSED renders nothing', () => {
    renderWithProviders(<PeriodActions period={{ id: 7, status: 'CLOSED' }} />);
    expect(screen.queryByRole('button', { name: /phát hành|đóng đợt/i })).not.toBeInTheDocument();
  });

  it('publish 409 PERIOD_ALREADY_PUBLISHED shows Alert text', async () => {
    const publishMock = jest.fn().mockRejectedValue(
      errors.axiosError(409, errors.periodAlreadyPublishedError),
    );
    mockMutations({ publishImpl: publishMock });
    renderWithProviders(<PeriodActions period={{ id: 7, status: 'DRAFT' }} />);

    fireEvent.click(await screen.findByRole('button', { name: /^phát hành$/i }));
    // Confirm dialog button (also labelled Publish) appears in the portal.
    const confirmButtons = await screen.findAllByRole('button', { name: /^phát hành$/i });
    fireEvent.click(confirmButtons[confirmButtons.length - 1]);

    expect(await screen.findByText(errors.periodAlreadyPublishedError.message)).toBeInTheDocument();
    await waitFor(() => expect(publishMock).toHaveBeenCalledWith(7));
    expect(publishPeriod).toBeUndefined(); // hook is mocked; service never called directly
    expect(closePeriod).toBeUndefined();
  });
});
