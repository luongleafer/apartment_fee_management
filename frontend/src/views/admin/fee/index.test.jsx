import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { ROLES } from 'constants/roles';
import FeeManagement from './index';

jest.mock('hooks/useMe', () => ({ useMeQuery: jest.fn() }));
jest.mock('services/session', () => ({ getStoredUser: jest.fn(() => null) }));
jest.mock('./FeeTypeList', () => ({
  __esModule: true,
  default: ({ canWrite }) => <div data-testid="fee-write">{String(canWrite)}</div>,
}));
jest.mock('./PeriodList', () => ({
  __esModule: true,
  default: ({ canWrite, canPublishClose, canPrintNotices }) => (
    <div data-testid="period-permissions">
      {String(canWrite)}|{String(canPublishClose)}|{String(canPrintNotices)}
    </div>
  ),
}));

const { useMeQuery } = jest.requireMock('hooks/useMe');

describe('FeeManagement role policies', () => {
  it.each([
    [ROLES.ADMIN, 'true|true|true'],
    [ROLES.ACCOUNTANT, 'true|true|true'],
    [ROLES.STAFF, 'false|false|false'],
  ])('passes fee/period controls for role %s', (role, expectedPeriodPermissions) => {
    useMeQuery.mockReturnValue({ data: { role } });
    renderWithProviders(<FeeManagement />);
    expect(screen.getByTestId('fee-write')).toHaveTextContent(
      role === ROLES.STAFF ? 'false' : 'true',
    );
    expect(screen.getByTestId('period-permissions')).toHaveTextContent(expectedPeriodPermissions);
  });
});
