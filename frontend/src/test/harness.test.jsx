import React from 'react';
import { Text } from '@chakra-ui/react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { screen } from '@testing-library/react';
import {
  createTestQueryClient,
  renderWithProviders,
} from './renderWithProviders';
import { identity } from './fixtures';

const ACCOUNTS_QUERY_KEY = ['admin', 'users', 'page', 0];

function AccountSummary() {
  const { data, status } = useQuery({
    queryKey: ACCOUNTS_QUERY_KEY,
    queryFn: () => Promise.reject(new Error('Unexpected network call')),
    staleTime: Infinity,
  });

  if (status === 'error') return <Text>error</Text>;
  if (!data) return <Text>loading</Text>;
  return <Text>{`${data.totalElements} tài khoản`}</Text>;
}

describe('test harness', () => {
  it('renders Chakra UI inside the app providers', () => {
    const { queryClient } = renderWithProviders(
      <Text>Xin chào Ban quản trị</Text>,
    );

    expect(screen.getByText('Xin chào Ban quản trị')).toBeInTheDocument();
    expect(queryClient).toBeDefined();
  });

  it('serves seeded query data without a network call', () => {
    const queryClient = createTestQueryClient();
    queryClient.setQueryData(ACCOUNTS_QUERY_KEY, identity.accountPage);

    renderWithProviders(<AccountSummary />, { queryClient });

    expect(screen.getByText('2 tài khoản')).toBeInTheDocument();
  });

  it('mounts the in-memory router with the requested entry', () => {
    renderWithProviders(<Link to="/admin/bill">Hóa đơn</Link>, {
      initialEntries: ['/admin/dashboard'],
    });

    expect(screen.getByRole('link', { name: 'Hóa đơn' })).toHaveAttribute(
      'href',
      '/admin/bill',
    );
  });

  it('returns the injected query client', () => {
    const queryClient = createTestQueryClient();

    const { queryClient: result } = renderWithProviders(<Text>noop</Text>, {
      queryClient,
    });

    expect(result).toBe(queryClient);
  });

  it('creates a retry-free query client', () => {
    const options = createTestQueryClient().getDefaultOptions();

    expect(options.queries.retry).toBe(false);
    expect(options.queries.refetchOnWindowFocus).toBe(false);
    expect(options.mutations.retry).toBe(false);
  });
});
