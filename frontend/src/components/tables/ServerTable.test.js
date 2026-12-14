import { axiosError } from 'test/fixtures/errors';
import { toFormError } from './ServerTable';

describe('toFormError', () => {
  it('keeps legacy behaviour without a predicate (message null when fields exist)', () => {
    const result = toFormError(axiosError(400, {
      code: 'VALIDATION_ERROR',
      message: 'Dữ liệu không hợp lệ',
      errors: [{ field: 'head.idNumber', message: 'CCCD phải gồm đúng 12 chữ số' }],
    }));
    expect(result.fieldErrors).toEqual({ 'head.idNumber': 'CCCD phải gồm đúng 12 chữ số' });
    expect(result.message).toBeNull();
  });

  it('surfaces the summary when an errors[] entry is unmapped', () => {
    const result = toFormError(axiosError(400, {
      code: 'VALIDATION_ERROR',
      message: 'Dữ liệu không hợp lệ',
      errors: [
        { field: 'head.idNumber', message: 'CCCD phải gồm đúng 12 chữ số' },
        { field: 'something.unknown', message: 'Lỗi không rõ' },
      ],
    }), (field) => field === 'head.idNumber');
    expect(result.message).toBe('Dữ liệu không hợp lệ');
  });

  it('suppresses the summary when every entry is mapped', () => {
    const result = toFormError(axiosError(400, {
      code: 'VALIDATION_ERROR',
      message: 'Dữ liệu không hợp lệ',
      errors: [{ field: 'head.idNumber', message: 'CCCD phải gồm đúng 12 chữ số' }],
    }), () => true);
    expect(result.message).toBeNull();
  });
});
