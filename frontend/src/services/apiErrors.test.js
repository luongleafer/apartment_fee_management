import {
  API_ERROR_CODES,
  getApiErrorMessage,
  getFieldErrors,
  isApiErrorCode,
  parseApiError,
} from './apiErrors';
import {
  accountLockedError,
  badCredentialsError,
  cannotPublishError,
  conflictPaymentError,
  conflictPeriodFeeError,
  emptyPeriodError,
  feeTypeExistsError,
  householdEndedError,
  householdMovedOutError,
  inactiveFeeTypeError,
  inactiveFeeTypePublishError,
  invalidCalcMethodError,
  invalidDueDateError,
  invalidRelationsError,
  newHeadRequiredError,
  overpaymentError,
  passwordChangeRequiredError,
  paymentCancelledError,
  periodClosedCancelError,
  periodClosedError,
  periodNotOpenError,
  periodPublishedError,
  residentInactiveError,
  unpublishedPeriodError,
  unmodifiableFieldError,
  usedFeeTypeError,
  validationError,
  axiosError,
} from '../test/fixtures/errors';

describe('parseApiError', () => {
  it('parses the target { code, message, errors[] } contract', () => {
    const parsed = parseApiError(axiosError(400, validationError));

    expect(parsed.status).toBe(400);
    expect(parsed.code).toBe(API_ERROR_CODES.VALIDATION_ERROR);
    expect(parsed.message).toBe('Dữ liệu không hợp lệ');
    expect(parsed.errors).toEqual([
      { field: 'phone', message: 'Số điện thoại phải đủ 10 chữ số' },
      { field: 'email', message: 'Email không hợp lệ' },
    ]);
    expect(parsed.fieldErrors).toEqual({
      phone: 'Số điện thoại phải đủ 10 chữ số',
      email: 'Email không hợp lệ',
    });
  });

  it('parses the password-lifecycle codes', () => {
    const locked = parseApiError(axiosError(401, accountLockedError));
    expect(locked.status).toBe(401);
    expect(locked.code).toBe(API_ERROR_CODES.ACCOUNT_LOCKED);
    expect(locked.message).toBe('Tài khoản đã bị khóa');

    const forced = parseApiError(axiosError(403, passwordChangeRequiredError));
    expect(forced.status).toBe(403);
    expect(forced.code).toBe(API_ERROR_CODES.PASSWORD_CHANGE_REQUIRED);
    expect(
      isApiErrorCode(
        axiosError(403, passwordChangeRequiredError),
        API_ERROR_CODES.PASSWORD_CHANGE_REQUIRED,
      ),
    ).toBe(true);
    expect(
      isApiErrorCode(
        axiosError(403, passwordChangeRequiredError),
        API_ERROR_CODES.BAD_CREDENTIALS,
      ),
    ).toBe(false);
  });

  it('keeps login error codes available for branching', () => {
    const parsed = parseApiError(axiosError(401, badCredentialsError));

    expect(parsed.status).toBe(401);
    expect(parsed.code).toBe(API_ERROR_CODES.BAD_CREDENTIALS);
    expect(
      isApiErrorCode(axiosError(401, badCredentialsError), 'BAD_CREDENTIALS'),
    ).toBe(true);
    expect(getApiErrorMessage(axiosError(401, badCredentialsError))).toBe(
      'Sai tên đăng nhập hoặc mật khẩu',
    );
  });

  it.each([
    [409, periodPublishedError],
    [422, cannotPublishError],
    [409, unpublishedPeriodError],
    [409, periodClosedError],
    [409, periodClosedCancelError],
    [422, emptyPeriodError],
    [409, periodNotOpenError],
    [409, conflictPaymentError],
    [409, paymentCancelledError],
    [409, conflictPeriodFeeError],
    [422, invalidCalcMethodError],
    [422, householdMovedOutError],
    [422, householdEndedError],
    [422, residentInactiveError],
    [422, newHeadRequiredError],
    [422, invalidRelationsError],
    [422, overpaymentError],
    [409, feeTypeExistsError],
    [422, usedFeeTypeError],
    [422, unmodifiableFieldError],
    [422, inactiveFeeTypeError],
    [422, inactiveFeeTypePublishError],
    [422, invalidDueDateError],
  ])('recognizes billing/fee/residence code %s', (status, fixture) => {
    const error = axiosError(status, fixture);
    const parsed = parseApiError(error);

    expect(parsed.status).toBe(status);
    expect(parsed.code).toBe(fixture.code);
    expect(isApiErrorCode(error, fixture.code)).toBe(true);
    expect(parsed.message).toBe(fixture.message);
  });

  it('accepts a plain string payload from the legacy backend', () => {
    const parsed = parseApiError(axiosError(500, 'Server is busy'));

    expect(parsed.message).toBe('Server is busy');
    expect(parsed.code).toBeNull();
  });

  it('joins a legacy array payload into one message', () => {
    const parsed = parseApiError(
      axiosError(400, ['Sai số điện thoại', ' Sai email ']),
    );

    expect(parsed.message).toBe('Sai số điện thoại | Sai email');
    expect(parsed.errors).toEqual([
      { field: null, message: 'Sai số điện thoại' },
      { field: null, message: 'Sai email' },
    ]);
    expect(parsed.fieldErrors).toEqual({});
  });

  it('reads the Spring error field when message is missing', () => {
    const parsed = parseApiError(
      axiosError(400, { error: 'Bad Request', path: '/apartments' }),
    );

    expect(parsed.message).toBe('Bad Request');
    expect(parsed.code).toBeNull();
    expect(parsed.errors).toEqual([]);
  });

  it('flattens legacy field -> message objects without leaking code/message', () => {
    const parsed = parseApiError(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Dữ liệu không hợp lệ',
        phone: 'Số điện thoại phải đủ 10 chữ số',
      }),
    );

    expect(parsed.message).toBe('Dữ liệu không hợp lệ');
    expect(parsed.message).not.toContain('VALIDATION_ERROR');
  });

  it('flattens legacy field maps when no message is present', () => {
    const parsed = parseApiError(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        timestamp: '2026-12-08T09:30:00',
        phone: 'Số điện thoại phải đủ 10 chữ số',
        email: ['Email không hợp lệ', 'Email đã tồn tại'],
        attempts: 3,
      }),
    );

    expect(parsed.message).toBe(
      'Số điện thoại phải đủ 10 chữ số | Email không hợp lệ | Email đã tồn tại',
    );
    expect(parsed.code).toBe(API_ERROR_CODES.VALIDATION_ERROR);
  });

  it('normalizes string and malformed entries inside errors[]', () => {
    const parsed = parseApiError(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        errors: [
          'A',
          null,
          42,
          { field: 'phone', message: 'B' },
          { message: '  C  ' },
          { field: 'email' },
        ],
      }),
    );

    expect(parsed.errors).toEqual([
      { field: null, message: 'A' },
      { field: 'phone', message: 'B' },
      { field: null, message: 'C' },
    ]);
    expect(parsed.message).toBe('A | B | C');
  });

  it('keeps the first message when a field is reported twice', () => {
    const parsed = parseApiError(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Dữ liệu không hợp lệ',
        errors: [
          { field: 'phone', message: 'first' },
          { field: 'phone', message: 'second' },
        ],
      }),
    );

    expect(parsed.errors).toHaveLength(2);
    expect(parsed.fieldErrors).toEqual({ phone: 'first' });
  });

  it('returns a friendly message for network failures', () => {
    const parsed = parseApiError({
      code: 'ERR_NETWORK',
      message: 'Network Error',
    });

    expect(parsed.status).toBeNull();
    expect(parsed.isNetworkError).toBe(true);
    expect(parsed.message).toBe(
      'Không thể kết nối đến máy chủ. Vui lòng thử lại sau.',
    );
  });

  it('falls back to error.message when the payload is empty', () => {
    expect(parseApiError({ message: 'boom' }).message).toBe('boom');
  });

  it('falls back to a generic message when nothing is usable', () => {
    expect(parseApiError(undefined)).toEqual({
      status: null,
      code: null,
      message: 'Đã xảy ra lỗi không mong muốn.',
      errors: [],
      fieldErrors: {},
      isNetworkError: false,
    });
    expect(parseApiError({}).message).toBe('Đã xảy ra lỗi không mong muốn.');
  });

  it('ignores a non-string code and a falsy code argument', () => {
    const invalidCode = parseApiError(axiosError(400, { code: 123 }));
    expect(invalidCode.code).toBeNull();
    expect(isApiErrorCode(axiosError(400, validationError), undefined)).toBe(
      false,
    );
  });

  it('exposes field errors separately for form mapping', () => {
    expect(getFieldErrors(axiosError(400, validationError))).toEqual({
      phone: 'Số điện thoại phải đủ 10 chữ số',
      email: 'Email không hợp lệ',
    });
    expect(getFieldErrors(undefined)).toEqual({});
  });
});
