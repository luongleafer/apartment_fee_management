import React from 'react';
import { render } from '@testing-library/react';
import { ChakraProvider } from '@chakra-ui/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import theme from '../theme/theme';

/** Fresh QueryClient per test: no retries, no cache leaking between tests. */
export function createTestQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
        gcTime: 0,
        refetchOnWindowFocus: false,
      },
      mutations: {
        retry: false,
      },
    },
  });
}

/**
 * Render a component inside the same providers the app uses. Tests can pass
 * their own `queryClient` when they need to inspect/invalidate the cache, and
 * `initialEntries` to start the in-memory router on a given route.
 */
export function renderWithProviders(
  ui,
  {
    queryClient = createTestQueryClient(),
    initialEntries = ['/'],
    ...renderOptions
  } = {},
) {
  function Wrapper({ children }) {
    return (
      <QueryClientProvider client={queryClient}>
        <ChakraProvider theme={theme}>
          <MemoryRouter initialEntries={initialEntries}>
            {children}
          </MemoryRouter>
        </ChakraProvider>
      </QueryClientProvider>
    );
  }

  return {
    queryClient,
    ...render(ui, { wrapper: Wrapper, ...renderOptions }),
  };
}
