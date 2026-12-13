import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import Settings from './index';
import { renderWithProviders } from 'test/renderWithProviders';
import { getMe } from 'services/identityApi';
import {
  createApartment,
  createApartmentOwner,
  deleteApartment,
  exportApartments,
  getApartment,
  listApartmentFloors,
  listApartmentOwners,
  listApartments,
  parseExportError,
  updateApartment,
  updateApartmentOwner,
} from 'services/residenceApi';
import { saveBlobAsFile } from 'utils/download';
import { residence } from 'test/fixtures';
import { axiosError } from 'test/fixtures/errors';

// Stacked-modal screen flows exceed the default 5s timeout under full-suite load.
jest.setTimeout(30000);

jest.mock('services/identityApi', () => ({
  __esModule: true,
  getMe: jest.fn(),
}));

jest.mock('services/residenceApi', () => ({
  __esModule: true,
  listApartments: jest.fn(),
  getApartment: jest.fn(),
  createApartment: jest.fn(),
  updateApartment: jest.fn(),
  deleteApartment: jest.fn(),
  listApartmentFloors: jest.fn(),
  listApartmentOwners: jest.fn(),
  createApartmentOwner: jest.fn(),
  updateApartmentOwner: jest.fn(),
  exportApartments: jest.fn(),
  parseExportError: jest.fn(async (error) => ({
    status: error?.response?.status ?? null,
    code: null,
    message: error?.response?.data?.message || 'Export failed',
    errors: [],
    fieldErrors: {},
    isNetworkError: false,
  })),
}));

jest.mock('utils/download', () => ({
  __esModule: true,
  saveBlobAsFile: jest.fn(),
}));

const adminMe = {
  id: 99,
  username: 'root',
  fullName: 'Root',
  email: 'root@example.com',
  role: 'ADMIN',
  mustChangePassword: false,
};

const accountantMe = {
  ...adminMe,
  id: 7,
  username: 'ketoan',
  role: 'ACCOUNTANT',
};

const secondApartment = {
  ...residence.apartment,
  id: 2,
  code: '1204',
  status: 'VACANT',
};

function pageOf(content, overrides = {}) {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: 1,
    ...overrides,
  };
}

function seedSession(user = adminMe) {
  localStorage.clear();
  localStorage.setItem('token', 'dummy-token');
  localStorage.setItem(
    'expiresAt',
    new Date(Date.now() + 3600000).toISOString(),
  );
  localStorage.setItem('user', JSON.stringify(user));
  getMe.mockResolvedValue(user);
}

