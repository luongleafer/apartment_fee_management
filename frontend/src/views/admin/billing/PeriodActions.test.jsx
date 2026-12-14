import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { errors } from 'test/fixtures';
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

describe('PeriodActions', () => {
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

  it('publish success shows publishedObligations count', async () => {
    const mutation = jest.fn().mockResolvedValue({ periodId: 7, publishedObligations: 12 });
    mockMutations({ publishImpl: mutation });
    renderWithProviders(<PeriodActions period={{ id: 7, status: 'DRAFT' }} />);
    fireEvent.click(await screen.findByRole('button', { name: /^phát hành$/i }));
    const buttons = await screen.findAllByRole('button', { name: /^phát hành$/i });
    fireEvent.click(buttons[buttons.length - 1]);
    expect(await screen.findByText(/tạo 12 khoản phải nộp/i)).toBeInTheDocument();
  });

  it.each([
    ['publish', 409, errors.periodPublishedError],
    ['publish', 422, errors.cannotPublishError],
    ['publish', 422, errors.emptyPeriodError],
    ['publish', 422, errors.inactiveFeeTypePublishError],
    ['close', 409, errors.unpublishedPeriodError],
    ['close', 409, errors.periodClosedError],
  ])('shows the server message for %s error %s', async (action, status, fixture) => {
    const mutation = jest.fn().mockRejectedValue(errors.axiosError(status, fixture));
    mockMutations(action === 'publish' ? { publishImpl: mutation } : { closeImpl: mutation });
    const isPublish = action === 'publish';
    const actionLabel = isPublish ? /^phát hành$/i : /^đóng đợt$/i;
    renderWithProviders(
      <PeriodActions period={{ id: 7, status: isPublish ? 'DRAFT' : 'OPEN' }} />,
    );

    fireEvent.click(await screen.findByRole('button', { name: actionLabel }));
    const buttons = await screen.findAllByRole('button', { name: actionLabel });
    fireEvent.click(buttons[buttons.length - 1]);

    expect(await screen.findByText(fixture.message)).toBeInTheDocument();
    await waitFor(() => expect(mutation).toHaveBeenCalledWith(7));
  });
});
