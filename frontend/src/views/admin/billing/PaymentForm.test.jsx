import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { billing, errors, fee, residence } from 'test/fixtures';
import { listObligations } from 'services/billingApi';
import { listApartments } from 'services/residenceApi';
import { listFeeTypes, listPeriods } from 'services/feeApi';
import PaymentForm from './PaymentForm';

jest.mock('services/billingApi', () => {
  const actual = jest.requireActual('services/billingApi');
  return { ...actual, listObligations: jest.fn() };
});
jest.mock('services/residenceApi', () => {
  const actual = jest.requireActual('services/residenceApi');
  return { ...actual, listApartments: jest.fn() };
});
jest.mock('services/feeApi', () => {
  const actual = jest.requireActual('services/feeApi');
  return { ...actual, listPeriods: jest.fn(), listFeeTypes: jest.fn() };
});

beforeEach(() => {
  jest.clearAllMocks();
  listObligations.mockResolvedValue(billing.obligationPage);
  listApartments.mockResolvedValue({
    content: [{ ...residence.apartment, id: 2, code: 'A-101' }],
    page: 0, size: 100, totalElements: 1, totalPages: 1,
  });
  listPeriods.mockResolvedValue(fee.periodPage);
  listFeeTypes.mockResolvedValue(fee.feeTypePage);
});

async function fillValid(overrides = {}) {
  // Picker options arrive via the mocked list queries; wait for them first.
  await screen.findByRole('option', { name: 'A-101' });
  fireEvent.change(screen.getByLabelText(/mã căn hộ/i), { target: { value: '2' } });
  fireEvent.change(screen.getByLabelText(/mã đợt thu/i), { target: { value: '7' } });
  fireEvent.change(screen.getByLabelText(/mã loại phí/i), { target: { value: '4' } });
  fireEvent.change(screen.getByLabelText(/số tiền/i), { target: { value: overrides.amount || '300000' } });
}

describe('PaymentForm (single payment)', () => {
  it('shows remaining for the seeded obligation', () => {
    renderWithProviders(<PaymentForm obligations={[billing.obligation]} onSubmit={jest.fn()} />);
    expect(screen.getByText(/còn lại:/i)).toBeInTheDocument();
  });

  it('shows a truncation hint when a picker total exceeds the loaded 100 rows', async () => {
    listObligations.mockResolvedValue({ ...billing.obligationPage, totalElements: 150, totalPages: 2 });
    renderWithProviders(<PaymentForm obligations={[]} onSubmit={jest.fn()} />);
    expect(await screen.findByText(/chỉ hiển thị 100 bản ghi đầu/i)).toBeInTheDocument();
  });

  it('client validation blocks missing/invalid fields without submitting', async () => {
    const onSubmit = jest.fn();
    renderWithProviders(<PaymentForm obligations={[billing.obligation]} onSubmit={onSubmit} />);
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(await screen.findByText(/số tiền phải là số nguyên/i)).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('client overpayment feedback blocks submit', async () => {
    const onSubmit = jest.fn();
    renderWithProviders(<PaymentForm obligations={[billing.obligation]} onSubmit={onSubmit} />);
    await fillValid({ amount: '9999999' });
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(await screen.findByText(/nộp thừa/i)).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('submits flat payload and shows created detail', async () => {
    const onSubmit = jest.fn().mockResolvedValue(billing.paymentDetail);
    const onCreated = jest.fn();
    renderWithProviders(<PaymentForm obligations={[]} onSubmit={onSubmit} onCreated={onCreated} />);
    await fillValid();
    fireEvent.change(screen.getByLabelText(/người nộp tiền/i), { target: { value: 'Nguyễn Văn A' } });
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    await waitFor(() => expect(onSubmit).toHaveBeenCalledWith({
      apartmentId: 2, method: 'CASH', periodId: 7, feeTypeId: 4, amount: 300000, payerName: 'Nguyễn Văn A',
    }));
    expect(onCreated).toHaveBeenCalledWith(billing.paymentDetail);
    expect(await screen.findByText(/đã ghi nhận thanh toán/i)).toBeInTheDocument();
    // Form reset after success: amount cleared, cannot resubmit same payment.
    expect(screen.getByLabelText(/số tiền/i)).toHaveValue(null);
  });

  it('picking an obligation in the picker prefills apartment/period/feeType and shows the remaining amount', async () => {
    const onSubmit = jest.fn().mockResolvedValue({ id: 2001 });
    renderWithProviders(<PaymentForm obligations={[]} onSubmit={onSubmit} />);
    await screen.findByRole('option', { name: /#501/ });
    fireEvent.change(screen.getByLabelText(/mã khoản phải nộp/i), { target: { value: String(billing.obligation.id) } });
    expect(screen.getByLabelText(/mã căn hộ/i)).toHaveValue('2');
    expect(screen.getByLabelText(/mã đợt thu/i)).toHaveValue('7');
    expect(screen.getByLabelText(/mã loại phí/i)).toHaveValue('4');
    expect(await screen.findByText(/còn lại:/i)).toBeInTheDocument();
    // Overpayment branch runs against the picked obligation.
    fireEvent.change(screen.getByLabelText(/số tiền/i), { target: { value: '9999999' } });
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(await screen.findByText(/nộp thừa/i)).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('an obligation picked in ObligationsList (selectedObligation prop) prefills the form', async () => {
    const { rerender } = renderWithProviders(
      <PaymentForm obligations={[]} selectedObligation={null} onSubmit={jest.fn()} />,
    );
    rerender(<PaymentForm obligations={[]} selectedObligation={billing.obligation} onSubmit={jest.fn()} />);
    expect(await screen.findByText(/còn lại:/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/mã căn hộ/i)).toHaveValue('2');
    expect(screen.getByLabelText(/mã đợt thu/i)).toHaveValue('7');
    expect(screen.getByLabelText(/mã loại phí/i)).toHaveValue('4');
  });

  it('voluntary: empty obligationId is omitted from payload', async () => {
    const onSubmit = jest.fn().mockResolvedValue({ id: 1002 });
    renderWithProviders(<PaymentForm obligations={[]} onSubmit={onSubmit} />);
    await fillValid();
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    await waitFor(() => expect(onSubmit).toHaveBeenCalled());
    const body = onSubmit.mock.calls[0][0];
    expect(body).not.toHaveProperty('obligationId');
    expect(body).not.toHaveProperty('householdId');
  });

  it.each([
    [422, errors.overpaymentError],
    [409, errors.periodNotOpenError],
    [409, errors.conflictPaymentError],
  ])('surfaces server error %s keeping the form', async (status, fixture) => {
    const onSubmit = jest.fn().mockRejectedValue(errors.axiosError(status, fixture));
    renderWithProviders(<PaymentForm obligations={[billing.obligation]} onSubmit={onSubmit} />);
    await fillValid({ amount: '100000' });
    fireEvent.click(screen.getByRole('button', { name: /^ghi nhận thanh toán$/i }));
    expect(await screen.findByText(new RegExp(fixture.message.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')))).toBeInTheDocument();
    // Form values retained.
    expect(screen.getByLabelText(/mã căn hộ/i)).toHaveValue('2');
  });
});
