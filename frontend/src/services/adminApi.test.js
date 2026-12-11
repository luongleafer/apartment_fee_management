/*
 * Characterization tests for the legacy admin transport.
 *
 * Every endpoint in `services/adminApi.js` belongs to the legacy `/admin/*`
 * surface that is being migrated in M1–M4; the target contract and the known
 * exceptions are listed in `frontend/src/services/AGENTS.md`. These tests pin
 * today's behavior (paths, methods, request bodies, unwrapping) so a migration
 * changes them on purpose. Several operations are removal-slated and covered
 * as-is: `users.remove`/`batchDelete` (M1-18), `users.notify` (M5-02),
 * `bills.remove`/`confirmPayment` (M4-14), `bills.batchUpdateStatus` and
 * `apartments.batchUpdateStatus` (M2-02). They assert the current code, not the
 * target contract.
 */
import api from 'services/apiConfig';
import { usersApi, billsApi, apartmentsApi } from './adminApi';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: {
    get: jest.fn(),
    post: jest.fn(),
    put: jest.fn(),
    delete: jest.fn(),
  },
}));

const listCases = [
  {
    name: 'usersApi.list',
    resource: usersApi,
    basePath: '/admin/users',
    filterPath: '/residents/admin/filter',
  },
  {
    name: 'billsApi.list',
    resource: billsApi,
    basePath: '/admin/bills',
    filterPath: '/bills/filter',
  },
  {
    name: 'apartmentsApi.list',
    resource: apartmentsApi,
    basePath: '/apartments/list',
    filterPath: '/apartments/filter',
  },
];

const payload = { name: 'Example' };

const operationCases = [
  {
    name: 'usersApi.view',
    resource: usersApi,
    invoke: (resource) => resource.view(7),
    method: 'get',
    args: ['/admin/users/resident-info/7'],
  },
  {
    name: 'usersApi.editDetail',
    resource: usersApi,
    invoke: (resource) => resource.editDetail(7),
    method: 'get',
    args: ['/admin/users/edit/7'],
    response: { data: { resident: { id: 7, fullName: 'An' } } },
    expected: { id: 7, fullName: 'An' },
  },
  {
    name: 'usersApi.create',
    resource: usersApi,
    invoke: (resource) => resource.create(payload),
    method: 'post',
    args: ['/admin/users/add', payload],
  },
  {
    name: 'usersApi.update',
    resource: usersApi,
    invoke: (resource) => resource.update(7, payload),
    method: 'post',
    args: ['/admin/users/edit/7', payload],
  },
  {
    name: 'usersApi.remove',
    resource: usersApi,
    invoke: (resource) => resource.remove(7),
    method: 'post',
    args: ['/admin/users/delete/7'],
  },
  {
    name: 'usersApi.activate',
    resource: usersApi,
    invoke: (resource) => resource.activate(7),
    method: 'post',
    args: ['/admin/users/activate/7'],
  },
  {
    name: 'usersApi.deactivate',
    resource: usersApi,
    invoke: (resource) => resource.deactivate(7),
    method: 'post',
    args: ['/admin/users/deactivate/7'],
  },
  {
    name: 'usersApi.batchActivate',
    resource: usersApi,
    invoke: (resource) => resource.batchActivate([1, 2]),
    method: 'post',
    args: ['/admin/users/batch/activate', { ids: [1, 2] }],
  },
  {
    name: 'usersApi.batchDelete',
    resource: usersApi,
    invoke: (resource) => resource.batchDelete([1, 2]),
    method: 'post',
    args: ['/admin/users/batch/delete', { ids: [1, 2] }],
  },
  {
    name: 'usersApi.notify',
    resource: usersApi,
    invoke: (resource) =>
      resource.notify({ ids: [1, 2], message: 'hello' }),
    method: 'post',
    args: ['/admin/users/batch/notify', { ids: [1, 2], message: 'hello' }],
  },
  {
    name: 'billsApi.view',
    resource: billsApi,
    invoke: (resource) => resource.view(7),
    method: 'get',
    args: ['/admin/bills/7'],
  },
  {
    name: 'billsApi.create',
    resource: billsApi,
    invoke: (resource) => resource.create(payload),
    method: 'post',
    args: ['/admin/bills', payload],
  },
  {
    name: 'billsApi.update',
    resource: billsApi,
    invoke: (resource) => resource.update(7, payload),
    method: 'put',
    args: ['/admin/bills/edit/7', payload],
  },
  {
    name: 'billsApi.remove',
    resource: billsApi,
    invoke: (resource) => resource.remove(7),
    method: 'delete',
    args: ['/admin/bills/7'],
  },
  {
    name: 'billsApi.confirmPayment',
    resource: billsApi,
    invoke: (resource) => resource.confirmPayment(7),
    method: 'post',
    args: ['/admin/bills/7/confirm-payment'],
  },
  {
    name: 'billsApi.batchUpdateStatus',
    resource: billsApi,
    invoke: (resource) =>
      resource.batchUpdateStatus({ ids: [1, 2], status: 'PAID' }),
    method: 'post',
    args: ['/bills/batch-update-status', { ids: [1, 2], status: 'PAID' }],
  },
  {
    name: 'apartmentsApi.viewResidents',
    resource: apartmentsApi,
    invoke: (resource) => resource.viewResidents(9),
    method: 'get',
    args: ['/admin/apartment-list/residents/9'],
  },
  {
    name: 'apartmentsApi.editDetail',
    resource: apartmentsApi,
    invoke: (resource) => resource.editDetail(9),
    method: 'get',
    args: ['/admin/apartment-list/edit-apartment/9'],
    response: { data: { id: 9, apartmentName: 'A-101' } },
    expected: { id: 9, apartmentName: 'A-101' },
  },
  {
    name: 'apartmentsApi.create',
    resource: apartmentsApi,
    invoke: (resource) => resource.create(payload),
    method: 'post',
    args: ['/admin/apartment-list/add-apartment', payload],
  },
  {
    name: 'apartmentsApi.update',
    resource: apartmentsApi,
    invoke: (resource) => resource.update({ id: 9, ...payload }),
    method: 'post',
    args: ['/admin/apartment-list/edit-apartment', { id: 9, ...payload }],
  },
  {
    name: 'apartmentsApi.remove',
    resource: apartmentsApi,
    invoke: (resource) => resource.remove(9),
    method: 'delete',
    args: ['/admin/apartment-list/delete/9'],
  },
  {
    name: 'apartmentsApi.batchUpdateStatus',
    resource: apartmentsApi,
    invoke: (resource) =>
      resource.batchUpdateStatus({ ids: [1, 2], status: 'OCCUPIED' }),
    method: 'post',
    args: ['/apartments/batch-update-status', { ids: [1, 2], status: 'OCCUPIED' }],
  },
  {
    name: 'usersApi.exportFile',
    resource: usersApi,
    invoke: (resource) => resource.exportFile(),
    method: 'get',
    args: ['/export/users', { responseType: 'blob' }],
  },
  {
    name: 'billsApi.exportFile',
    resource: billsApi,
    invoke: (resource) => resource.exportFile(),
    method: 'get',
    args: ['/admin/export/bills', { responseType: 'blob' }],
  },
  {
    name: 'apartmentsApi.exportFile',
    resource: apartmentsApi,
    invoke: (resource) => resource.exportFile(),
    method: 'get',
    args: ['/export/apartments', { responseType: 'blob' }],
  },
];

