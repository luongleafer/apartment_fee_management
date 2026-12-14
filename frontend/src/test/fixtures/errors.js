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
  message: 'Không được nộp quá số tiền cần nộp của công nợ',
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

// Cancel context: same PERIOD_CLOSED code, different NEW message (409).
export const periodClosedCancelError = {
  code: 'PERIOD_CLOSED',
  message: 'Không thể hủy khoản nộp trong đợt thu đã chốt',
  errors: [],
  timestamp,
};

export const emptyPeriodError = {
  code: 'EMPTY_PERIOD',
  message: 'Đợt thu phí chưa được thêm loại phí nào.',
  errors: [],
  timestamp,
};

export const periodNotOpenError = {
  code: 'PERIOD_NOT_OPEN',
  message: 'Không thể nộp khoản tiền cho đợt thu chưa phát hành hoặc đã đóng.',
  errors: [],
  timestamp,
};

export const conflictPaymentError = {
  code: 'CONFLICT_PAYMENT',
  message: 'Xung đột dữ liệu khoản nộp',
  errors: [],
  timestamp,
};

export const paymentCancelledError = {
  code: 'PAYMENT_CANCELLED',
  message: 'Không thể hủy khoản nộp đã bị hủy',
  errors: [],
  timestamp,
};

export const conflictPeriodFeeError = {
  code: 'CONFLICT_PERIOD_FEE',
  message: 'Không tìm thấy loại phí tương ứng với đợt thu.',
  errors: [],
  timestamp,
};

export const invalidCalcMethodError = {
  code: 'INVALID_CALC_METHOD',
  message: 'Loại phí này không áp dụng hình thức nhập hóa đơn bên ngoài.',
  errors: [],
  timestamp,
};

export const householdMovedOutError = {
  code: 'HOUSEHOLD_MOVED_OUT',
  message: 'Không thể nhập khoản phí cho hộ dân không còn sinh sống / đã chuyển đi',
  errors: [],
  timestamp,
};

export const householdEndedError = {
  code: 'HOUSEHOLD_ENDED',
  message: 'Hộ đã chuyển đi, không thể thay đổi',
  errors: [],
  timestamp,
};

export const residentInactiveError = {
  code: 'RESIDENT_INACTIVE',
  message: 'Nhân khẩu không còn ở BlueMoon, không thể thay đổi',
  errors: [],
  timestamp,
};

export const newHeadRequiredError = {
  code: 'NEW_HEAD_REQUIRED',
  message: 'Hộ còn nhân khẩu, hãy chọn chủ hộ mới',
  errors: [],
  timestamp,
};

export const invalidRelationsError = {
  code: 'INVALID_RELATIONS',
  message: 'Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ',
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

// Publish context (NEW_billing publish table): distinct message.
export const inactiveFeeTypePublishError = {
  code: 'INACTIVE_FEE_TYPE',
  message: 'Đợt thu phí chứa loại phí không hợp lệ.',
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
