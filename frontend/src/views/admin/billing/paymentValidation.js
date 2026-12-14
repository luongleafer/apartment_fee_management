// Pure payment-item validation (M4-08 boilerplate). No React, no I/O.
// Money is integer VND; amounts must be positive integers (no float math).

export function remainingForObligation(obligation) {
  if (!obligation) return 0;
  const due = Number(obligation.amountDue) || 0;
  const paid = Number(obligation.amountPaid) || 0;
  const remaining = due - paid;
  return Number.isInteger(remaining) && remaining > 0 ? remaining : 0;
}

// Non-integer ids (e.g. 'abc') become null so shape validation flags them
// as missing instead of a NaN id leaking into a request body.
const toId = (v) => {
  if (v === null || v === undefined || v === '') return null;
  const n = Number(v);
  return Number.isInteger(n) ? n : null;
};

/** Coerce items to integer VND; invalid amounts become NaN for validation to flag. */
export function normalizePaymentItems(items) {
  if (!Array.isArray(items)) return [];
  return items.map((item) => {
    const out = { ...item };
    const amt = item?.amount === '' || item?.amount === null || item?.amount === undefined
      ? NaN
      : Number(item.amount);
    out.amount = Number.isInteger(amt) ? amt : NaN;
    ['obligationId', 'periodId', 'feeTypeId'].forEach((k) => {
      if (item && item[k] !== undefined) out[k] = toId(item[k]);
    });
    return out;
  });
}

/**
 * Validate payment items. Returns [{index?, obligationId?, code?, message}].
 * Obligation items: obligationId (periodId/feeTypeId may co-exist per
 * billing.md:361-366 — when present they must correspond to the obligation
 * and its apartment; correspondence is enforced server-side with
 * 409 CONFLICT_PAYMENT (billing.md:385-392), so co-presence alone is not
 * invalid here). Voluntary items: periodId+feeTypeId, no obligationId, uncapped. Duplicate
 * obligationIds are summed and checked against remaining -> OVERPAYMENT.
 * Unknown-obligation cap: only when obligationsById is non-empty (a map was
 * actually provided) does an obligationId absent from it yield
 * UNKNOWN_OBLIGATION; with an empty/absent map no cap check runs (legacy
 * callers validating shape only keep working).
 */
export function validatePaymentItems(items, obligationsById = {}) {
  const errors = [];
  if (!Array.isArray(items) || items.length === 0) {
    return [{ code: 'EMPTY_ITEMS', message: 'Cần ít nhất một mục thanh toán.' }];
  }
  const normalized = normalizePaymentItems(items);
  const sums = new Map();

  normalized.forEach((item, index) => {
    if (!Number.isInteger(item.amount) || Number.isNaN(item.amount)) {
      errors.push({ index, code: 'INVALID_AMOUNT', message: `Mục ${index + 1}: số tiền phải là số nguyên VND.` });
    } else if (item.amount <= 0) {
      errors.push({ index, code: 'INVALID_AMOUNT', message: `Mục ${index + 1}: số tiền phải lớn hơn 0.` });
    }

    const hasObligation = item.obligationId !== null && item.obligationId !== undefined;
    const hasPeriod = item.periodId !== null && item.periodId !== undefined;
    const hasFeeType = item.feeTypeId !== null && item.feeTypeId !== undefined;

    if (hasObligation) {
      if (Object.keys(obligationsById).length > 0 && !(item.obligationId in obligationsById)) {
        errors.push({ index, obligationId: item.obligationId, code: 'UNKNOWN_OBLIGATION', message: `Mục ${index + 1}: khoản phải nộp ${item.obligationId} không tồn tại.` });
      }
      if (Number.isInteger(item.amount) && item.amount > 0) {
        sums.set(item.obligationId, (sums.get(item.obligationId) || 0) + item.amount);
      }
    } else if (hasPeriod || hasFeeType) {
      if (!hasPeriod || !hasFeeType) {
        errors.push({ index, code: 'INVALID_ITEM_SHAPE', message: `Mục ${index + 1}: mục tự nguyện cần cả mã đợt thu và mã loại phí.` });
      }
    } else {
      errors.push({ index, code: 'INVALID_ITEM_SHAPE', message: `Mục ${index + 1}: hãy nhập mã khoản phải nộp hoặc mã đợt thu + mã loại phí.` });
    }
  });

  sums.forEach((sum, obligationId) => {
    const obligation = obligationsById[obligationId];
    if (obligation) {
      const remaining = remainingForObligation(obligation);
      if (sum > remaining) {
        // Find first index for this obligation for message context.
        const index = normalized.findIndex((i) => i.obligationId === obligationId);
        errors.push({
          index,
          obligationId,
          code: 'OVERPAYMENT',
          message: `Nộp thừa: số tiền vượt quá số còn phải nộp (${remaining} VND) cho khoản phải nộp ${obligationId}.`,
        });
      }
    }
  });

  return errors;
}

/** Convenience wrapper: first error message or null. */
export function validatePaymentForm({ items, obligationsById } = {}) {
  const errors = validatePaymentItems(items, obligationsById);
  return errors.length > 0 ? errors[0].message : null;
}
