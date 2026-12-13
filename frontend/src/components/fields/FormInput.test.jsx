import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import FormInput from './FormInput';

// FormInput renders its own asterisk as a <p> inside the label, while Chakra's
// FormLabel — reading isRequired from FormControl context — renders a second one
// via .chakra-form__required-indicator. The manual asterisk is the one showRequired controls.
function manualAsterisk(container) {
  return container.querySelector('label p');
}

describe('FormInput', () => {
  it('associates the label with the input and passes placeholder/name through', () => {
    const onChange = jest.fn();
    renderWithProviders(
      <FormInput
        label="Full name"
        name="fullName"
        placeholder="Enter full name"
        value="An Nguyen"
        onChange={onChange}
      />,
    );

    const input = screen.getByLabelText(/Full name/);
    expect(input).toHaveAttribute('name', 'fullName');
    expect(input).toHaveAttribute('placeholder', 'Enter full name');
    expect(input).toHaveValue('An Nguyen');
  });

  it('fires onChange with the typed value and name', () => {
    const seen = [];
    const onChange = jest.fn((event) =>
      seen.push({ name: event.target.name, value: event.target.value }),
    );
    renderWithProviders(
      <FormInput label="Keyword" name="keyword" value="" onChange={onChange} />,
    );

    fireEvent.change(screen.getByLabelText(/Keyword/), {
      target: { name: 'keyword', value: 'an' },
    });

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(seen).toEqual([{ name: 'keyword', value: 'an' }]);
  });

  it('shows the manual asterisk by default when isRequired', () => {
    const { container } = renderWithProviders(
      <FormInput label="Email" isRequired placeholder="you@example.com" />,
    );

    expect(manualAsterisk(container)).not.toBeNull();
    expect(manualAsterisk(container)).toHaveTextContent('*');
    expect(screen.getByLabelText(/Email/)).toBeRequired();
  });

  it('hides the manual asterisk when showRequired is false despite isRequired', () => {
    const { container } = renderWithProviders(
      <FormInput label="Email" isRequired showRequired={false} placeholder="you@example.com" />,
    );

    // The component's own asterisk is hidden; Chakra still renders its built-in
    // required indicator because FormControl receives isRequired.
    expect(manualAsterisk(container)).toBeNull();
    expect(container.querySelector('.chakra-form__required-indicator')).not.toBeNull();
    expect(screen.getByLabelText(/Email/)).toBeRequired();
  });

  it('shows the manual asterisk when showRequired is set without isRequired', () => {
    const { container } = renderWithProviders(
      <FormInput label="Nickname" showRequired placeholder="Optional nickname" />,
    );

    expect(manualAsterisk(container)).not.toBeNull();
    expect(manualAsterisk(container)).toHaveTextContent('*');
    expect(container.querySelector('.chakra-form__required-indicator')).toBeNull();
    expect(screen.getByLabelText(/Nickname/)).not.toBeRequired();
  });

  it('shows errorText and marks the control invalid when provided', () => {
    renderWithProviders(
      <FormInput label="Email" name="email" errorText="Email is invalid" />,
    );

    expect(screen.getByText('Email is invalid')).toBeInTheDocument();
    expect(screen.getByLabelText(/Email/)).toHaveAttribute('aria-invalid', 'true');
  });

  it('shows no asterisk by default when neither flag is set', () => {
    const { container } = renderWithProviders(
      <FormInput label="Nickname" placeholder="Optional nickname" />,
    );

    expect(manualAsterisk(container)).toBeNull();
    expect(container.querySelector('.chakra-form__required-indicator')).toBeNull();
  });
});
