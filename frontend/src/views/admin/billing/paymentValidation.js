// Pure single-payment validation. No React, no I/O.
// Money is integer VND; amount must be a positive integer.

export function remainingForObligation(obligation) {
  if (!obligation) return 0;
  const due = Number(obligation.amountDue) || 0;
  const paid = Number(obligation.amountPaid) || 0;
  const remaining = due - paid;
  return Number.isInteger(remaining) && remaining > 0 ? remaining : 0;
}

const toPositiveInt = (value) => {
  if (value === null || value === undefined || value === '') return null;
  const n = Number(value);
  return Number.isInteger(n) && n > 0 ? n : null;
};

/**
 * Validate a single flat payment {apartmentId, periodId, feeTypeId,
 * obligationId?, payerName?, method, note?, amount}.
 * Returns [{field, code, message}]. obligationId is optional (voluntary
 * contributions omit it); when present and obligationsById is provided,
 * unknown/overpayment checks run client-side (server remains authoritative).
 */
export function validateSinglePayment(payment = {}, obligationsById = {}) {
  const errors = [];
  if (!toPositiveInt(payment.apartmentId)) {
    errors.push({ field: 'apartmentId', code: 'REQUIRED', message: 'Mã căn hộ là bắt buộc.' });
  }
  if (!toPositiveInt(payment.periodId)) {
    errors.push({ field: 'periodId', code: 'REQUIRED', message: 'Mã đợt thu là bắt buộc.' });
  }
  if (!toPositiveInt(payment.feeTypeId)) {
    errors.push({ field: 'feeTypeId', code: 'REQUIRED', message: 'Mã loại phí là bắt buộc.' });
  }
  if (payment.method !== 'CASH' && payment.method !== 'TRANSFER') {
    errors.push({ field: 'method', code: 'REQUIRED', message: 'Phương thức là bắt buộc.' });
  }
  const amount = payment.amount === '' || payment.amount === null || payment.amount === undefined
    ? NaN
    : Number(payment.amount);
  if (!Number.isInteger(amount)) {
    errors.push({ field: 'amount', code: 'INVALID_PAYMENT_AMOUNT', message: 'Số tiền phải là số nguyên VND.' });
  } else if (amount <= 0) {
    errors.push({ field: 'amount', code: 'INVALID_PAYMENT_AMOUNT', message: 'Số tiền phải lớn hơn 0.' });
  }
  const obligationId = toPositiveInt(payment.obligationId);
  if (payment.obligationId !== undefined && payment.obligationId !== null && payment.obligationId !== '' && !obligationId) {
    errors.push({ field: 'obligationId', code: 'REQUIRED', message: 'Mã khoản phải nộp không hợp lệ.' });
  } else if (obligationId && Object.keys(obligationsById).length > 0) {
    const obligation = obligationsById[obligationId];
    if (!obligation) {
      errors.push({ field: 'obligationId', code: 'UNKNOWN_OBLIGATION', message: `Khoản phải nộp ${obligationId} không tồn tại.` });
    } else if (Number.isInteger(amount) && amount > remainingForObligation(obligation)) {
      errors.push({
        field: 'amount',
        obligationId,
        code: 'OVERPAYMENT',
        message: `Nộp thừa: số tiền vượt quá số còn phải nộp (${remainingForObligation(obligation)} VND) cho khoản phải nộp ${obligationId}.`,
      });
    }
  }
  return errors;
}

export function validatePaymentForm(payment = {}) {
  const errors = validateSinglePayment(payment);
  return errors.length > 0 ? errors[0].message : null;
}
