import React from 'react';
import { act, fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import FilterModal from './FilterModal';

const fields = [
  { name: 'keyword', label: 'Keyword', column: 0, placeholder: 'Search name' },
  {
    name: 'status',
    label: 'Status',
    column: 0,
    options: ['ACTIVE', { value: 'INACTIVE', label: 'Inactive' }],
    defaultValue: 'ACTIVE',
  },
  {
    name: 'apartmentIds',
    label: 'Apartments',
    column: 1,
    placeholder: 'A101,A102',
  },
  { name: 'owner', label: 'Owner', column: 1, defaultValue: 'None' },
];

function renderFilterModal(props = {}) {
  const onClose = jest.fn();
  const onFilterSuccess = jest.fn();

  const { value } = renderWithProviders(
    <FilterModal
      isOpen
      onClose={onClose}
      onFilterSuccess={onFilterSuccess}
      title="Filter accounts"
      fields={fields}
      pipeFields={['apartmentIds']}
      valueMap={{ status: (value) => value.toLowerCase() }}
      {...props}
    />,
  );

  return { ...value, onClose, onFilterSuccess };
}

describe('FilterModal', () => {
  beforeEach(() => {
    jest.useFakeTimers();
  });

  afterEach(() => {
    jest.useRealTimers();
  });

  it('renders the configured inputs, select options and filter logic', () => {
    renderFilterModal();

    expect(screen.getByText('Filter accounts')).toBeInTheDocument();
    expect(screen.getByText(/Keyword/)).toBeInTheDocument();
    expect(screen.getByPlaceholderText('Search name')).toBeInTheDocument();
    expect(screen.getByPlaceholderText('A101,A102')).toBeInTheDocument();
    expect(screen.getByRole('option', { name: 'ACTIVE' })).toBeInTheDocument();
    expect(
      screen.getByRole('option', { name: 'Inactive' }),
    ).toBeInTheDocument();
    expect(screen.getByRole('radio', { name: 'And' })).toBeChecked();
    expect(screen.getByRole('radio', { name: 'Or' })).not.toBeChecked();
  });

  it('sends cleaned params and closes after the fake progress delay', async () => {
    const { onClose, onFilterSuccess } = renderFilterModal();

    fireEvent.change(screen.getByPlaceholderText('Search name'), {
      target: { name: 'keyword', value: 'an' },
    });
    fireEvent.change(screen.getByPlaceholderText('A101,A102'), {
      target: { name: 'apartmentIds', value: 'A101,A102' },
    });
    fireEvent.change(screen.getByRole('combobox'), {
      target: { name: 'status', value: 'INACTIVE' },
    });
    fireEvent.click(screen.getByRole('radio', { name: 'Or' }));

    fireEvent.click(screen.getByRole('button', { name: 'Filter' }));

    // 300 ms fake progress state before the callback fires.
    expect(screen.getByRole('button', { name: /Filtering/ })).toBeDisabled();
    expect(onFilterSuccess).not.toHaveBeenCalled();
    expect(onClose).not.toHaveBeenCalled();

    await act(async () => {
      jest.advanceTimersByTime(300);
    });

    expect(onFilterSuccess).toHaveBeenCalledWith({
      filterLogic: 'OR',
      keyword: 'an',
      status: 'inactive',
      apartmentIds: 'A101|A102',
    });
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('seeds fields from initialValues (currently applied params)', async () => {
    const { onFilterSuccess } = renderFilterModal({
      initialValues: { keyword: 'abc', status: 'ACTIVE' },
    });

    expect(screen.getByPlaceholderText('Search name')).toHaveValue('abc');

    fireEvent.click(screen.getByRole('button', { name: 'Filter' }));
    await act(async () => {
      jest.advanceTimersByTime(300);
    });

    expect(onFilterSuccess).toHaveBeenCalledWith(
      expect.objectContaining({ keyword: 'abc', status: 'active' }),
    );
  });

  it('drops empty and "None" values', async () => {
    const { onFilterSuccess } = renderFilterModal();

    fireEvent.click(screen.getByRole('button', { name: 'Filter' }));

    await act(async () => {
      jest.advanceTimersByTime(300);
    });

    // Empty keyword/apartmentIds and owner "None" are dropped; the select keeps
    // its defaultValue and goes through valueMap.
    expect(onFilterSuccess).toHaveBeenCalledWith({
      filterLogic: 'AND',
      status: 'active',
    });
  });
});
