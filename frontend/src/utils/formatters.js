// Display formatters for the API contract:
// - money is integer VND (`850000` -> `850.000 đ`)
// - dates are `yyyy-MM-dd`, timestamps local ISO-8601 (`yyyy-MM-ddTHH:mm:ss`)
// - enums stay uppercase in code and are labelled at render time.
//
// Formatting happens only at display time; never do float math on money.

const VND_FORMATTER = new Intl.NumberFormat('vi-VN', {
  maximumFractionDigits: 0,
});

const DATE_PATTERN = /^(\d{4})-(\d{2})-(\d{2})$/;
const DATE_TIME_PATTERN =
  /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?$/;

const pad = (value) => String(value).padStart(2, '0');

const isValidDate = (year, month, day) => {
  const date = new Date(year, month - 1, day);
  return (
    date.getFullYear() === year &&
    date.getMonth() === month - 1 &&
    date.getDate() === day
  );
};

const toDateParts = (value) => {
  if (typeof value !== 'string') return null;
  const match = DATE_PATTERN.exec(value);
  if (!match) return null;

  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  return isValidDate(year, month, day) ? { year, month, day } : null;
};

const toDateTimeParts = (value) => {
  if (typeof value !== 'string') return null;
  const match = DATE_TIME_PATTERN.exec(value);
  if (!match) return null;

  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  const hour = Number(match[4]);
  const minute = Number(match[5]);
  const second = Number(match[6] ?? 0);

  if (!isValidDate(year, month, day)) return null;
  if (hour > 23 || minute > 59 || second > 59) return null;

  return { year, month, day, hour, minute, second };
};

export const ENUM_LABELS = Object.freeze({
  // Roles
  ADMIN: 'Quản trị viên',
  ACCOUNTANT: 'Kế toán',
  STAFF: 'Nhân viên',
  // Account status
  ACTIVE: 'Đang hoạt động',
  LOCKED: 'Đã khóa',
  // Apartment
  VACANT: 'Trống',
  OCCUPIED: 'Đang ở',
  STANDARD: 'Tiêu chuẩn',
  PENTHOUSE: 'Penthouse',
  // Household / resident
  MALE: 'Nam',
  FEMALE: 'Nữ',
  MOVED_OUT: 'Đã chuyển đi',
  PERMANENT: 'Thường trú',
  TEMPORARY: 'Tạm trú',
  TEMPORARY_RESIDENT: 'Tạm trú',
  TEMPORARILY_ABSENT: 'Tạm vắng',
  DECEASED: 'Đã mất',
  // relationToHead (residence.md resident table)
  HEAD: 'Chủ hộ',
  SPOUSE: 'Vợ/Chồng',
  CHILD: 'Con',
  PARENT: 'Cha/Mẹ',
  SIBLING: 'Anh/chị/em',
  GRANDPARENT: 'Ông/Bà',
  GRANDCHILD: 'Cháu',
  CHILD_IN_LAW: 'Con dâu/rể',
  OTHER: 'Khác',
  // Residence changes
  MOVE_IN: 'Chuyển đến',
  MOVE_OUT: 'Chuyển đi',
  BIRTH: 'Sinh',
  DEATH: 'Mất',
  HEAD_CHANGE: 'Đổi chủ hộ',
  // Fees and periods
  MANDATORY: 'Bắt buộc',
  VOLUNTARY: 'Tự nguyện',
  PER_M2: 'Theo m²',
  FIXED: 'Cố định',
  PER_VEHICLE: 'Theo phương tiện',
  IMPORTED: 'Nhập từ hóa đơn',
  MONTHLY: 'Hàng tháng',
  CAMPAIGN: 'Chiến dịch',
  DRAFT: 'Nháp',
  OPEN: 'Đang mở',
  CLOSED: 'Đã đóng',
  // Billing
  UNPAID: 'Chưa nộp',
  PARTIAL: 'Nộp một phần',
  PAID: 'Đã nộp',
  CASH: 'Tiền mặt',
  TRANSFER: 'Chuyển khoản',
  VALID: 'Hợp lệ',
  CANCELLED: 'Đã hủy',
  HOUSEHOLD_HEAD: 'Chủ hộ',
  PRIMARY_OWNER: 'Chủ sở hữu đại diện',
  PENDING: 'Chờ xử lý',
  IN_PROGRESS: 'Đang thực hiện',
  OVERDUE: 'Quá hạn',
  FIXED_COST: 'Chi phí cố định',
  SERVICE_COST: 'Chi phí dịch vụ',
});

