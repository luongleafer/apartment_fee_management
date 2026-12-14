import api from 'services/apiConfig';
import { fee } from 'test/fixtures';
import {
  createFeeType,
  createPeriod,
  deactivateFeeType,
  getPeriodFees,
  listFeeTypes,
  listPeriods,
  toFeeTypeBody,
  toPeriodBody,
  toPeriodFeesBody,
  updateFeeType,
  updatePeriod,
  updatePeriodFees,
} from './feeApi';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), patch: jest.fn() },
}));

describe('feeApi', () => {
  beforeEach(() => jest.clearAllMocks());

  it('lists fee types with the documented filters and server pagination', async () => {
    api.get.mockResolvedValue({ data: fee.feeTypePage });
    await expect(listFeeTypes({
      name: ' phí ',
      calcMethod: 'PER_M2',
      active: true,
      page: 1,
      size: 20,
      sort: 'name,asc',
      extra: 'ignored',
    })).resolves.toEqual(fee.feeTypePage);
    expect(api.get).toHaveBeenCalledWith('/fee-types', {
      params: {
        page: 1,
        size: 20,
        sort: 'name,asc',
        name: 'phí',
        calcMethod: 'PER_M2',
        active: true,
      },
    });
  });

  it('POSTs only documented fee-type fields', async () => {
    api.post.mockResolvedValue({ data: fee.feeType });
    await createFeeType({
      name: ' Phí quản lý ',
      calcMethod: 'PER_M2',
      unitPrice: '7000',
      isActive: false,
      id: 9,
      category: 'MANDATORY',
    });
    expect(api.post).toHaveBeenCalledWith('/fee-types', {
      name: 'Phí quản lý',
      calcMethod: 'PER_M2',
      unitPrice: 7000,
    });
  });

  it('PATCHes fee types and deactivates using isActive=false', async () => {
    api.patch.mockResolvedValue({ data: { ...fee.feeType, isActive: false } });
    await updateFeeType(4, { name: ' Phí quản lý ', stray: true });
    expect(api.patch).toHaveBeenCalledWith('/fee-types/4', { name: 'Phí quản lý' });
    await deactivateFeeType(4);
    expect(api.patch).toHaveBeenLastCalledWith('/fee-types/4', { isActive: false });
  });

  it('uses exact period fields and PATCH methods', async () => {
    api.post.mockResolvedValue({ data: fee.period });
    api.patch.mockResolvedValue({ data: fee.period });
    const body = {
      name: fee.period.name,
      type: fee.period.type,
      startDate: fee.period.startDate,
      endDate: fee.period.endDate,
      paymentDueDate: fee.period.paymentDueDate,
      dueDate: 'ignored',
      periodFees: [],
    };
    expect(toPeriodBody(body)).toEqual({
      name: fee.period.name,
      type: fee.period.type,
      startDate: fee.period.startDate,
      endDate: fee.period.endDate,
      paymentDueDate: fee.period.paymentDueDate,
    });
    await createPeriod(body);
    await updatePeriod(7, { name: 'Đợt mới', status: 'OPEN' });
    expect(api.post).toHaveBeenCalledWith('/periods', {
      name: fee.period.name,
      type: fee.period.type,
      startDate: fee.period.startDate,
      endDate: fee.period.endDate,
      paymentDueDate: fee.period.paymentDueDate,
    });
    expect(api.patch).toHaveBeenCalledWith('/periods/7', { name: 'Đợt mới' });
  });

  it('reads period fee array and PATCHes ordered fee actions', async () => {
    api.get.mockResolvedValue({ data: [{ ...fee.feeType, unitPrice: 8000 }] });
    api.patch.mockResolvedValue({ data: [] });
    await expect(getPeriodFees(7)).resolves.toEqual([{ ...fee.feeType, unitPrice: 8000 }]);
    await updatePeriodFees(7, [
      { feeTypeId: 4, overrideUnitPrice: '8000', action: 'update', stray: true },
      { feeTypeId: 5, action: 'delete', overrideUnitPrice: 1 },
    ]);
    expect(api.get).toHaveBeenCalledWith('/periods/7/fees');
    expect(api.patch).toHaveBeenCalledWith('/periods/7/fees', {
      fees: [
        { feeTypeId: 4, overrideUnitPrice: 8000, action: 'update' },
        { feeTypeId: 5, action: 'delete' },
      ],
    });
    expect(toPeriodFeesBody([{ feeTypeId: 4, overrideUnitPrice: '', action: 'update' }])).toEqual({
      fees: [{ feeTypeId: 4, action: 'update' }],
    });
  });

  it('lists periods with only documented type/status filters', async () => {
    api.get.mockResolvedValue({ data: fee.periodPage });
    await listPeriods({ type: 'MONTHLY', status: 'DRAFT', page: 0, size: 20, keyword: 'x' });
    expect(api.get).toHaveBeenCalledWith('/periods', {
      params: { page: 0, size: 20, type: 'MONTHLY', status: 'DRAFT' },
    });
  });
});
