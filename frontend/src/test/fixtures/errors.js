// Error fixtures for the shared `{ code, message, errors[] }` contract in
// docs/knowledge-base/04-api-conventions.md.

const timestamp = '2026-12-08T09:30:00';

export const validationError = {
  code: 'VALIDATION_ERROR',
  message: 'Dữ liệu không hợp lệ',
  errors: [
    { field: 'phone', message: 'Số điện thoại phải đủ 10 chữ số' },
    { field: 'email', message: 'Email không hợp lệ' },
  ],
  timestamp,
};

export const badCredentialsError = {
  code: 'BAD_CREDENTIALS',
  message: 'Sai tên đăng nhập hoặc mật khẩu',
  errors: [],
  timestamp,
};

export const accountLockedError = {
  code: 'ACCOUNT_LOCKED',
  message: 'Tài khoản đã bị khóa',
  errors: [],
  timestamp,
};

export const unauthorizedError = {
  code: 'UNAUTHORIZED',
  message: 'Chưa đăng nhập hoặc phiên đã hết hạn',
  errors: [],
  timestamp,
};

export const forbiddenError = {
  code: 'FORBIDDEN',
  message: 'Bạn không có quyền thực hiện thao tác này',
  errors: [],
  timestamp,
};

export const passwordChangeRequiredError = {
  code: 'PASSWORD_CHANGE_REQUIRED',
  message: 'Bạn phải đổi mật khẩu trước khi dùng chức năng khác',
  errors: [],
  timestamp,
};

export const wrongCurrentPasswordError = {
  code: 'WRONG_CURRENT_PASSWORD',
  message: 'Mật khẩu hiện tại không đúng',
  errors: [],
  timestamp,
};

export const passwordUnchangedError = {
  code: 'PASSWORD_UNCHANGED',
  message: 'Mật khẩu mới phải khác mật khẩu hiện tại',
  errors: [],
  timestamp,
};

export const selfModificationError = {
  code: 'SELF_MODIFICATION_NOT_ALLOWED',
  message: 'Không thể tự khóa hoặc tự hạ quyền',
  errors: [],
  timestamp,
};

export const lastAdminError = {
  code: 'LAST_ADMIN',
  message: 'Hệ thống phải còn ít nhất một ADMIN đang hoạt động',
  errors: [],
  timestamp,
};

export const overpaymentError = {
  code: 'OVERPAYMENT',
  message: 'Số tiền nộp vượt quá số còn nợ',
  errors: [],
  timestamp,
};

export const periodAlreadyPublishedError = {
  code: 'PERIOD_ALREADY_PUBLISHED',
  message: 'Đợt thu đã được phát hành',
  errors: [],
  timestamp,
};

export const invalidPrimaryOwnerError = {
  code: 'INVALID_PRIMARY_OWNER',
  message: 'Căn hộ phải có đúng một người đại diện sở hữu',
  errors: [],
  timestamp,
};

export const ownerEndedError = {
  code: 'OWNER_ENDED',
  message: 'Chủ sở hữu này đã kết thúc sở hữu, không thể sửa',
  errors: [],
  timestamp,
};

export const invalidDateRangeError = {
  code: 'INVALID_DATE_RANGE',
  message: 'Ngày kết thúc sở hữu phải sau hoặc bằng ngày bắt đầu',
  errors: [],
  timestamp,
};

/** Build an axios-shaped rejection for parser tests and query mocks. */
export function axiosError(status, data) {
  return {
    isAxiosError: true,
    message: `Request failed with status code ${status}`,
    response: { status, data },
  };
}
