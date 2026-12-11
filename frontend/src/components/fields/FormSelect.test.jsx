import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import FormSelect from './FormSelect';

// Same asterisk mechanics as FormInput: the component's manual asterisk is a <p>
// inside the label; Chakra's FormLabel adds its own required indicator when it
// reads isRequired from FormControl context.
function manualAsterisk(container) {
  return container.querySelector('label p');
}

function renderSelect(props = {}) {
  const onChange = jest.fn();
  const result = renderWithProviders(
    <FormSelect label="Status" name="status" value="ACTIVE" onChange={onChange} {...props}>
      <option value="ACTIVE">ACTIVE</option>
      <option value="INACTIVE">Inactive</option>
    </FormSelect>,
  );
  return { ...result, onChange: props.onChange || onChange };
}

describe('FormSelect', () => {
  it('associates the label with the select and renders option children', () => {
    renderSelect();

    const select = screen.getByLabelText(/Status/);
    expect(select).toHaveAttribute('name', 'status');
    expect(screen.getByRole('option', { name: 'ACTIVE' })).toBeInTheDocument();
    expect(screen.getByRole('option', { name: 'Inactive' })).toBeInTheDocument();
    expect(select).toHaveValue('ACTIVE');
  });

  it('fires onChange with the newly selected value', () => {
    const seen = [];
    const { onChange } = renderSelect({
      onChange: jest.fn((event) =>
        seen.push({ name: event.target.name, value: event.target.value }),
      ),
    });

    fireEvent.change(screen.getByLabelText(/Status/), {
      target: { name: 'status', value: 'INACTIVE' },
    });

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(seen).toEqual([{ name: 'status', value: 'INACTIVE' }]);
  });

  it('shows the manual asterisk by default when isRequired', () => {
    const { container } = renderSelect({ isRequired: true });

    expect(manualAsterisk(container)).not.toBeNull();
    expect(manualAsterisk(container)).toHaveTextContent('*');
    expect(screen.getByLabelText(/Status/)).toBeRequired();
  });

  it('hides the manual asterisk when showRequired is false despite isRequired', () => {
    const { container } = renderSelect({ isRequired: true, showRequired: false });

    expect(manualAsterisk(container)).toBeNull();
    // Chakra still renders its built-in indicator for FormControl isRequired.
    expect(container.querySelector('.chakra-form__required-indicator')).not.toBeNull();
  });

  it('shows the manual asterisk when showRequired is set without isRequired', () => {
    const { container } = renderSelect({ showRequired: true });

    expect(manualAsterisk(container)).not.toBeNull();
    expect(container.querySelector('.chakra-form__required-indicator')).toBeNull();
    expect(screen.getByLabelText(/Status/)).not.toBeRequired();
  });
});
