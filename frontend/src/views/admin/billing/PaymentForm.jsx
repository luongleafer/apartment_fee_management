import React, { useMemo, useState } from 'react';
import { Alert, Box, Button, FormControl, FormLabel, HStack, Input, Select, Text, VStack } from '@chakra-ui/react';
import FormErrors from 'components/errors/FormErrors';
import { API_ERROR_CODES, parseApiError } from 'services/apiErrors';
import { formatEnumLabel, formatVnd } from 'utils/formatters';
import { remainingForObligation, validatePaymentItems } from './paymentValidation';

// Staged (M4-06): the POST /payments contract is documented
// (apartmentId, billing.md:342,361-366) but still planned (yellow);
// the submit path is simply not implemented yet. This component must
// not submit or build a request.
export default function PaymentForm({ obligations = [], serverError }) {
  const obligationsById = useMemo(
    () => Object.fromEntries(obligations.map((o) => [o.id, o])),
    [obligations],
  );
  const [method, setMethod] = useState('CASH');
  const [note, setNote] = useState('');
  const [items, setItems] = useState(() => (
    obligations.length > 0
      ? [{ kind: 'obligation', obligationId: obligations[0].id, periodId: '', feeTypeId: '', amount: '' }]
      : [{ kind: 'obligation', obligationId: '', periodId: '', feeTypeId: '', amount: '' }]
  ));
  // Reseed-on-async-arrival (derived state, as in FeeTypeModal): obligations
  // seeded only on first render go stale when they load after mount. If the
  // single default obligation row is still untouched (empty obligationId),
  // reseed it to the first loaded obligation once they appear.
  const firstObligationId = obligations[0]?.id;
  const [seededFor, setSeededFor] = useState(firstObligationId ?? null);
  if (firstObligationId !== undefined && firstObligationId !== null && firstObligationId !== seededFor) {
    setSeededFor(firstObligationId);
    setItems((prev) => (
      prev.length === 1 && prev[0].kind === 'obligation' && (prev[0].obligationId === '' || prev[0].obligationId === null || prev[0].obligationId === undefined)
        ? [{ ...prev[0], obligationId: firstObligationId }]
        : prev
    ));
  }

  const validationItems = items.map((it) => (
    it.kind === 'voluntary'
      ? { periodId: it.periodId, feeTypeId: it.feeTypeId, amount: it.amount }
      : { obligationId: it.obligationId, amount: it.amount }
  ));
  const errors = validatePaymentItems(validationItems, obligationsById);

  const serverMessage = serverError
    ? (parseApiError(serverError).code === API_ERROR_CODES.OVERPAYMENT
      ? `Nộp thừa: ${parseApiError(serverError).message}`
      : parseApiError(serverError).message)
    : null;

  const setItem = (idx, key) => (e) => setItems((rows) => rows.map((r, i) => (i === idx ? { ...r, [key]: e.target.value } : r)));

  return (
    <Box>
      <VStack align="stretch" spacing={4}>
        <Alert status="info">
          Chưa thể ghi nhận thanh toán vì chức năng gửi yêu cầu chưa được triển khai.
        </Alert>
        <FormErrors errors={serverMessage ? [serverMessage] : undefined} />
        {errors.map((err, i) => <Text key={i} color="red.500" fontSize="sm">{err.message}</Text>)}
        <FormControl>
          <FormLabel htmlFor="payment-method">Phương thức</FormLabel>
          <Select id="payment-method" aria-label="Phương thức" value={method} onChange={(e) => setMethod(e.target.value)}>
            <option value="CASH">{formatEnumLabel('CASH')}</option>
            <option value="TRANSFER">{formatEnumLabel('TRANSFER')}</option>
          </Select>
        </FormControl>
        <FormControl>
          <FormLabel htmlFor="payment-note">Ghi chú</FormLabel>
          <Input id="payment-note" aria-label="Ghi chú" value={note} onChange={(e) => setNote(e.target.value)} placeholder="Ghi chú" />
        </FormControl>

        {items.map((item, idx) => {
          const obligation = obligationsById[Number(item.obligationId)];
          return (
            <Box key={idx}>
              <HStack spacing={2} align="end">
                <FormControl>
                  <FormLabel htmlFor={`item-kind-${idx}`}>Loại mục {idx + 1}</FormLabel>
                  <Select id={`item-kind-${idx}`} aria-label={`Loại mục ${idx + 1}`} value={item.kind} onChange={setItem(idx, 'kind')}>
                    <option value="obligation">Khoản phải nộp</option>
                    <option value="voluntary">Tự nguyện</option>
                  </Select>
                </FormControl>
                {item.kind === 'obligation' ? (
                  <FormControl>
                    <FormLabel htmlFor={`obligation-${idx}`}>Mã khoản phải nộp</FormLabel>
                    <Input id={`obligation-${idx}`} aria-label={`Mã khoản phải nộp ${idx + 1}`} type="number" value={item.obligationId} onChange={setItem(idx, 'obligationId')} placeholder="Mã khoản phải nộp" />
                  </FormControl>
                ) : (
                  <>
                    <FormControl>
                      <FormLabel htmlFor={`period-${idx}`}>Mã đợt thu</FormLabel>
                      <Input id={`period-${idx}`} aria-label={`Mã đợt thu ${idx + 1}`} type="number" value={item.periodId} onChange={setItem(idx, 'periodId')} placeholder="Mã đợt thu" />
                    </FormControl>
                    <FormControl>
                      <FormLabel htmlFor={`fee-type-${idx}`}>Mã loại phí</FormLabel>
                      <Input id={`fee-type-${idx}`} aria-label={`Mã loại phí ${idx + 1}`} type="number" value={item.feeTypeId} onChange={setItem(idx, 'feeTypeId')} placeholder="Mã loại phí" />
                    </FormControl>
                  </>
                )}
                <FormControl>
                  <FormLabel htmlFor={`amount-${idx}`}>Số tiền</FormLabel>
                  <Input id={`amount-${idx}`} aria-label={`Số tiền ${idx + 1}`} type="number" value={item.amount} onChange={setItem(idx, 'amount')} placeholder="Số tiền" />
                </FormControl>
                <Button size="sm" onClick={() => setItems((r) => r.filter((_, i) => i !== idx))}>Xóa</Button>
              </HStack>
              {item.kind === 'obligation' && obligation && (
                <Text fontSize="sm" mt={1}>Còn lại: {formatVnd(remainingForObligation(obligation))}</Text>
              )}
            </Box>
          );
        })}

        <HStack>
          <Button size="sm" type="button" onClick={() => setItems((r) => [...r, { kind: 'obligation', obligationId: '', periodId: '', feeTypeId: '', amount: '' }])}>Thêm mục</Button>
          <Button type="button" isDisabled>Ghi nhận thanh toán</Button>
        </HStack>
      </VStack>
    </Box>
  );
}