describe('adminApi transport', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    api.get.mockResolvedValue({ data: { ok: true } });
    api.post.mockResolvedValue({ data: { ok: true } });
    api.put.mockResolvedValue({ data: { ok: true } });
    api.delete.mockResolvedValue({ data: { ok: true } });
  });

  describe.each(listCases)('$name', ({ resource, basePath, filterPath }) => {
    it('uses the base path when there are no filters', async () => {
      await resource.list();

      expect(api.get).toHaveBeenCalledWith(basePath, undefined);
    });

    it('treats an empty filters object as no filters', async () => {
      await resource.list({});

      expect(api.get).toHaveBeenCalledWith(basePath, undefined);
    });

    it('uses the filter path with the filters as params', async () => {
      const filters = { keyword: 'an', status: 'ACTIVE' };

      await resource.list(filters);

      expect(api.get).toHaveBeenCalledWith(filterPath, { params: filters });
    });

    it('unwraps a { data: [...] } envelope', async () => {
      api.get.mockResolvedValue({ data: { data: [{ id: 1 }] } });

      await expect(resource.list()).resolves.toEqual([{ id: 1 }]);
    });

    it('passes a bare array through', async () => {
      api.get.mockResolvedValue({ data: [{ id: 1 }] });

      await expect(resource.list()).resolves.toEqual([{ id: 1 }]);
    });
  });

  it.each(operationCases)(
    '$name calls $method and returns response.data',
    async ({ resource, invoke, method, args, response, expected }) => {
      const resolvedValue = response ?? { data: { ok: true } };
      api[method].mockResolvedValue(resolvedValue);

      await expect(invoke(resource)).resolves.toEqual(
        expected ?? resolvedValue.data,
      );

      expect(api[method]).toHaveBeenCalledTimes(1);
      expect(api[method]).toHaveBeenCalledWith(...args);
    },
  );
});
