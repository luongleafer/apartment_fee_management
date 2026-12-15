import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { axiosError } from 'test/fixtures/errors';
import { renderWithProviders } from 'test/renderWithProviders';
import ServerTable, { toFormError } from './ServerTable';

describe('toFormError', () => {
  it('keeps legacy behaviour without a predicate (message null when fields exist)', () => {
    const result = toFormError(axiosError(400, {
      code: 'VALIDATION_ERROR',
      message: 'Dữ liệu không hợp lệ',
      errors: [{ field: 'head.idNumber', message: 'CCCD phải gồm đúng 12 chữ số' }],
    }));
    expect(result.fieldErrors).toEqual({ 'head.idNumber': 'CCCD phải gồm đúng 12 chữ số' });
    expect(result.message).toBeNull();
  });

  it('surfaces the summary when an errors[] entry is unmapped', () => {
    const result = toFormError(axiosError(400, {
      code: 'VALIDATION_ERROR',
      message: 'Dữ liệu không hợp lệ',
      errors: [
        { field: 'head.idNumber', message: 'CCCD phải gồm đúng 12 chữ số' },
        { field: 'something.unknown', message: 'Lỗi không rõ' },
      ],
    }), (field) => field === 'head.idNumber');
    expect(result.message).toBe('Dữ liệu không hợp lệ');
  });

  it('suppresses the summary when every entry is mapped', () => {
    const result = toFormError(axiosError(400, {
      code: 'VALIDATION_ERROR',
      message: 'Dữ liệu không hợp lệ',
      errors: [{ field: 'head.idNumber', message: 'CCCD phải gồm đúng 12 chữ số' }],
    }), () => true);
    expect(result.message).toBeNull();
  });
});

describe('ServerTable pagination', () => {
  const baseProps = {
    title: 'Danh sách',
    columnsConfig: [{ Header: 'Tên', accessor: 'name' }],
    tableData: [{ id: 1, name: 'Bản ghi 1' }],
    pageMeta: { page: 0, size: 20, totalElements: 60, totalPages: 3 },
  };

  it('with only onPageChange renders no search box and calls onPageChange', () => {
    const onPageChange = jest.fn();
    renderWithProviders(<ServerTable {...baseProps} onPageChange={onPageChange} />);
    expect(screen.queryByRole('textbox')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    expect(onPageChange).toHaveBeenCalledWith(1);
    fireEvent.click(screen.getByRole('button', { name: 'Trang 3' }));
    expect(onPageChange).toHaveBeenCalledWith(2);
  });

  it('with both props, pagination calls onPageChange and not onSearch', () => {
    const onSearch = jest.fn();
    const onPageChange = jest.fn();
    renderWithProviders(
      <ServerTable {...baseProps} onSearch={onSearch} onPageChange={onPageChange} />,
    );
    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    expect(onPageChange).toHaveBeenCalledWith(1);
    expect(onSearch).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Trang 3' }));
    expect(onPageChange).toHaveBeenCalledWith(2);
    expect(onSearch).not.toHaveBeenCalled();
  });

  it('with only onSearch still calls onSearch({ page }) on pagination', () => {
    const onSearch = jest.fn();
    renderWithProviders(<ServerTable {...baseProps} onSearch={onSearch} />);
    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    expect(onSearch).toHaveBeenCalledWith({ page: 1 });
  });
});
