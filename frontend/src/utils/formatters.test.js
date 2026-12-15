import {
  ENUM_LABELS,
  formatDate,
  formatDateTime,
  formatCount,
  formatEnumLabel,
  formatVnd,
  RESIDENCE_CHANGE_LABELS,
  toApiDate,
  toLocalIsoInstant,
} from './formatters';

describe('formatVnd', () => {
  it('formats integer VND with Vietnamese grouping and suffix', () => {
    expect(formatVnd(850000)).toBe('850.000 đ');
    expect(formatVnd(0)).toBe('0 đ');
    expect(formatVnd(598500)).toBe('598.500 đ');
  });

  it('returns an empty string for missing or non-integer values', () => {
    expect(formatVnd(null)).toBe('');
    expect(formatVnd(undefined)).toBe('');
    expect(formatVnd('')).toBe('');
    expect(formatVnd('850000')).toBe('850.000 đ');
    expect(formatVnd(850000.5)).toBe('');
    expect(formatVnd('not-a-number')).toBe('');
    expect(formatVnd(true)).toBe('');
    expect(formatVnd(NaN)).toBe('');
    expect(formatVnd(Infinity)).toBe('');
  });

  it('formats negative and padded amounts', () => {
    expect(formatVnd(-850000)).toBe('-850.000 đ');
    expect(formatVnd(' 850000 ')).toBe('850.000 đ');
    expect(formatVnd(1234567890)).toBe('1.234.567.890 đ');
  });
});

describe('formatCount', () => {
  it('formats integer counts with Vietnamese grouping, no suffix', () => {
    expect(formatCount(1200)).toBe('1.200');
    expect(formatCount(0)).toBe('0');
    expect(formatCount(null)).toBe('');
    expect(formatCount(1.5)).toBe('');
  });
});

describe('date formatters', () => {
  it('formats API dates without timezone drift', () => {
    expect(formatDate('2026-12-08')).toBe('08/12/2026');
    expect(formatDate('2026-02-30')).toBe('');
    expect(formatDate('2026-13-01')).toBe('');
    expect(formatDate('08/12/2026')).toBe('');
    expect(formatDate('')).toBe('');
    expect(formatDate(new Date(2026, 11, 8))).toBe('');
    expect(formatDate(20261208)).toBe('');
  });

  it('formats local ISO timestamps', () => {
    expect(formatDateTime('2026-12-08T09:30:00')).toBe('08/12/2026 09:30');
    expect(formatDateTime('2026-12-08T09:30')).toBe('08/12/2026 09:30');
    expect(formatDateTime('2026-12-08')).toBe('08/12/2026');
    expect(formatDateTime('2026-02-30T09:30')).toBe('');
    expect(formatDateTime('2026-12-08T24:00')).toBe('');
    expect(formatDateTime('not-a-date')).toBe('');
    expect(formatDateTime(new Date())).toBe('');
  });

  it('converts values to API dates and local ISO instants', () => {
    expect(toApiDate('2026-12-08')).toBe('2026-12-08');
    expect(toApiDate('2026-12-08T09:30:00')).toBe('2026-12-08');
    expect(toApiDate('2026-12-08T09:30:00Z')).toBe('2026-12-08');
    expect(toApiDate(new Date(2026, 11, 8, 9, 30, 5))).toBe('2026-12-08');
    expect(toApiDate('nope')).toBe('');
    expect(toApiDate('not-a-date-at-all')).toBe('');
    expect(toApiDate('2026-13-01')).toBe('');
    expect(toApiDate(new Date('nope'))).toBe('');
    expect(toApiDate(123)).toBe('');
    expect(toApiDate(undefined)).toBe('');

    expect(toLocalIsoInstant('2026-12-08')).toBe('2026-12-08T00:00:00');
    expect(toLocalIsoInstant('2026-12-08T09:30')).toBe(
      '2026-12-08T09:30:00',
    );
    expect(toLocalIsoInstant('2026-12-08T09:30:00')).toBe(
      '2026-12-08T09:30:00',
    );
    expect(toLocalIsoInstant(new Date(2026, 11, 8, 9, 30, 5))).toBe(
      '2026-12-08T09:30:05',
    );
    expect(toLocalIsoInstant('')).toBe('');
    expect(toLocalIsoInstant('nope')).toBe('');
  });
});

describe('formatEnumLabel', () => {
  it('maps documented enums to Vietnamese labels', () => {
    expect(formatEnumLabel('STAFF')).toBe('Nhân viên');
    expect(formatEnumLabel('UNPAID')).toBe('Chưa nộp');
    expect(formatEnumLabel('PASSWORD_CHANGE_REQUIRED', {})).toBe(
      'PASSWORD_CHANGE_REQUIRED',
    );
    expect(formatEnumLabel(null)).toBe('');
    expect(formatEnumLabel(undefined)).toBe('');
    expect(formatEnumLabel('')).toBe('');
    expect(ENUM_LABELS.PAID).toBe('Đã nộp');
  });

  it('keeps TRANSFER scoped: billing method in the flat map, household transfer in the residence-change map', () => {
    expect(ENUM_LABELS.TRANSFER).toBe('Chuyển khoản');
    expect(RESIDENCE_CHANGE_LABELS.TRANSFER).toBe('Chuyển hộ');
    expect(formatEnumLabel('TRANSFER')).toBe('Chuyển khoản');
    expect(formatEnumLabel('TRANSFER', RESIDENCE_CHANGE_LABELS)).toBe('Chuyển hộ');
    // All other residence-change labels still come from the flat map.
    expect(formatEnumLabel('HEAD_CHANGE', RESIDENCE_CHANGE_LABELS)).toBe('Đổi chủ hộ');
  });

  it('accepts a custom label map', () => {
    expect(formatEnumLabel('PAID', { PAID: 'Xong' })).toBe('Xong');
    expect(formatEnumLabel('UNKNOWN', { PAID: 'Xong' })).toBe('UNKNOWN');
  });
});
