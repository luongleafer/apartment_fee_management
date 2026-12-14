import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Alert, Box, Button, FormControl, FormLabel, HStack, Input, Select, Text, VStack } from '@chakra-ui/react';
import FormErrors from 'components/errors/FormErrors';
import { API_ERROR_CODES, parseApiError } from 'services/apiErrors';
import { useBillingMutations, useObligationsQuery } from 'hooks/admin/useAdminBilling';
import { useApartmentsQuery } from 'hooks/admin/useAdminApartments';
import { useFeeTypesQuery, usePeriodsQuery } from 'hooks/admin/useAdminFee';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { remainingForObligation, validateSinglePayment } from './paymentValidation';

// Single flat payment per POST /payments (no items[]). obligationId is
// optional: empty means a voluntary contribution. Picker options come from
// existing 🟢 transports: obligations (billingApi via useObligationsQuery),
// apartments (residenceApi), periods + fee types (feeApi). Selecting an
// obligation prefills apartmentId/periodId/feeTypeId and shows the remaining
// amount, so validateSinglePayment's OVERPAYMENT branch runs in the real
// page (BillingPage also passes the obligation picked in ObligationsList).
const obligationLabel = (o) =>
  `#${o.id} — ${o.apartment?.code ?? o.apartment?.id ?? ''} — ${o.feeType?.name ?? ''} — còn lại ${formatVnd(remainingForObligation(o))}`;

