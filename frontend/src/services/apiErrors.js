// Parser for the shared backend error contract documented in
// docs/knowledge-base/04-api-conventions.md:
//   { code, message, errors: [{ field, message }], timestamp }
//
// The parser also keeps accepting legacy Spring/axios payloads (plain strings,
// arrays, field -> message objects) so screens can migrate one at a time.

export const API_ERROR_CODES = Object.freeze({
  VALIDATION_ERROR: 'VALIDATION_ERROR',
  UNAUTHORIZED: 'UNAUTHORIZED',
  BAD_CREDENTIALS: 'BAD_CREDENTIALS',
  ACCOUNT_LOCKED: 'ACCOUNT_LOCKED',
  FORBIDDEN: 'FORBIDDEN',
  PASSWORD_CHANGE_REQUIRED: 'PASSWORD_CHANGE_REQUIRED',
  NOT_FOUND: 'NOT_FOUND',
  CONFLICT: 'CONFLICT',
  BUSINESS_RULE_VIOLATION: 'BUSINESS_RULE_VIOLATION',
  OVERPAYMENT: 'OVERPAYMENT',
  PERIOD_PUBLISHED: 'PERIOD_PUBLISHED',
  CANNOT_PUBLISH: 'CANNOT_PUBLISH',
  UNPUBLISHED_PERIOD: 'UNPUBLISHED_PERIOD',
  PERIOD_CLOSED: 'PERIOD_CLOSED',
  EMPTY_PERIOD: 'EMPTY_PERIOD',
  PERIOD_NOT_OPEN: 'PERIOD_NOT_OPEN',
  CONFLICT_PAYMENT: 'CONFLICT_PAYMENT',
  PAYMENT_CANCELLED: 'PAYMENT_CANCELLED',
  CONFLICT_PERIOD_FEE: 'CONFLICT_PERIOD_FEE',
  INVALID_CALC_METHOD: 'INVALID_CALC_METHOD',
  HOUSEHOLD_MOVED_OUT: 'HOUSEHOLD_MOVED_OUT',
  HOUSEHOLD_ENDED: 'HOUSEHOLD_ENDED',
  RESIDENT_INACTIVE: 'RESIDENT_INACTIVE',
  NEW_HEAD_REQUIRED: 'NEW_HEAD_REQUIRED',
  INVALID_RELATIONS: 'INVALID_RELATIONS',
  FEE_TYPE_EXISTS: 'FEE_TYPE_EXISTS',
  USED_FEE_TYPE: 'USED_FEE_TYPE',
  UNMODIFIABLE_FIELD: 'UNMODIFIABLE_FIELD',
  INACTIVE_FEE_TYPE: 'INACTIVE_FEE_TYPE',
  INVALID_DUE_DATE: 'INVALID_DUE_DATE',
  SELF_MODIFICATION_NOT_ALLOWED: 'SELF_MODIFICATION_NOT_ALLOWED',
  LAST_ADMIN: 'LAST_ADMIN',
  WRONG_CURRENT_PASSWORD: 'WRONG_CURRENT_PASSWORD',
  PASSWORD_UNCHANGED: 'PASSWORD_UNCHANGED',
  INVALID_PRIMARY_OWNER: 'INVALID_PRIMARY_OWNER',
  OWNER_ENDED: 'OWNER_ENDED',
  INVALID_DATE_RANGE: 'INVALID_DATE_RANGE',
  INTERNAL_ERROR: 'INTERNAL_ERROR',
});

const NETWORK_MESSAGE = 'Không thể kết nối đến máy chủ. Vui lòng thử lại sau.';
const FALLBACK_MESSAGE = 'Đã xảy ra lỗi không mong muốn.';

const isNonEmptyString = (value) =>
  typeof value === 'string' && value.trim().length > 0;

const toStatus = (error) => {
  const status = Number(error?.response?.status);
  return Number.isInteger(status) && status > 0 ? status : null;
};

// Only documented error fields are skipped; anything else is still flattened
// for the legacy payloads produced by the old backend.
const RESERVED_ERROR_KEYS = new Set([
  'code',
  'message',
  'errors',
  'timestamp',
  'path',
  'status',
]);

const normalizeErrors = (errors) => {
  if (!Array.isArray(errors)) return [];

  return errors
    .map((item) => {
      if (isNonEmptyString(item)) {
        return { field: null, message: item.trim() };
      }
      if (item && typeof item === 'object' && isNonEmptyString(item.message)) {
        return {
          field: isNonEmptyString(item.field) ? item.field : null,
          message: item.message.trim(),
        };
      }
      return null;
    })
    .filter(Boolean);
};

const collectLegacyMessages = (data) => {
  if (!data || typeof data !== 'object' || Array.isArray(data)) return [];

  return Object.entries(data).flatMap(([key, value]) => {
    if (RESERVED_ERROR_KEYS.has(key)) return [];
    if (isNonEmptyString(value)) return [value.trim()];
    if (Array.isArray(value)) {
      return value.filter(isNonEmptyString).map((item) => item.trim());
    }
    return [];
  });
};

const toFieldErrors = (errors) =>
  errors.reduce((map, { field, message }) => {
    if (field && !map[field]) map[field] = message;
    return map;
  }, {});

/**
 * Normalize any axios error into the target error contract.
 *
 * @returns {{
 *   status: number|null,
 *   code: string|null,
 *   message: string,
 *   errors: Array<{ field: string|null, message: string }>,
 *   fieldErrors: Record<string, string>,
 *   isNetworkError: boolean,
 * }}
 */
export function parseApiError(error) {
  const status = toStatus(error);
  const data = error?.response?.data;

  let code = null;
  let message = '';
  let errors = [];

  if (isNonEmptyString(data)) {
    message = data.trim();
  } else if (Array.isArray(data)) {
    const messages = data.filter(isNonEmptyString).map((item) => item.trim());
    message = messages.join(' | ');
    errors = normalizeErrors(data);
  } else if (data && typeof data === 'object') {
    code = isNonEmptyString(data.code) ? data.code.trim() : null;
    errors = normalizeErrors(data.errors);

    if (isNonEmptyString(data.message)) {
      message = data.message.trim();
    } else if (isNonEmptyString(data.error)) {
      message = data.error.trim();
    } else {
      message = collectLegacyMessages(data).join(' | ');
    }
  }

  const isNetworkError =
    error?.code === 'ERR_NETWORK' ||
    (typeof error?.message === 'string' &&
      error.message.includes('Network Error'));

  if (!message && isNetworkError) {
    message = NETWORK_MESSAGE;
  }

  if (!message && errors.length > 0) {
    message = errors.map((item) => item.message).join(' | ');
  }

  if (!message && isNonEmptyString(error?.message)) {
    message = error.message.trim();
  }

  return {
    status,
    code,
    message: message || FALLBACK_MESSAGE,
    errors,
    fieldErrors: toFieldErrors(errors),
    isNetworkError,
  };
}

/** Human-readable message for toasts and `FormErrors`. */
export function getApiErrorMessage(error) {
  return parseApiError(error).message;
}

/** Map of `errors[].field` -> message, ready for form field errors. */
export function getFieldErrors(error) {
  return parseApiError(error).fieldErrors;
}

/** Branch on the stable backend `code`, never on the message text. */
export function isApiErrorCode(error, code) {
  if (!code) return false;
  return parseApiError(error).code === code;
}
