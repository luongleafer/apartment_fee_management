import { billing, errors, fee, identity, reporting, residence } from './fixtures';
import { API_ERROR_CODES, parseApiError } from '../services/apiErrors';
import { normalizePageResponse } from '../services/pagination';
import { ENUM_LABELS } from '../utils/formatters';

const { axiosError } = errors;

const FIXTURE_GROUPS = { identity, residence, fee, billing, reporting };

const PAGES = {
  'identity.accountPage': identity.accountPage,
  'residence.apartmentPage': residence.apartmentPage,
  'residence.householdPage': residence.householdPage,
  'residence.residentPage': residence.residentPage,
  'fee.feeTypePage': fee.feeTypePage,
  'fee.periodPage': fee.periodPage,
  'billing.obligationPage': billing.obligationPage,
};

const ERROR_FIXTURES = {
  validationError: errors.validationError,
  badCredentialsError: errors.badCredentialsError,
  accountLockedError: errors.accountLockedError,
  unauthorizedError: errors.unauthorizedError,
  forbiddenError: errors.forbiddenError,
  passwordChangeRequiredError: errors.passwordChangeRequiredError,
  wrongCurrentPasswordError: errors.wrongCurrentPasswordError,
  passwordUnchangedError: errors.passwordUnchangedError,
  selfModificationError: errors.selfModificationError,
  lastAdminError: errors.lastAdminError,
  overpaymentError: errors.overpaymentError,
  periodPublishedError: errors.periodPublishedError,
  cannotPublishError: errors.cannotPublishError,
  unpublishedPeriodError: errors.unpublishedPeriodError,
  periodClosedError: errors.periodClosedError,
  periodClosedCancelError: errors.periodClosedCancelError,
  emptyPeriodError: errors.emptyPeriodError,
  periodNotOpenError: errors.periodNotOpenError,
  conflictPaymentError: errors.conflictPaymentError,
  paymentCancelledError: errors.paymentCancelledError,
  conflictPeriodFeeError: errors.conflictPeriodFeeError,
  invalidCalcMethodError: errors.invalidCalcMethodError,
  householdMovedOutError: errors.householdMovedOutError,
  householdEndedError: errors.householdEndedError,
  residentInactiveError: errors.residentInactiveError,
  newHeadRequiredError: errors.newHeadRequiredError,
  invalidRelationsError: errors.invalidRelationsError,
  feeTypeExistsError: errors.feeTypeExistsError,
  usedFeeTypeError: errors.usedFeeTypeError,
  unmodifiableFieldError: errors.unmodifiableFieldError,
  inactiveFeeTypeError: errors.inactiveFeeTypeError,
  inactiveFeeTypePublishError: errors.inactiveFeeTypePublishError,
  invalidDueDateError: errors.invalidDueDateError,
  invalidPrimaryOwnerError: errors.invalidPrimaryOwnerError,
  ownerEndedError: errors.ownerEndedError,
  invalidDateRangeError: errors.invalidDateRangeError,
};

// Enum-valued fields: fixtures must use values `formatEnumLabel` can render.
const ENUM_FIELDS = new Set([
  'role',
  'status',
  'type',
  'category',
  'calcMethod',
  'method',
]);

function walk(value, visit, path = []) {
  if (Array.isArray(value)) {
    value.forEach((item, index) => walk(item, visit, [...path, index]));
    return;
  }

  if (value && typeof value === 'object') {
    Object.entries(value).forEach(([key, child]) => {
      visit(key, child, [...path, key]);
      walk(child, visit, [...path, key]);
    });
  }
}

function collect(visit) {
  return Object.values(FIXTURE_GROUPS).flatMap((group) => {
    const found = [];
    walk(group, (key, value, path) => {
      const problem = visit(key, value, path);
      if (problem) found.push(problem);
    });
    return found;
  });
}

