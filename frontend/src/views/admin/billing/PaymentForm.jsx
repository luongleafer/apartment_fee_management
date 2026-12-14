import React, { useMemo, useState } from 'react';
import { Alert, Box, Button, FormControl, FormLabel, HStack, Input, Select, Text, VStack } from '@chakra-ui/react';
import FormErrors from 'components/errors/FormErrors';
import { API_ERROR_CODES, parseApiError } from 'services/apiErrors';
import { useBillingMutations } from 'hooks/admin/useAdminBilling';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { remainingForObligation, validateSinglePayment } from './paymentValidation';

// Single flat payment per NEW_billing POST /payments (no items[]).
// obligationId is optional: empty means a voluntary contribution.
export default function PaymentForm({ obligations = [], serverError, onSubmit, onCreated }) {
  const mutations = useBillingMutations();
  const obligationsById = useMemo(
    () => Object.fromEntries(obligations.map((o) => [o.id, o])),
    [obligations],
  );
  const [form, setForm] = useState({
    apartmentId: obligations[0]?.apartment?.id ?? '',
    periodId: '',
    feeTypeId: obligations[0]?.feeType?.id ?? '',
    obligationId: obligations[0]?.id ?? '',
    payerName: '',
    method: 'CASH',
    note: '',
    amount: '',
  });
  const [clientErrors, setClientErrors] = useState([]);
  const [submitError, setSubmitError] = useState(null);
  const [created, setCreated] = useState(null);

  const set = (key) => (e) => setForm((prev) => ({ ...prev, [key]: e.target.value }));

  const payload = () => ({
    apartmentId: form.apartmentId === '' ? form.apartmentId : Number(form.apartmentId),
    method: form.method,
    periodId: form.periodId === '' ? form.periodId : Number(form.periodId),
    feeTypeId: form.feeTypeId === '' ? form.feeTypeId : Number(form.feeTypeId),
    amount: form.amount === '' ? form.amount : Number(form.amount),
    ...((form.obligationId !== '' && form.obligationId !== null && form.obligationId !== undefined)
      ? { obligationId: Number(form.obligationId) } : {}),
    ...(form.payerName.trim() ? { payerName: form.payerName.trim() } : {}),
    ...(form.note.trim() ? { note: form.note.trim() } : {}),
  });

  const shownServerError = submitError || serverError;
  let serverMessage = null;
  if (shownServerError) {
    const parsed = parseApiError(shownServerError);
    serverMessage = parsed.code === API_ERROR_CODES.OVERPAYMENT
      ? `Nộp thừa: ${parsed.message}`
      : parsed.message;
  }

  const selectedObligation = obligationsById[Number(form.obligationId)];

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
    setSubmitError(null);
    setCreated(null);
    const errs = validateSinglePayment(form, obligationsById);
    setClientErrors(errs);
    if (errs.length > 0) return;
    const body = payload();
    try {
      const detail = onSubmit ? await onSubmit(body) : await mutations.createPayment.mutateAsync(body);
      if (detail && typeof detail === 'object' && ('message' in detail || 'code' in detail) && !('id' in detail)) {
        setSubmitError(detail);
        return;
      }
      setCreated(detail || null);
      onCreated?.(detail);
      // Reset so the same (e.g. voluntary) payment cannot be resent by a
      // second click on the still-mounted form.
      setForm({
        apartmentId: '', periodId: '', feeTypeId: '', obligationId: '',
        payerName: '', method: 'CASH', note: '', amount: '',
      });
    } catch (error) {
      setSubmitError(error);
    }
  };

  const isSubmitting = !onSubmit && mutations.createPayment.isPending;

  return (
    <Box>
      <form onSubmit={handleSubmit}>
        <VStack align="stretch" spacing={4}>
          {serverMessage && <FormErrors errors={[serverMessage]} />}
          {created && (
            <Alert status="success">Đã ghi nhận thanh toán{created.id !== undefined ? ` ${created.id}` : ''}.</Alert>
          )}
          {clientErrors.map((err, i) => <Text key={i} color="red.500" fontSize="sm">{err.message}</Text>)}
          <FormControl isRequired>
            <FormLabel htmlFor="payment-apartment-id">Mã căn hộ</FormLabel>
            <Input id="payment-apartment-id" aria-label="Mã căn hộ" type="number" value={form.apartmentId} onChange={set('apartmentId')} placeholder="Mã căn hộ" />
          </FormControl>
          <FormControl isRequired>
            <FormLabel htmlFor="payment-period-id">Mã đợt thu</FormLabel>
            <Input id="payment-period-id" aria-label="Mã đợt thu" type="number" value={form.periodId} onChange={set('periodId')} placeholder="Mã đợt thu" />
          </FormControl>
          <FormControl isRequired>
            <FormLabel htmlFor="payment-fee-type-id">Mã loại phí</FormLabel>
            <Input id="payment-fee-type-id" aria-label="Mã loại phí" type="number" value={form.feeTypeId} onChange={set('feeTypeId')} placeholder="Mã loại phí" />
          </FormControl>
          <FormControl>
            <FormLabel htmlFor="payment-obligation-id">Mã khoản phải nộp (tùy chọn)</FormLabel>
            <Input id="payment-obligation-id" aria-label="Mã khoản phải nộp" type="number" value={form.obligationId} onChange={set('obligationId')} placeholder="Để trống nếu tự nguyện" />
          </FormControl>
          {selectedObligation && (
            <Text fontSize="sm">Còn lại: {formatVnd(remainingForObligation(selectedObligation))}</Text>
          )}
          <FormControl>
            <FormLabel htmlFor="payment-payer-name">Người nộp tiền (tùy chọn)</FormLabel>
            <Input id="payment-payer-name" aria-label="Người nộp tiền" value={form.payerName} onChange={set('payerName')} placeholder="Người nộp tiền" />
          </FormControl>
          <FormControl>
            <FormLabel htmlFor="payment-method">Phương thức</FormLabel>
            <Select id="payment-method" aria-label="Phương thức" value={form.method} onChange={set('method')}>
              <option value="CASH">{formatEnumLabel('CASH')}</option>
              <option value="TRANSFER">{formatEnumLabel('TRANSFER')}</option>
            </Select>
          </FormControl>
          <FormControl>
            <FormLabel htmlFor="payment-note">Ghi chú</FormLabel>
            <Input id="payment-note" aria-label="Ghi chú" value={form.note} onChange={set('note')} placeholder="Ghi chú" />
          </FormControl>
          <FormControl isRequired>
            <FormLabel htmlFor="payment-amount">Số tiền</FormLabel>
            <Input id="payment-amount" aria-label="Số tiền" type="number" value={form.amount} onChange={set('amount')} placeholder="Số tiền" />
          </FormControl>
          <HStack>
            <Button type="submit" isLoading={isSubmitting}>Ghi nhận thanh toán</Button>
          </HStack>
        </VStack>
      </form>
    </Box>
  );
}
