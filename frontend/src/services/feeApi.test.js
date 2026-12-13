import api from 'services/apiConfig';
import { fee } from 'test/fixtures';
import {
  createFeeType, deactivateFeeType, listFeeTypes, toFeeTypeBody, toPeriodBody, updateFeeType,
} from './feeApi';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), put: jest.fn() },
}));

describe('feeApi', () => {
  beforeEach(() => jest.clearAllMocks());

  it('listFeeTypes sends page params and normalizes', async () => {
    api.get.mockResolvedValue({ data: fee.feeTypePage });
    await expect(listFeeTypes({ keyword: ' phí ', category: 'MANDATORY', active: true, page: 1, size: 20, extra: 'x' })).resolves.toEqual(fee.feeTypePage);
    expect(api.get).toHaveBeenCalledWith('/fee-types', { params: { page: 1, size: 20, keyword: 'phí', category: 'MANDATORY', active: true } });
  });

  it('createFeeType whitelists and coerces unitPrice to integer', async () => {
    api.post.mockResolvedValue({ data: fee.feeType });
    await createFeeType({ name: 'Phí quản lý', category: 'MANDATORY', calcMethod: 'PER_M2', unitPrice: '7000', active: true, id: 9, stray: 1 });
    expect(api.post).toHaveBeenCalledWith('/fee-types', { name: 'Phí quản lý', category: 'MANDATORY', calcMethod: 'PER_M2', unitPrice: 7000, active: true });
  });

  it('updateFeeType whitelists', async () => {
    api.put.mockResolvedValue({ data: fee.feeType });
    await updateFeeType(4, { ...fee.feeType, stray: 'drop' });
    expect(api.put).toHaveBeenCalledWith('/fee-types/4', expect.not.objectContaining({ stray: expect.anything() }));
  });

  it('deactivateFeeType sends active:false via update', async () => {
    api.put.mockResolvedValue({ data: { ...fee.feeType, active: false } });
    await deactivateFeeType(4, fee.feeType);
    expect(api.put.mock.calls[0][1].active).toBe(false);
  });

  it('toFeeTypeBody drops stray fields and nulls non-int price', () => {
    expect(toFeeTypeBody({ name: 'x', unitPrice: 1.5, stray: 2 })).toEqual({ name: 'x', category: undefined, calcMethod: undefined, unitPrice: null, active: undefined });
  });

  it('toPeriodBody: empty override -> null, items whitelisted', () => {
    const body = toPeriodBody({
      name: 'T12', type: 'MONTHLY', startDate: '2026-12-01', endDate: '2026-12-31', dueDate: '2026-12-31',
      periodFees: [{ feeTypeId: '4', unitPriceOverride: '', stray: 1 }, { feeTypeId: 5, unitPriceOverride: '9000' }],
      strayTop: true,
    });
    expect(body.periodFees).toEqual([
      { feeTypeId: 4, unitPriceOverride: null },
      { feeTypeId: 5, unitPriceOverride: 9000 },
    ]);
    expect(body).not.toHaveProperty('strayTop');
  });
});
