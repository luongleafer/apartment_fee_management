import React from 'react';
import { fireEvent, screen, within } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import PaginatedTableModal from './PaginatedTableModal';

const columns = [
  { key: 'name', label: 'Name', sortable: true },
  { key: 'code', label: 'Code', render: (row) => `CODE-${row.code}` },
];

const rows12 = Array.from({ length: 12 }, (_, i) => ({
  id: i + 1,
  name: `Row${String(i + 1).padStart(2, '0')}`,
  code: i + 1,
}));

function renderModal(props = {}) {
  const onClose = jest.fn();
  const result = renderWithProviders(
    <PaginatedTableModal
      isOpen
      onClose={onClose}
      title="Records"
      columns={columns}
      rows={rows12}
      {...props}
    />,
  );
  return { ...result, onClose };
}

function visibleNames() {
  // First cell of each body row holds the name.
  return screen
    .getAllByRole('row')
    .slice(1)
    .map((row) => within(row).getAllByRole('cell')[0].textContent);
}

describe('PaginatedTableModal', () => {
  it('renders title, column headers, plain values and custom render output', () => {
    renderModal();

    expect(screen.getByText('Records')).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Name' })).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Code' })).toBeInTheDocument();
    expect(screen.getByText('Row01')).toBeInTheDocument();
    expect(screen.getByText('CODE-1')).toBeInTheDocument();
    expect(screen.queryByText('Row06')).not.toBeInTheDocument();
  });

  it('shows the default empty text when there are no rows', () => {
    renderModal({ rows: [] });

    expect(screen.getByText('Không tìm thấy bản ghi nào.')).toBeInTheDocument();
  });

  it('shows custom emptyText when there are no rows', () => {
    renderModal({ rows: [], emptyText: 'Nothing here yet.' });

    expect(screen.getByText('Nothing here yet.')).toBeInTheDocument();
    expect(screen.queryByText('Không tìm thấy bản ghi nào.')).not.toBeInTheDocument();
  });

  it('paginates 5 per page by default across Previous/Next/numbered buttons', () => {
    renderModal();

    expect(screen.getByText('Trang 1 trong 3')).toBeInTheDocument();
    expect(visibleNames()).toHaveLength(5);
    expect(screen.getByRole('button', { name: 'Trước' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Sau' })).not.toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    expect(screen.getByText('Trang 2 trong 3')).toBeInTheDocument();
    expect(visibleNames()).toEqual(['Row06', 'Row07', 'Row08', 'Row09', 'Row10']);
    expect(screen.getByRole('button', { name: 'Trước' })).not.toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: '3' }));
    expect(screen.getByText('Trang 3 trong 3')).toBeInTheDocument();
    expect(visibleNames()).toEqual(['Row11', 'Row12']);
    expect(screen.getByRole('button', { name: 'Sau' })).toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: 'Trước' }));
    expect(screen.getByText('Trang 2 trong 3')).toBeInTheDocument();
    expect(visibleNames()).toEqual(['Row06', 'Row07', 'Row08', 'Row09', 'Row10']);
  });

  it('honors a custom itemsPerPage', () => {
    renderModal({ itemsPerPage: 4 });

    expect(screen.getByText('Trang 1 trong 3')).toBeInTheDocument();
    expect(visibleNames()).toHaveLength(4);

    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    expect(screen.getByText('Trang 3 trong 3')).toBeInTheDocument();
    expect(visibleNames()).toHaveLength(4);
  });

  it('sorts ascending on first sortable header click and descending on the second', () => {
    const shuffled = [
      { id: 1, name: 'Charlie', code: 3 },
      { id: 2, name: 'Alpha', code: 1 },
      { id: 3, name: 'Bravo', code: 2 },
    ];
    renderModal({ rows: shuffled });

    const header = screen.getByRole('columnheader', { name: 'Name' });
    fireEvent.click(header);
    expect(visibleNames()).toEqual(['Alpha', 'Bravo', 'Charlie']);

    fireEvent.click(header);
    expect(visibleNames()).toEqual(['Charlie', 'Bravo', 'Alpha']);
  });

  it('uses a custom sortValue when provided', () => {
    const sortColumns = [
      { key: 'name', label: 'Name', sortable: true, sortValue: (row) => row.code },
    ];
    // Codes are deliberately not in name order: sorting by code (Bravo 1,
    // Charlie 2, Alpha 3) differs from sorting by name (Alpha, Bravo, Charlie),
    // so this fails if sortValue is ignored.
    const sortRows = [
      { id: 1, name: 'Alpha', code: 3 },
      { id: 2, name: 'Bravo', code: 1 },
      { id: 3, name: 'Charlie', code: 2 },
    ];
    renderModal({ columns: sortColumns, rows: sortRows });

    fireEvent.click(screen.getByRole('columnheader', { name: 'Name' }));

    // Sorted by code (1, 2, 3), not by name.
    expect(visibleNames()).toEqual(['Bravo', 'Charlie', 'Alpha']);
  });

  it('does not reorder when a non-sortable header is clicked', () => {
    const shuffled = [
      { id: 1, name: 'Charlie', code: 3 },
      { id: 2, name: 'Alpha', code: 1 },
      { id: 3, name: 'Bravo', code: 2 },
    ];
    renderModal({ rows: shuffled });

    fireEvent.click(screen.getByRole('columnheader', { name: 'Code' }));

    // A (hypothetical) sort by code would give Alpha/Bravo/Charlie; the
    // shuffled input order must be untouched.
    expect(visibleNames()).toEqual(['Charlie', 'Alpha', 'Bravo']);
  });
});
