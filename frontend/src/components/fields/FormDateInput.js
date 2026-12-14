import React, { useEffect, useRef, useState } from 'react';
import FormInput from 'components/fields/FormInput';
import { formatDate, toApiDate } from 'utils/formatters';

// Native <input type="date"> draws mm/dd/yyyy or dd/mm/yyyy depending on the
// browser locale, with no way to force a format. This control keeps the API
// value in `yyyy-MM-dd` (what fee/billing/residence send) while always showing
// and accepting `dd/mm/yyyy` (04-api-conventions.md `chung`, utils/formatters).
const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/;
const DISPLAY_DATE = /^(\d{2})\/(\d{2})\/(\d{4})$/;

function toDisplay(value) {
  const iso = toApiDate(value);
  return iso ? formatDate(iso) : '';
}

// Digits only, grouped as dd/mm/yyyy; incomplete input stays visible so the
// user can keep typing while the parent value is '' (invalid).
function maskDigits(raw) {
  const digits = String(raw ?? '').replace(/\D/g, '').slice(0, 8);
  return [digits.slice(0, 2), digits.slice(2, 4), digits.slice(4, 8)]
    .filter(Boolean)
    .join('/');
}

function parseDisplay(text) {
  const match = DISPLAY_DATE.exec(text);
  if (!match) return '';
  return toApiDate(`${match[3]}-${match[2]}-${match[1]}`);
}

/**
 * Date field that shows `dd/mm/yyyy` but reports `yyyy-MM-dd` through
 * `onChange({ target: { name, value } })`, matching `FormInput`'s event shape.
 *
 * An ISO `yyyy-MM-dd` input (paste or automation) is accepted too. Clearing or
 * partially typing a date reports `''`, so required/ordering validation and the
 * server rules stay unchanged; pasted text is re-rendered in the display form.
 */
export default function FormDateInput({
  label,
  name,
  value = '',
  onChange,
  isRequired = false,
  errorText,
  isInvalid = false,
  placeholder = 'dd/mm/yyyy',
  ...rest
}) {
  const [text, setText] = useState(() => toDisplay(value));
  const emitted = useRef(toApiDate(value));

  // Follow programmatic changes (modal opened with server data, form reset)
  // without wiping what the user is typing: a value equal to our last emitted
  // ISO string is already on screen.
  useEffect(() => {
    const iso = toApiDate(value);
    if (iso === emitted.current) return;
    emitted.current = iso;
    setText(toDisplay(iso));
  }, [value]);

  const emit = (iso) => {
    emitted.current = iso;
    onChange?.({ target: { name, value: iso, type: 'text', checked: false } });
  };

  const handleChange = (event) => {
    const raw = String(event.target.value ?? '');
    if (ISO_DATE.test(raw)) {
      const iso = toApiDate(raw);
      setText(toDisplay(iso));
      emit(iso);
      return;
    }
    const masked = maskDigits(raw);
    setText(masked);
    emit(parseDisplay(masked));
  };

  return (
    <FormInput
      {...rest}
      label={label}
      name={name}
      value={text}
      onChange={handleChange}
      isRequired={isRequired}
      errorText={errorText}
      isInvalid={isInvalid}
      placeholder={placeholder}
      type="text"
      inputMode="numeric"
      maxLength={10}
      autoComplete="off"
    />
  );
}
