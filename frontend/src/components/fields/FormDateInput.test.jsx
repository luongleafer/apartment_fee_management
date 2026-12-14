import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import FormDateInput from './FormDateInput';

const lastEmitted = (onChange) => onChange.mock.calls.at(-1)[0].target;

describe('FormDateInput', () => {
  it('renders an ISO value as dd/mm/yyyy in a text input', () => {
    renderWithProviders(
      <FormDateInput
        label="Ngày bắt đầu"
        name="startDate"
        value="2027-01-31"
        onChange={jest.fn()}
      />,
    );

    const input = screen.getByLabelText(/Ngày bắt đầu/);
    expect(input).toHaveAttribute('type', 'text');
    expect(input).toHaveValue('31/01/2027');
    expect(input).toHaveAttribute('placeholder', 'dd/mm/yyyy');
    expect(input).toHaveAttribute('name', 'startDate');
  });

  it('masks typed digits and reports the API value as yyyy-MM-dd', () => {
    const onChange = jest.fn();
    renderWithProviders(
      <FormDateInput
        label="Hạn nộp"
        name="paymentDueDate"
        value=""
        onChange={onChange}
      />,
    );

    const input = screen.getByLabelText(/Hạn nộp/);
    fireEvent.change(input, { target: { value: '05022027' } });

    expect(input).toHaveValue('05/02/2027');
    expect(lastEmitted(onChange)).toEqual({
      name: 'paymentDueDate',
      value: '2027-02-05',
      type: 'text',
      checked: false,
    });
  });

  it('accepts a pasted ISO date and shows it as dd/mm/yyyy', () => {
    const onChange = jest.fn();
    renderWithProviders(
      <FormDateInput label="Ngày kết thúc" name="endDate" value="" onChange={onChange} />,
    );

    const input = screen.getByLabelText(/Ngày kết thúc/);
    fireEvent.change(input, { target: { value: '2027-03-05' } });

    expect(input).toHaveValue('05/03/2027');
    expect(lastEmitted(onChange).value).toBe('2027-03-05');
  });

  it('keeps incomplete input visible and reports an empty value', () => {
    const onChange = jest.fn();
    renderWithProviders(
      <FormDateInput label="Ngày chuyển đến" name="moveInDate" value="" onChange={onChange} />,
    );

    const input = screen.getByLabelText(/Ngày chuyển đến/);
    fireEvent.change(input, { target: { value: '12/0' } });

    expect(input).toHaveValue('12/0');
    expect(lastEmitted(onChange).value).toBe('');
  });

  it('rejects an impossible calendar date but keeps it editable', () => {
    const onChange = jest.fn();
    renderWithProviders(
      <FormDateInput label="Ngày sinh" name="dateOfBirth" value="" onChange={onChange} />,
    );

    const input = screen.getByLabelText(/Ngày sinh/);
    fireEvent.change(input, { target: { value: '31/02/2027' } });

    expect(input).toHaveValue('31/02/2027');
    expect(lastEmitted(onChange).value).toBe('');
  });

  it('follows a programmatic value change', () => {
    const { rerender } = renderWithProviders(
      <FormDateInput label="Ngày bắt đầu" name="fromDate" value="" onChange={jest.fn()} />,
    );

    rerender(
      <FormDateInput label="Ngày bắt đầu" name="fromDate" value="2027-01-02" onChange={jest.fn()} />,
    );

    expect(screen.getByLabelText(/Ngày bắt đầu/)).toHaveValue('02/01/2027');
  });

  it('does not wipe partial typing when the parent value is still empty', () => {
    const { rerender } = renderWithProviders(
      <FormDateInput label="Ngày thay đổi" name="changeDate" value="" onChange={jest.fn()} />,
    );

    const input = screen.getByLabelText(/Ngày thay đổi/);
    fireEvent.change(input, { target: { value: '05/06' } });
    rerender(
      <FormDateInput label="Ngày thay đổi" name="changeDate" value="" onChange={jest.fn()} />,
    );

    expect(input).toHaveValue('05/06');
  });

  it('forwards required/invalid state and the error text', () => {
    renderWithProviders(
      <FormDateInput
        label="Ngày bắt đầu"
        name="fromDate"
        isRequired
        errorText="Ngày bắt đầu là bắt buộc."
      />,
    );

    const input = screen.getByLabelText(/Ngày bắt đầu/);
    expect(input).toBeRequired();
    expect(input).toHaveAttribute('aria-invalid', 'true');
    expect(screen.getByText('Ngày bắt đầu là bắt buộc.')).toBeInTheDocument();
  });
});