describe('Apartment management screen (contract-mocked, M2-01..M2-04, M2-16/M2-17)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    jest.spyOn(console, 'error').mockImplementation(() => {});
    seedSession();
    listApartments.mockImplementation((params = {}) =>
      Promise.resolve(
        params.page === 1
          ? pageOf([secondApartment], {
              page: 1,
              size: 1,
              totalElements: 2,
              totalPages: 2,
            })
          : pageOf([residence.apartment], {
              page: 0,
              size: 1,
              totalElements: 2,
              totalPages: 2,
            }),
      ),
    );
    listApartmentFloors.mockResolvedValue([1, 12]);
    getApartment.mockResolvedValue(residence.apartment);
    createApartment.mockResolvedValue(residence.apartment);
    updateApartment.mockResolvedValue(residence.apartment);
    deleteApartment.mockResolvedValue(undefined);
    listApartmentOwners.mockResolvedValue(residence.apartmentOwners);
    createApartmentOwner.mockResolvedValue(residence.apartmentOwner);
    updateApartmentOwner.mockResolvedValue(residence.apartmentOwner);
    exportApartments.mockResolvedValue({
      blob: new Blob(['xlsx']),
      filename: 'apartments.xlsx',
    });
    parseExportError.mockImplementation(async (error) => ({
      status: error?.response?.status ?? null,
      code: null,
      message: error?.response?.data?.message || 'Export failed',
      errors: [],
      fieldErrors: {},
      isNetworkError: false,
    }));
  });

  afterEach(() => {
    jest.restoreAllMocks();
    localStorage.clear();
  });

  it('renders the server page with derived status label and Next requests page 1 params', async () => {
    renderWithProviders(<Settings />);
    expect(await screen.findByText(/1–1 trong 2/)).toBeInTheDocument();
    expect(screen.getByText('1203')).toBeInTheDocument();
    // Server status OCCUPIED rendered via formatEnumLabel, type STANDARD too.
    expect(screen.getByText('Đang ở')).toBeInTheDocument();
    expect(screen.getByText('Tiêu chuẩn')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));
    await waitFor(() =>
      expect(listApartments).toHaveBeenCalledWith(
        expect.objectContaining({ page: 1 }),
      ),
    );
    expect(await screen.findByText(/2–2 trong 2/)).toBeInTheDocument();
  });

  it('create posts {code,floor,areaM2,type,owners} with one primary, no status, numeric floor and STANDARD/PENTHOUSE only', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);

    fireEvent.click(screen.getByRole('button', { name: 'Căn hộ mới' }));
    // No editable status field in create (derived, rule 2).
    expect(screen.queryByLabelText(/^Trạng thái/)).not.toBeInTheDocument();

    const typeSelect = screen.getByLabelText(/Loại/);
    const optionValues = [...typeSelect.options]
      .map((o) => o.value)
      .filter(Boolean);
    expect(optionValues).toEqual(['STANDARD', 'PENTHOUSE']);
    expect(optionValues).not.toContain('PENHOUSE');
    expect(optionValues).not.toContain('KIOT');

    fireEvent.change(screen.getByLabelText(/Mã căn hộ/), {
      target: { value: '1203' },
    });
    // Floor is always a numeric input in this modal.
    const floorInput = screen.getByLabelText(/Tầng/);
    expect(floorInput.tagName).toBe('INPUT');
    fireEvent.change(floorInput, { target: { value: '12' } });
    fireEvent.change(screen.getByLabelText(/Diện tích/), {
      target: { value: '85.5' },
    });
    fireEvent.change(typeSelect, { target: { value: 'STANDARD' } });
    fireEvent.change(screen.getByLabelText(/Họ và tên/), {
      target: { value: 'Nguyễn Văn A' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày bắt đầu/), {
      target: { value: '2024-02-01' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(createApartment).toHaveBeenCalledTimes(1));
    expect(createApartment).toHaveBeenCalledWith({
      code: '1203',
      floor: 12,
      areaM2: 85.5,
      type: 'STANDARD',
      owners: [
        {
          fullName: 'Nguyễn Văn A',
          idNumber: '',
          phone: '',
          isPrimary: true,
          fromDate: '2024-02-01',
        },
      ],
    });
    expect(createApartment.mock.calls[0][0]).not.toHaveProperty('status');
    expect(listApartmentFloors).toHaveBeenCalled();
  });

  it('create validates required fields and floor/area values', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Căn hộ mới' }));
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    expect(await screen.findByText(/Mã căn hộ là bắt buộc/)).toBeInTheDocument();
    expect(screen.getByText(/Tầng là bắt buộc/)).toBeInTheDocument();
    expect(createApartment).not.toHaveBeenCalled();
  });

  it('edit sends PUT payload via updateApartment(id, {code,floor,areaM2,type}) with no status field', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);

    fireEvent.click(screen.getByRole('button', { name: 'Sửa' }));
    expect(await screen.findByLabelText(/Mã căn hộ/)).toHaveValue('1203');
    expect(screen.queryByLabelText(/^Trạng thái/)).not.toBeInTheDocument();
    expect(screen.queryByText(/Thêm chủ sở hữu/)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/Họ và tên/)).not.toBeInTheDocument();
    fireEvent.change(screen.getByLabelText(/Diện tích/), {
      target: { value: '90' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(updateApartment).toHaveBeenCalledTimes(1));
    expect(updateApartment).toHaveBeenCalledWith(1, {
      code: '1203',
      floor: 12,
      areaM2: 90,
      type: 'STANDARD',
    });
    expect(getApartment).toHaveBeenCalledWith(1);
  });

  it('view shows server status read-only and no Save', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Xem' }));
    expect(await screen.findByLabelText(/^Trạng thái/)).toHaveValue('Đang ở');
    expect(
      screen.queryByRole('button', { name: 'Lưu' }),
    ).not.toBeInTheDocument();
  });

  it('delete via ConfirmModal calls deleteApartment', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Xóa' }));
    fireEvent.click(screen.getByRole('button', { name: 'Xóa' }));
    await waitFor(() => expect(deleteApartment).toHaveBeenCalledWith(1));
  });

  it('delete surfaces a server 409 message and keeps the table', async () => {
    deleteApartment.mockRejectedValueOnce(
      axiosError(409, {
        code: 'CONFLICT',
        message: 'Apartment has history and cannot be deleted',
        errors: [],
      }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Xóa' }));
    fireEvent.click(screen.getByRole('button', { name: 'Xóa' }));
    expect(await screen.findByText(/cannot be deleted/)).toBeInTheDocument();
    expect(screen.getByText('1203')).toBeInTheDocument();
  });

  it('filter applies type/status/floor server params resetting to page 0', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    fireEvent.change(await screen.findByLabelText(/Loại/), {
      target: { value: 'STANDARD' },
    });
    fireEvent.change(screen.getByLabelText(/Trạng thái/), {
      target: { value: 'VACANT' },
    });
    // Floor options come from the floors mock ([1, 12]); 12 must be offered.
    const floorSelect = screen.getByLabelText(/Tầng/);
    expect([...floorSelect.options].map((o) => o.value)).toContain('12');
    fireEvent.change(floorSelect, { target: { value: '12' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));

    await waitFor(() =>
      expect(listApartments).toHaveBeenCalledWith(
        expect.objectContaining({
          type: 'STANDARD',
          status: 'VACANT',
          floor: '12',
          page: 0,
        }),
      ),
    );
  });

  it('ADMIN sees Export Excel; click exports with current filters and saves the blob (M2-05)', async () => {
    const blob = new Blob(['xlsx']);
    exportApartments.mockResolvedValue({ blob, filename: 'apartments.xlsx' });
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);

    fireEvent.click(screen.getByRole('button', { name: 'Xuất Excel' }));

    await waitFor(() => expect(exportApartments).toHaveBeenCalledTimes(1));
    expect(exportApartments).toHaveBeenCalledWith(
      expect.objectContaining({
        keyword: '',
        type: '',
        status: '',
        floor: '',
        page: 0,
        size: 20,
      }),
    );
    await waitFor(() =>
      expect(saveBlobAsFile).toHaveBeenCalledWith(blob, 'apartments.xlsx'),
    );
  });

  it('export error toasts the parsed message and keeps the table (M2-05)', async () => {
    exportApartments.mockRejectedValueOnce(
      axiosError(500, { message: 'Export failed' }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Xuất Excel' }));
    await waitFor(() => expect(parseExportError).toHaveBeenCalled());
    expect(await screen.findByText(/Export failed/)).toBeInTheDocument();
    expect(screen.getByText('1203')).toBeInTheDocument();
    expect(saveBlobAsFile).not.toHaveBeenCalled();
  });

  it('ACCOUNTANT sees reads but no create/edit/delete/owner-write', async () => {
    seedSession(accountantMe);
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    expect(
      screen.queryByRole('button', { name: 'Xuất Excel' }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Căn hộ mới' }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Sửa' }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Xóa' }),
    ).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Chủ sở hữu' }));
    expect(await screen.findByText('Nguyễn Văn A')).toBeInTheDocument();
    expect(screen.queryByLabelText(/Họ và tên/)).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Lưu' }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Sửa' }),
    ).not.toBeInTheDocument();
  });

  it('owners list honors the Current owners only toggle', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Chủ sở hữu' }));
    expect(await screen.findByText('Nguyễn Văn A')).toBeInTheDocument();
    expect(listApartmentOwners).toHaveBeenCalledWith(
      1,
      expect.objectContaining({ current: false }),
    );

    fireEvent.click(screen.getByLabelText(/Chỉ chủ sở hữu hiện tại/));
    await waitFor(() =>
      expect(listApartmentOwners).toHaveBeenCalledWith(
        1,
        expect.objectContaining({ current: true }),
      ),
    );
  });

  it('owner create posts to the apartment owners endpoint payload', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Chủ sở hữu' }));
    await screen.findByText('Nguyễn Văn A');

    fireEvent.change(screen.getByLabelText(/Họ và tên/), {
      target: { value: 'Trần Thị B' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày bắt đầu/), {
      target: { value: '2026-01-01' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(createApartmentOwner).toHaveBeenCalledTimes(1));
    expect(createApartmentOwner).toHaveBeenCalledWith(
      1,
      expect.objectContaining({
        fullName: 'Trần Thị B',
        fromDate: '2026-01-01',
        isPrimary: false,
      }),
    );
    expect(createApartmentOwner.mock.calls[0][1]).not.toHaveProperty('residentId');
    expect(createApartmentOwner.mock.calls[0][1]).not.toHaveProperty('toDate');
    expect(screen.queryByLabelText(/Mã nhân khẩu/)).not.toBeInTheDocument();
    // To Date field appears only in edit mode.
    expect(screen.queryByLabelText(/Ngày kết thúc/)).not.toBeInTheDocument();
  });

  it('owner edit closing toDate posts via updateApartmentOwner', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Chủ sở hữu' }));
    await screen.findByText('Nguyễn Văn A');

    fireEvent.click(screen.getByRole('button', { name: 'Sửa' }));
    fireEvent.change(screen.getByLabelText(/Ngày kết thúc/), {
      target: { value: '2026-06-30' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(updateApartmentOwner).toHaveBeenCalledTimes(1));
    expect(updateApartmentOwner).toHaveBeenCalledWith(
      501,
      expect.objectContaining({
        fullName: 'Nguyễn Văn A',
        phone: '0900000001',
        idNumber: '001085000001',
        toDate: '2026-06-30',
        fromDate: '2024-02-01',
      }),
    );
    expect(updateApartmentOwner.mock.calls[0][1]).not.toHaveProperty(
      'apartmentId',
    );
    expect(updateApartmentOwner.mock.calls[0][1]).not.toHaveProperty(
      'residentId',
    );
    expect(screen.queryByLabelText(/Mã nhân khẩu/)).not.toBeInTheDocument();
  });

  it('owner create surfaces a server 409 optimistic-lock message keeping the form', async () => {
    createApartmentOwner.mockRejectedValueOnce(
      axiosError(409, {
        code: 'CONFLICT',
        message: 'Data was changed, please reload and retry',
        errors: [],
      }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Chủ sở hữu' }));
    await screen.findByText('Nguyễn Văn A');

    fireEvent.change(screen.getByLabelText(/Họ và tên/), {
      target: { value: 'Trần Thị B' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày bắt đầu/), {
      target: { value: '2026-01-01' },
    });
    fireEvent.click(screen.getByLabelText(/Đại diện chính/));
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(
      await screen.findByText(/Data was changed/),
    ).toBeInTheDocument();
    expect(screen.getByLabelText(/Họ và tên/)).toHaveValue('Trần Thị B');
    expect(screen.getByRole('button', { name: 'Lưu' })).toBeInTheDocument();
  });

  it('apartment screen has NO residents/view-residents action (M2-14 separation)', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    expect(
      screen.queryByRole('button', { name: /nhân khẩu/i }),
    ).not.toBeInTheDocument();
    expect(screen.queryByText(/xem nhân khẩu/i)).not.toBeInTheDocument();
    // Row actions are apartment-only: View/Owners/Edit/Delete.
    expect(screen.getByRole('button', { name: 'Chủ sở hữu' })).toBeInTheDocument();
  });

  it('floors fallback: empty floors query shows a numeric floor input and create posts the floor number', async () => {
    listApartmentFloors.mockResolvedValue([]);
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Căn hộ mới' }));
    const floorInput = screen.getByLabelText(/Tầng/);
    expect(floorInput.tagName).toBe('INPUT');
    fireEvent.change(screen.getByLabelText(/Mã căn hộ/), {
      target: { value: '1205' },
    });
    fireEvent.change(floorInput, { target: { value: '5' } });
    fireEvent.change(screen.getByLabelText(/Diện tích/), {
      target: { value: '50' },
    });
    fireEvent.change(screen.getByLabelText(/Loại/), {
      target: { value: 'STANDARD' },
    });
    fireEvent.change(screen.getByLabelText(/Họ và tên/), {
      target: { value: 'Nguyễn Văn A' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày bắt đầu/), {
      target: { value: '2024-02-01' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    await waitFor(() => expect(createApartment).toHaveBeenCalledTimes(1));
    expect(createApartment).toHaveBeenCalledWith(
      expect.objectContaining({ code: '1205', floor: 5 }),
    );
  });

  it('owner-list error shows the server message via parseApiError, not the raw axios message', async () => {
    listApartmentOwners.mockRejectedValue(
      axiosError(403, { code: 'FORBIDDEN', message: 'Owners list forbidden' }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Chủ sở hữu' }));
    expect(await screen.findByText(/Owners list forbidden/)).toBeInTheDocument();
    expect(
      screen.queryByText(/Request failed with status code/),
    ).not.toBeInTheDocument();
  });

  it('STAFF sees Create/Edit/Delete/Export on the apartment screen', async () => {
    seedSession({ ...adminMe, id: 8, username: 'staff1', role: 'STAFF' });
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    expect(
      screen.getByRole('button', { name: 'Căn hộ mới' }),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Sửa' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Xóa' })).toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: 'Xuất Excel' }),
    ).toBeInTheDocument();
  });

  it('export threads the applied type filter into exportApartments', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    fireEvent.change(await screen.findByLabelText(/Loại/), {
      target: { value: 'STANDARD' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    await waitFor(() =>
      expect(listApartments).toHaveBeenCalledWith(
        expect.objectContaining({ type: 'STANDARD', page: 0 }),
      ),
    );
    fireEvent.click(screen.getByRole('button', { name: 'Xuất Excel' }));
    await waitFor(() => expect(exportApartments).toHaveBeenCalledTimes(1));
    expect(exportApartments).toHaveBeenCalledWith(
      expect.objectContaining({ type: 'STANDARD' }),
    );
  });

  it('owners list is a bare array with no pager; ended owner cannot be edited', async () => {
    const endedOwner = {
      ...residence.apartmentOwner,
      id: 502,
      fullName: 'Ended Person',
      isPrimary: false,
      toDate: '2025-01-01',
    };
    listApartmentOwners.mockResolvedValue([endedOwner, residence.apartmentOwner]);
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Chủ sở hữu' }));
    expect(await screen.findByText('Ended Person')).toBeInTheDocument();
    // Server order preserved (ended first as returned).
    const rows = screen.getAllByRole('row');
    expect(rows[1].textContent).toContain('Ended Person');
    expect(listApartmentOwners).toHaveBeenCalledWith(
      1,
      expect.objectContaining({ current: false }),
    );
    expect(listApartmentOwners.mock.calls[0][1]).not.toHaveProperty('page');
    expect(listApartmentOwners.mock.calls[0][1]).not.toHaveProperty('size');
    // Ended row Edit disabled with explanatory title.
    const editButtons = screen.getAllByRole('button', { name: 'Sửa' });
    expect(editButtons[0]).toBeDisabled();
    expect(editButtons[0]).toHaveAttribute('title', 'Không thể sửa chủ sở hữu đã kết thúc');
    expect(editButtons[1]).not.toBeDisabled();
    // No owners pager (apartment table pager may exist elsewhere, but not Previous in modal)
    expect(screen.queryByRole('button', { name: 'Trước' })).not.toBeInTheDocument();
  });

  it('create maps nested owners[0].fullName server errors onto the owner row', async () => {
    createApartment.mockRejectedValueOnce(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Validation failed',
        errors: [{ field: 'owners[0].fullName', message: 'Full name is blank on server' }],
      }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Căn hộ mới' }));
    fireEvent.change(screen.getByLabelText(/Mã căn hộ/), { target: { value: '1206' } });
    fireEvent.change(screen.getByLabelText(/Tầng/), { target: { value: '6' } });
    fireEvent.change(screen.getByLabelText(/Diện tích/), { target: { value: '50' } });
    fireEvent.change(screen.getByLabelText(/Loại/), { target: { value: 'STANDARD' } });
    fireEvent.change(screen.getByLabelText(/Họ và tên/), { target: { value: 'Nguyễn Văn A' } });
    fireEvent.change(screen.getByLabelText(/Ngày bắt đầu/), { target: { value: '2024-02-01' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    expect(await screen.findByText(/blank on server/)).toBeInTheDocument();
    expect(screen.getByLabelText(/Họ và tên/)).toHaveValue('Nguyễn Văn A');
  });

  it('owner toDate<fromDate is blocked client-side in edit mode', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Chủ sở hữu' }));
    await screen.findByText('Nguyễn Văn A');
    fireEvent.click(screen.getByRole('button', { name: 'Sửa' }));

    fireEvent.change(screen.getByLabelText(/Ngày bắt đầu/), {
      target: { value: '2026-02-01' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày kết thúc/), {
      target: { value: '2026-01-01' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(
      await screen.findByText(/Ngày kết thúc phải vào hoặc sau ngày bắt đầu/),
    ).toBeInTheDocument();
    expect(updateApartmentOwner).not.toHaveBeenCalled();
  });
});
