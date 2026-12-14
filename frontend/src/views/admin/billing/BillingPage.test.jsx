import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { adminRoutes } from 'routes';
import BillingPage from './BillingPage';

jest.mock('./ObligationsList', () => ({
  __esModule: true,
  default: () => <div>Danh sách công nợ</div>,
}));
jest.mock('./PaymentsList', () => ({
  __esModule: true,
  default: () => <div>Danh sách thanh toán</div>,
}));

describe('BillingPage', () => {
  it('is mounted on the admin billing route', () => {
    const billingRoute = adminRoutes.find((route) => route.path === '/bill');
    expect(billingRoute.component.type).toBe(BillingPage);
  });

  it('keeps unresolved payment operations explicit and renders both billing sections', () => {
    renderWithProviders(<BillingPage />);
    expect(screen.getByText('Danh sách công nợ')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('tab', { name: 'Thanh toán' }));
    expect(screen.getByText('Danh sách thanh toán')).toBeInTheDocument();
    expect(screen.getByText(/chờ phụ trách hợp đồng thống nhất/i)).toBeInTheDocument();
  });
});