export default function PaymentForm({ obligations = [], selectedObligation: pickedObligation, serverError, onSubmit, onCreated }) {
  const mutations = useBillingMutations();
  const obligationsQuery = useObligationsQuery({ page: 0, size: 100 });
  const apartmentsQuery = useApartmentsQuery({ page: 0, size: 100 });
  const periodsQuery = usePeriodsQuery({ page: 0, size: 100 });
  const feeTypesQuery = useFeeTypesQuery({ page: 0, size: 100 });

  // Prop obligations (tests / a selected row) win over / merge with the query.
  const allObligations = useMemo(() => {
    const byId = new Map();
    [...(obligationsQuery.data?.content || []), ...obligations].forEach((o) => {
      if (o?.id !== undefined && o?.id !== null) byId.set(o.id, o);
    });
    if (pickedObligation?.id !== undefined && pickedObligation?.id !== null) {
      byId.set(pickedObligation.id, pickedObligation);
    }
    return [...byId.values()];
  }, [obligationsQuery.data, obligations, pickedObligation]);

  const obligationsById = useMemo(
    () => Object.fromEntries(allObligations.map((o) => [o.id, o])),
    [allObligations],
  );

  const applyObligation = (obligation) => ({
    apartmentId: obligation?.apartment?.id ?? obligation?.apartmentId ?? '',
    periodId: obligation?.collectionPeriod?.id ?? obligation?.periodId ?? '',
    feeTypeId: obligation?.feeType?.id ?? obligation?.feeTypeId ?? '',
    obligationId: obligation?.id ?? '',
  });

  const initial = obligations[0] || pickedObligation;
  const [form, setForm] = useState({
    ...applyObligation(initial),
    payerName: '',
    method: 'CASH',
    note: '',
    amount: '',
  });
  const [clientErrors, setClientErrors] = useState([]);
  const [submitError, setSubmitError] = useState(null);
  const [created, setCreated] = useState(null);

  // Prefill when BillingPage hands over an obligation picked in
  // ObligationsList (a new pick after mount).
  const lastPickedId = useRef(pickedObligation?.id ?? null);
  useEffect(() => {
    const id = pickedObligation?.id ?? null;
    if (id === null || id === undefined || String(id) === String(lastPickedId.current)) return;
    lastPickedId.current = id;
    setForm((prev) => ({ ...prev, ...applyObligation(pickedObligation) }));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [pickedObligation]);

  const set = (key) => (e) => setForm((prev) => ({ ...prev, [key]: e.target.value }));

  const handleObligationChange = (e) => {
    const value = e.target.value;
    if (value === '') {
      // Voluntary path: clear only the obligation, keep the other fields.
      setForm((prev) => ({ ...prev, obligationId: '' }));
      return;
    }
    const obligation = obligationsById[Number(value)];
    setForm((prev) => ({ ...prev, ...applyObligation(obligation), obligationId: value }));
  };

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

  const chosenObligation = obligationsById[Number(form.obligationId)];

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

  // Keep a currently chosen id selectable even if its list has not loaded
  // (or does not contain it), so the select never blanks out a prefill.
  const ensureOption = (items, value, labelFor) => {
    if (value === '' || value === null || value === undefined) return items;
    const found = items.some((item) => String(item.id) === String(value));
    return found ? items : [{ id: value, __label: labelFor(value) }, ...items];
  };
  const apartmentOptions = ensureOption(
    apartmentsQuery.data?.content || [],
    form.apartmentId,
    (id) => `Căn hộ ${id}`,
  );
  const periodOptions = ensureOption(
    periodsQuery.data?.content || [],
    form.periodId,
    (id) => `Đợt thu ${id}`,
  );
  const feeTypeOptions = ensureOption(
    feeTypesQuery.data?.content || [],
    form.feeTypeId,
    (id) => `Loại phí ${id}`,
  );

  // Picker lists are capped at size=100 (no paging/search here): hint when
  // the server total exceeds what was loaded so users pick from a full list.
  const isTruncated = (queryData) =>
    (queryData?.totalElements || 0) > (queryData?.content?.length || 0);
  const showTruncationHint =
    isTruncated(obligationsQuery.data) ||
    isTruncated(apartmentsQuery.data) ||
    isTruncated(periodsQuery.data) ||
    isTruncated(feeTypesQuery.data);

  return (
    <Box>
      <form onSubmit={handleSubmit}>
        <VStack align="stretch" spacing={4}>
          {serverMessage && <FormErrors errors={[serverMessage]} />}
          {created && (
            <Alert status="success">Đã ghi nhận thanh toán{created.id !== undefined ? ` ${created.id}` : ''}.</Alert>
          )}
          {clientErrors.map((err, i) => <Text key={i} color="red.500" fontSize="sm">{err.message}</Text>)}
          <FormControl>
            <FormLabel htmlFor="payment-obligation-id">Khoản phải nộp (tùy chọn)</FormLabel>
            <Select id="payment-obligation-id" aria-label="Mã khoản phải nộp" value={form.obligationId} onChange={handleObligationChange}>
              <option value="">Để trống nếu tự nguyện</option>
              {allObligations.map((o) => (
                <option key={o.id} value={o.id}>{obligationLabel(o)}</option>
              ))}
            </Select>
          </FormControl>
          {showTruncationHint && (
            <Text fontSize="sm" color="orange.600">Chỉ hiển thị 100 bản ghi đầu — hãy dùng bộ lọc/bảng danh sách để chọn chính xác.</Text>
          )}
          {chosenObligation && (
            <Text fontSize="sm">Còn lại: {formatVnd(remainingForObligation(chosenObligation))}</Text>
          )}
          <FormControl isRequired>
            <FormLabel htmlFor="payment-apartment-id">Căn hộ</FormLabel>
            <Select id="payment-apartment-id" aria-label="Mã căn hộ" value={form.apartmentId} onChange={set('apartmentId')}>
              <option value="">Chọn căn hộ</option>
              {apartmentOptions.map((a) => (
                <option key={a.id} value={a.id}>{a.__label || a.code || `Căn hộ ${a.id}`}</option>
              ))}
            </Select>
          </FormControl>
          <FormControl isRequired>
            <FormLabel htmlFor="payment-period-id">Đợt thu</FormLabel>
            <Select id="payment-period-id" aria-label="Mã đợt thu" value={form.periodId} onChange={set('periodId')}>
              <option value="">Chọn đợt thu</option>
              {periodOptions.map((p) => (
                <option key={p.id} value={p.id}>{p.__label || p.name || `Đợt thu ${p.id}`}</option>
              ))}
            </Select>
          </FormControl>
          <FormControl isRequired>
            <FormLabel htmlFor="payment-fee-type-id">Loại phí</FormLabel>
            <Select id="payment-fee-type-id" aria-label="Mã loại phí" value={form.feeTypeId} onChange={set('feeTypeId')}>
              <option value="">Chọn loại phí</option>
              {feeTypeOptions.map((f) => (
                <option key={f.id} value={f.id}>{f.__label || f.name || `Loại phí ${f.id}`}</option>
              ))}
            </Select>
          </FormControl>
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
