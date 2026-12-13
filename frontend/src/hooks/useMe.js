import { useQuery } from '@tanstack/react-query';
import { getMe } from 'services/identityApi';
import { getToken, setStoredUser } from 'services/session';

// Session-scoped key: deliberately not nested under the admin keys.
export const ME_QUERY_KEY = ['me'];

/**
 * Bootstrap the current user from GET /me on app load. Runs only when a
 * token is stored, and keeps the stored user in sync with the server copy.
 */
export function useMeQuery() {
  const hasToken = Boolean(getToken());
  return useQuery({
    queryKey: ME_QUERY_KEY,
    enabled: hasToken,
    queryFn: async () => {
      const me = await getMe();
      if (me) setStoredUser(me);
      return me;
    },
  });
}