// Scoped label map for residence-change types: TRANSFER here means a
// household transfer ('Chuyển hộ'), unlike the billing payment method
// TRANSFER above. Format residence-change types with this map, e.g.
// formatEnumLabel(type, RESIDENCE_CHANGE_LABELS).
export const RESIDENCE_CHANGE_LABELS = Object.freeze({
  ...ENUM_LABELS,
  TRANSFER: 'Chuyển hộ',
});

// Resident lifecycle ACTIVE means "living in the building" ('Đang ở' per
// residence.md ResidenceLabels), unlike account ACTIVE ('Đang hoạt động').
export const RESIDENT_LABELS = Object.freeze({
  ...ENUM_LABELS,
  ACTIVE: 'Đang ở',
});

/**
 * Format integer VND. Returns `''` for missing or non-integer values so a
 * malformed payload never renders as a rounded amount.
 */
/** Integer count with vi-VN grouping (`1200` -> `1.200`); '' when invalid. */
export function formatCount(value) {
  if (value === null || value === undefined || value === '') return '';
  const number =
    typeof value === 'string' && value.trim() !== '' ? Number(value) : value;
  if (typeof number !== 'number' || !Number.isInteger(number)) return '';
  return VND_FORMATTER.format(number);
}

export function formatVnd(amount) {
  if (amount === null || amount === undefined || amount === '') return '';

  const value =
    typeof amount === 'string' && amount.trim() !== ''
      ? Number(amount)
      : amount;

  if (typeof value !== 'number' || !Number.isFinite(value)) return '';
  if (!Number.isInteger(value)) return '';

  return `${VND_FORMATTER.format(value)} đ`;
}

/** `2026-12-08` -> `08/12/2026` (returns `''` for invalid input). */
export function formatDate(value) {
  const parts = toDateParts(value);
  if (!parts) return '';
  return `${pad(parts.day)}/${pad(parts.month)}/${parts.year}`;
}

/** `2026-12-08T09:30:00` -> `08/12/2026 09:30`. */
export function formatDateTime(value) {
  const parts = toDateTimeParts(value);
  if (!parts) return formatDate(value);
  return `${pad(parts.day)}/${pad(parts.month)}/${parts.year} ${pad(
    parts.hour,
  )}:${pad(parts.minute)}`;
}

/** Date (or `yyyy-MM-dd` string) -> API date `yyyy-MM-dd`. */
export function toApiDate(value) {
  if (typeof value === 'string') {
    if (toDateParts(value)) return value;
    if (value.length > 10) {
      const datePart = value.slice(0, 10);
      if (toDateParts(datePart)) return datePart;
    }
    return '';
  }

  if (value instanceof Date && !Number.isNaN(value.getTime())) {
    return `${value.getFullYear()}-${pad(value.getMonth() + 1)}-${pad(
      value.getDate(),
    )}`;
  }

  return '';
}

/** Date (or timestamp) -> local ISO instant `yyyy-MM-ddTHH:mm:ss`. */
export function toLocalIsoInstant(value) {
  if (typeof value === 'string') {
    const parts = toDateTimeParts(value);
    if (parts) {
      return `${parts.year}-${pad(parts.month)}-${pad(parts.day)}T${pad(
        parts.hour,
      )}:${pad(parts.minute)}:${pad(parts.second)}`;
    }
    if (toDateParts(value)) return `${value}T00:00:00`;
  }

  const date = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(date.getTime())) return '';

  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(
    date.getDate(),
  )}T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(
    date.getSeconds(),
  )}`;
}

/** Map an enum value to a label, falling back to the raw value. */
export function formatEnumLabel(value, labels = ENUM_LABELS) {
  if (value === null || value === undefined || value === '') return '';
  return labels[value] ?? value;
}
