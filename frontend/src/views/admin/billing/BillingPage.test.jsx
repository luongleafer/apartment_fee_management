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
jest.mock('./PaymentForm', () => ({
  __esModule: true,
  default: ({ onCreated }) => (
    <div data-testid="payment-form">
      Ghi nhận thanh toán
      <button type="button" onClick={() => onCreated?.({ id: 2002 })}>mock-create</button>
    </div>
  ),
}));
jest.mock('./PaymentsList', () => ({
  __esModule: true,
  default: ({ onSelect }) => (
    <div data-testid="payments-list">
      Danh sách thanh toán
      <button type="button" onClick={() => onSelect?.({ id: 1001 })}>mock-row</button>
    </div>
  ),
}));
jest.mock('./PaymentDetailLookup', () => ({
  __esModule: true,
  default: ({ canCancel, initialId }) => (
    <div data-testid="payment-lookup" data-can-cancel={String(canCancel)} data-initial-id={initialId ?? ''}>Tra cứu thanh toán</div>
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

  it('renders both billing sections without the removed decision-7 alert', () => {
    renderWithProviders(<BillingPage />);
    expect(screen.getByText('Danh sách công nợ')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('tab', { name: 'Thanh toán' }));
    expect(screen.queryByText(/chưa được triển khai gửi yêu cầu/i)).not.toBeInTheDocument();
    expect(screen.getByTestId('payment-form')).toBeInTheDocument();
    expect(screen.getByTestId('payment-lookup')).toBeInTheDocument();
  });

  it('payments list row click feeds the id lookup', () => {
    renderWithProviders(<BillingPage />);
    fireEvent.click(screen.getByRole('tab', { name: 'Thanh toán' }));
    expect(screen.getByTestId('payments-list')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'mock-row' }));
    expect(screen.getByTestId('payment-lookup')).toHaveAttribute('data-initial-id', '1001');
  });

  it('a newly created payment wins over an earlier row-click lookup', () => {
    renderWithProviders(<BillingPage />);
    fireEvent.click(screen.getByRole('tab', { name: 'Thanh toán' }));
    fireEvent.click(screen.getByRole('button', { name: 'mock-row' }));
    expect(screen.getByTestId('payment-lookup')).toHaveAttribute('data-initial-id', '1001');
    fireEvent.click(screen.getByRole('button', { name: 'mock-create' }));
    expect(screen.getByTestId('payment-lookup')).toHaveAttribute('data-initial-id', '2002');
  });

  it.each([
    [ROLES.ADMIN, true, 'true'],
    [ROLES.ACCOUNTANT, true, 'false'],
    [ROLES.STAFF, false, 'false'],
  ])('role %s: payment form visible=%s, lookup always visible, canCancel=%s', (role, formVisible, cancelExpected) => {
    useMeQuery.mockReturnValue({ data: { role } });
    renderWithProviders(<BillingPage />);
    fireEvent.click(screen.getByRole('tab', { name: 'Thanh toán' }));
    // Receipt lookup is role=all (BILLING_READ) — STAFF can lookup too.
    expect(screen.getByTestId('payment-lookup')).toBeInTheDocument();
    expect(screen.getByTestId('payment-lookup')).toHaveAttribute('data-can-cancel', cancelExpected);
    if (formVisible) {
      expect(screen.getByTestId('payment-form')).toBeInTheDocument();
    } else {
      expect(screen.queryByTestId('payment-form')).not.toBeInTheDocument();
    }
  });
});
