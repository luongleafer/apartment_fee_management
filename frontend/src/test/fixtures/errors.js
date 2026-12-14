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

export const conflictObligationIdError = {
  code: 'CONFLICT_OBLIGATION_ID',
  message: 'Mã công nợ mâu thuẫn với mã đợt thu và mã loại phí',
  errors: [],
  timestamp,
};

export const periodPublishedError = {
  code: 'PERIOD_PUBLISHED',
  message: 'Không thể phát hành đợt thu đã phát hành hoặc đã đóng',
  errors: [],
  timestamp,
};

export const cannotPublishError = {
  code: 'CANNOT_PUBLISH',
  message: 'Không thể phát hành đợt thu sau hạn nộp phí',
  errors: [],
  timestamp,
};

export const unpublishedPeriodError = {
  code: 'UNPUBLISHED_PERIOD',
  message: 'Không thể đóng đợt thu chưa phát hành',
  errors: [],
  timestamp,
};

export const periodClosedError = {
  code: 'PERIOD_CLOSED',
  message: 'Đợt thu đã được đóng',
  errors: [],
  timestamp,
};

export const invalidAmountError = {
  code: 'INVALID_AMOUNT',
  message: 'Không thể nhập khoản phí âm',
  errors: [],
  timestamp,
};

export const alreadyPublishedPeriodError = {
  code: 'ALREADY_PUBLISHED_PERIOD',
  message: 'Không thể nhập khoản phí cho đợt thu đã phát hành',
  errors: [],
  timestamp,
};

export const feeTypeExistsError = {
  code: 'FEE_TYPE_EXISTS',
  message: 'Tên loại phí đã tồn tại',
  errors: [],
  timestamp,
};

export const usedFeeTypeError = {
  code: 'USED_FEE_TYPE',
  message: 'Không thể thay đổi cách tính phí cho loại phí đã được sử dụng',
  errors: [],
  timestamp,
};

export const unmodifiableFieldError = {
  code: 'UNMODIFIABLE_FIELD',
  message: 'Không thể chỉnh sửa thuộc tính đợt thu',
  errors: [],
  timestamp,
};

export const inactiveFeeTypeError = {
  code: 'INACTIVE_FEE_TYPE',
  message: 'Không thể thêm loại phí với mã {id} do đã ngừng thu',
  errors: [],
  timestamp,
};

export const invalidDueDateError = {
  code: 'INVALID_DUE_DATE',
  message: 'Hạn nộp phí phải ở sau hoặc trùng với ngày kết thúc đợt thu',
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