describe('fixture contract', () => {
  it('uses the target login request shape', () => {
    expect(identity.loginRequest).toHaveProperty('username');
    expect(identity.loginRequest).not.toHaveProperty('name');
    expect(identity.loginResponse.user.role).toBe('ACCOUNTANT');
    expect(identity.meResponse.username).toBe('ketoan01');
  });

  it('keeps the fee fixture on the documented fee.md shape', () => {
    expect(fee.feeType).not.toHaveProperty('category');
    expect(fee.feeType).toHaveProperty('isActive');
    expect(fee.feeType).toHaveProperty('calcMethod');
    expect(fee.voluntaryFeeType.calcMethod).toBe('VOLUNTARY');
    expect(fee.period).toHaveProperty('paymentDueDate');
    expect(fee.period).not.toHaveProperty('dueDate');
    expect(fee.periodFee.fees[0]).toEqual({
      feeTypeId: 4,
      overrideUnitPrice: 7000,
      action: 'update',
    });
  });

  it('keeps every fixture page inside the pagination contract', () => {
    Object.entries(PAGES).forEach(([name, page]) => {
      expect({ name, ...normalizePageResponse(page) }).toEqual({
        name,
        ...page,
      });
    });
  });

  it('keeps money fields integer VND', () => {
    expect(
      collect((key, value, path) => {
        if (!/amount|price/i.test(key) || value === null) return null;
        return Number.isInteger(value) ? null : path.join('.');
      }),
    ).toEqual([]);
  });

  it('uses apartment scope and flat single-payment fixtures', () => {
    // POST /payments body carries apartmentId, never householdId/items.
    expect(billing.paymentRequest).not.toHaveProperty('householdId');
    expect(billing.paymentRequest).not.toHaveProperty('items');
    expect(billing.paymentRequest.amount).toBe(525000);
    expect(billing.partialPaymentRequest).not.toHaveProperty('householdId');
    expect(billing.partialPaymentRequest).not.toHaveProperty('items');
    expect(billing.voluntaryPaymentRequest).not.toHaveProperty('obligationId');
    expect(billing.payment).toBeUndefined();
    // GET /payments list page: elements match GET /payments/{id}.
    expect(billing.paymentPage.content).toEqual([billing.paymentDetail]);
    expect(billing.paymentPage).toMatchObject({ page: 0, size: 20, totalElements: 1, totalPages: 1 });
    // NEW payment-detail shape.
    expect(billing.paymentDetail.payerName).toBe('Nguyễn Văn A');
    expect(billing.paymentDetail.cancelReason).toBeNull();
    expect(billing.paymentDetail).not.toHaveProperty('apartmentId');
    expect(billing.paymentDetail).not.toHaveProperty('householdId');
    expect(billing.paymentDetail.paidFor.obligation.amountDue).toBe(525000);
    expect(billing.paymentDetail.paidFor.obligation).not.toHaveProperty('total');
    expect(billing.paymentDetail.paidFor.apartment).toEqual({ id: 2, code: 'A-101' });
    expect(billing.paymentDetail.paidFor.householdId).toBe(12);
    // NEW obligation detail shape.
    expect(billing.obligation.apartment).toEqual({ id: 2, code: 'A-101' });
    expect(billing.obligation.collectionPeriod).toEqual(expect.objectContaining({ id: 7, name: 'Đợt tháng 12/2026', type: 'MONTHLY', paymentDueDate: '2027-01-05' }));
    expect(billing.obligation.feeType).toEqual({ id: 4, name: 'Phí quản lý' });
    expect(billing.obligation).not.toHaveProperty('apartmentId');
    expect(billing.obligation).not.toHaveProperty('periodId');
    expect(billing.obligation).not.toHaveProperty('feeTypeId');
  });

  it('keeps reporting fixtures on the documented reporting.md shape', () => {
    expect(Object.keys(reporting.summary).sort()).toEqual(['obligations', 'payments', 'periods']);
    expect(Object.keys(reporting.summary.periods).sort()).toEqual(['closed', 'draft', 'open', 'total']);
    expect(Object.keys(reporting.summary.obligations).sort()).toEqual([
      'overdueAmountRemaining', 'overdueCount', 'paidCount', 'partialCount',
      'totalAmountDue', 'totalAmountPaid', 'totalAmountRemaining', 'totalCount', 'unpaidCount',
    ]);
    expect(Object.keys(reporting.summary.payments).sort()).toEqual([
      'cancelledCount', 'mandatoryAmount', 'totalAmount', 'validCount', 'voluntaryAmount',
    ]);
    expect(reporting.obligationReport).toEqual(reporting.summary.obligations);
    expect(Object.keys(reporting.paymentReport).sort()).toEqual([
      'paidApartmentCount', 'paymentCount', 'totalAmount', 'totalApartments',
    ]);
  });

  it('uses enum values that have Vietnamese labels', () => {
    expect(
      collect((key, value, path) => {
        if (!ENUM_FIELDS.has(key) || typeof value !== 'string') return null;
        return value in ENUM_LABELS
          ? null
          : `${path.join('.')} = ${value}`;
      }),
    ).toEqual([]);
  });

  it('freezes only documented error codes with their messages', () => {
    Object.entries(ERROR_FIXTURES).forEach(([name, fixture]) => {
      expect(API_ERROR_CODES).toHaveProperty(fixture.code);
      const parsed = parseApiError(axiosError(400, fixture));
      expect({ name, code: parsed.code, message: parsed.message }).toEqual({
        name,
        code: fixture.code,
        message: fixture.message,
      });
    });
  });

  it('contains dummy credentials only', () => {
    expect(identity.loginRequest.password).toMatch(/^dummy/);
    expect(identity.createAccountRequest.temporaryPassword).toMatch(/^dummy/);
    expect(identity.changePasswordRequest.currentPassword).toMatch(/^dummy/);
  });

  it('carries temporaryPassword in admin-entered/generated requests and string/null responses, never in GET shapes', () => {
    // Admin-entered request carries it; server-generated request omits it.
    expect(identity.createAccountRequest.temporaryPassword).toMatch(/^dummy/);
    expect(identity.createAccountRequestGenerated).not.toHaveProperty(
      'temporaryPassword',
    );
    // Generated responses return the one-time string...
    expect(identity.createdAccountResponse.temporaryPassword).toMatch(/^dummy/);
    expect(identity.resetPasswordResponse).toEqual({
      temporaryPassword: expect.stringMatching(/^dummy/),
    });
    // ...admin-set responses return null (key present).
    expect(identity.createdAccountResponseAdminSet).toHaveProperty(
      'temporaryPassword',
      null,
    );
    expect(identity.resetPasswordResponseAdminSet).toEqual({
      temporaryPassword: null,
    });
    expect(identity.account).not.toHaveProperty('temporaryPassword');
    expect(identity.adminAccount).not.toHaveProperty('temporaryPassword');
    expect(identity.meResponse).not.toHaveProperty('temporaryPassword');
  });
});
