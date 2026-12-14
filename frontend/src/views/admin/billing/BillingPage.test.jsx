import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { ROLES } from 'constants/roles';
import { adminRoutes } from 'routes';
import BillingPage from './BillingPage';

jest.mock('hooks/useMe', () => ({ useMeQuery: jest.fn() }));
jest.mock('services/session', () => ({ getStoredUser: jest.fn(() => null) }));
jest.mock('./ObligationsList', () => ({
  __esModule: true,
  default: () => <div>Danh sách công nợ</div>,
}));
jest.mock('./PaymentsList', () => ({
  __esModule: true,
  default: ({ canPrintReceipt }) => (
    <div data-testid="payments-can-print">{String(canPrintReceipt)}</div>
  ),
}));

const { useMeQuery } = jest.requireMock('hooks/useMe');

describe('BillingPage', () => {
  beforeEach(() => {
    useMeQuery.mockReturnValue({ data: { role: ROLES.ADMIN } });
  });

  it('is mounted on the admin billing route', () => {
    const billingRoute = adminRoutes.find((route) => route.path === '/bill');
    expect(billingRoute.component.type).toBe(BillingPage);
  });

  it('keeps the not-yet-implemented payment submission explicit and renders both billing sections', () => {
    renderWithProviders(<BillingPage />);
    expect(screen.getByText('Danh sách công nợ')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('tab', { name: 'Thanh toán' }));
    expect(screen.getByText(/chưa được triển khai gửi yêu cầu/i)).toBeInTheDocument();
  });

  it.each([
    [ROLES.ADMIN, 'true'],
    [ROLES.ACCOUNTANT, 'true'],
    [ROLES.STAFF, 'false'],
  ])('threads canPrintReceipt for role %s', (role, expected) => {
    useMeQuery.mockReturnValue({ data: { role } });
    renderWithProviders(<BillingPage />);
    fireEvent.click(screen.getByRole('tab', { name: 'Thanh toán' }));
    expect(screen.getByTestId('payments-can-print')).toHaveTextContent(expected);
  });
});
