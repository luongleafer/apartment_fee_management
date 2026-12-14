import React from 'react';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import Settings from './index';
import { renderWithProviders } from 'test/renderWithProviders';
import { getMe } from 'services/identityApi';
import {
  createHousehold,
  createResidenceChange,
  createResident,
  createTempAbsence,
  exportResidents,
  getHousehold,
  getResident,
  listHouseholds,
  listResidenceChanges,
  listResidents,
  listTempAbsences,
  listTempResidences,
  moveOutHousehold,
  parseExportError,
} from 'services/residenceApi';
import { saveBlobAsFile } from 'utils/download';
import { residence } from 'test/fixtures';
import { axiosError } from 'test/fixtures/errors';

// Stacked-modal screen flows exceed the default 5s timeout under full-suite load.
jest.setTimeout(20000);

jest.mock('services/identityApi', () => ({
  __esModule: true,
  getMe: jest.fn(),
}));

jest.mock('services/residenceApi', () => ({
  __esModule: true,
  listHouseholds: jest.fn(),
  getHousehold: jest.fn(),
  createHousehold: jest.fn(),
  updateHousehold: jest.fn(),
  moveOutHousehold: jest.fn(),
  listResidents: jest.fn(),
  getResident: jest.fn(),
  createResident: jest.fn(),
  updateResident: jest.fn(),
  listResidenceChanges: jest.fn(),
  createResidenceChange: jest.fn(),
  listTempResidences: jest.fn(),
  createTempResidence: jest.fn(),
  listTempAbsences: jest.fn(),
  createTempAbsence: jest.fn(),
  exportResidents: jest.fn(),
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

const accountantMe = { ...adminMe, id: 7, username: 'ketoan', role: 'ACCOUNTANT' };
const staffMe = { ...adminMe, id: 8, username: 'nhanvien', role: 'STAFF' };

const secondHousehold = { ...residence.household, id: 13, apartmentId: 2 };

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

describe('Residence management screen (contract-mocked, M2-06..M2-12)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    jest.spyOn(console, 'error').mockImplementation(() => {});
    seedSession();
    listHouseholds.mockImplementation((params = {}) =>
      Promise.resolve(
        params.page === 1
          ? pageOf([secondHousehold], { page: 1, size: 1, totalElements: 2, totalPages: 2 })
          : pageOf([residence.household], { page: 0, size: 1, totalElements: 2, totalPages: 2 }),
      ),
    );
    listResidents.mockResolvedValue(pageOf([residence.resident]));
    listTempResidences.mockResolvedValue(residence.tempResidencePage);
    listTempAbsences.mockResolvedValue(residence.tempAbsencePage);
    getHousehold.mockResolvedValue(residence.householdDetail);
    getResident.mockResolvedValue(residence.resident);
    listResidenceChanges.mockResolvedValue([residence.residenceChange]);
    createHousehold.mockResolvedValue(residence.household);
    moveOutHousehold.mockResolvedValue({});
    createResident.mockResolvedValue(residence.resident);
    createResidenceChange.mockResolvedValue(residence.residenceChange);
    createTempAbsence.mockResolvedValue(residence.tempAbsence);
    exportResidents.mockResolvedValue({
      blob: new Blob(['xlsx']),
      filename: 'residents.xlsx',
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

  it('renders the server household page and Next requests page 1 params', async () => {
    renderWithProviders(<Settings />);
    expect(await screen.findByText(/1–1 trong 2/)).toBeInTheDocument();
    expect(screen.getByText('01/02/2024')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Sau' }));

    await waitFor(() =>
      expect(listHouseholds).toHaveBeenCalledWith(
        expect.objectContaining({ page: 1 }),
      ),
    );
    expect(await screen.findByText(/2–2 trong 2/)).toBeInTheDocument();
  });

  it('creates a household with the head resident in the same payload', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);

    fireEvent.click(screen.getByRole('button', { name: 'Hộ gia đình mới' }));
    fireEvent.change(screen.getByLabelText(/Mã căn hộ/), {
      target: { value: '1' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày chuyển đến/), {
      target: { value: '2024-02-01' },
    });
    fireEvent.change(screen.getByLabelText(/Họ và tên chủ hộ/), {
      target: { value: 'Nguyễn Văn A' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày sinh của chủ hộ/), {
      target: { value: '1985-05-20' },
    });
    fireEvent.change(screen.getByLabelText(/Giới tính của chủ hộ/), {
      target: { value: 'MALE' },
    });
    fireEvent.change(screen.getByLabelText(/Số CCCD\/Định danh của chủ hộ/), {
      target: { value: '001085000001' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(createHousehold).toHaveBeenCalledTimes(1));
    expect(createHousehold).toHaveBeenCalledWith({
      apartmentId: '1',
      moveInDate: '2024-02-01',
      head: {
        fullName: 'Nguyễn Văn A',
        dateOfBirth: '1985-05-20',
        gender: 'MALE',
        idNumber: '001085000001',
        residenceType: 'PERMANENT',
      },
    });
  });

  it('move-out posts {moveOutDate} from the confirm modal', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);

    fireEvent.click(screen.getByRole('button', { name: 'Chuyển đi' }));
    fireEvent.change(screen.getByLabelText(/Ngày chuyển đi/), {
      target: { value: '2026-06-30' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Xác nhận chuyển đi' }));

    await waitFor(() => expect(moveOutHousehold).toHaveBeenCalledTimes(1));
    expect(moveOutHousehold).toHaveBeenCalledWith(12, {
      moveOutDate: '2026-06-30',
    });
  });

  it('creates a resident under the selected household via POST /households/{id}/residents', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);

    fireEvent.click(screen.getByRole('tab', { name: 'Nhân khẩu' }));
    fireEvent.click(screen.getByRole('button', { name: 'Nhân khẩu mới' }));
    fireEvent.change(screen.getByLabelText(/Họ và tên/), {
      target: { value: 'Nguyễn Văn B' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày sinh/), {
      target: { value: '2015-05-20' },
    });
    fireEvent.change(screen.getByLabelText(/Giới tính/), {
      target: { value: 'MALE' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    await waitFor(() => expect(createResident).toHaveBeenCalledTimes(1));
    expect(createResident).toHaveBeenCalledWith(12, {
      fullName: 'Nguyễn Văn B',
      dateOfBirth: '2015-05-20',
      gender: 'MALE',
      idNumber: '',
      relationToHead: 'CHILD',
      residenceType: 'PERMANENT',
      changeType: 'BIRTH',
    });
  });

  async function openResidentDetail() {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('tab', { name: 'Nhân khẩu' }));
    expect((await screen.findAllByText('Nguyễn Văn A')).length).toBeGreaterThan(0);
    fireEvent.click(screen.getAllByRole('button', { name: 'Xem' })[0]);
    // Resident detail shows the change history (TRANSFER labelled).
    expect(await screen.findByText(/Chuyển hộ/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Thêm thay đổi' }));
    expect(await screen.findByLabelText(/Loại thay đổi/)).toBeInTheDocument();
  }

  it('change modal validates TRANSFER fields and posts the change', async () => {
    await openResidentDetail();
    fireEvent.change(screen.getByLabelText(/Loại thay đổi/), {
      target: { value: 'TRANSFER' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày thay đổi/), {
      target: { value: '2026-03-01' },
    });
    // The resident-detail modal underneath also has a Relation select; the
    // change modal is rendered last.
    const relationSelects = screen.getAllByLabelText(/Quan hệ với chủ hộ/);
    fireEvent.change(relationSelects[relationSelects.length - 1], {
      target: { value: 'CHILD_IN_LAW' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    expect(
      await screen.findByText(/Hộ gia đình đích là bắt buộc/),
    ).toBeInTheDocument();
    expect(createResidenceChange).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText(/Mã hộ gia đình đích/), {
      target: { value: '13' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    await waitFor(() => expect(createResidenceChange).toHaveBeenCalledTimes(1));
    expect(createResidenceChange).toHaveBeenCalledWith(
      101,
      expect.objectContaining({
        type: 'TRANSFER',
        toHouseholdId: 13,
        relationToHead: 'CHILD_IN_LAW',
        changeDate: '2026-03-01',
      }),
    );
    expect(createResidenceChange.mock.calls[0][1]).not.toHaveProperty('householdId');
    expect(createResidenceChange.mock.calls[0][1]).not.toHaveProperty('fromHouseholdId');

  });

  it('change modal HEAD_CHANGE: posts against the NEW head with relations for remaining members (incl. old head)', async () => {
    // Detail opened for current head 101; NEW contract: path id = new head.
    await openResidentDetail();
    fireEvent.change(screen.getByLabelText(/Loại thay đổi/), {
      target: { value: 'HEAD_CHANGE' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày thay đổi/), {
      target: { value: '2026-03-02' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    expect(
      await screen.findByText(/Chủ hộ mới là bắt buộc/),
    ).toBeInTheDocument();
    expect(createResidenceChange).not.toHaveBeenCalled();

    // New-head selector: ACTIVE members except current head (102 Trần Thị B).
    fireEvent.change(screen.getByLabelText(/Chủ hộ mới/), {
      target: { value: '102' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Thêm quan hệ' }));
    // Relations cover remaining members except the new head: old head 101.
    fireEvent.change(screen.getByLabelText(/Nhân khẩu 1/), {
      target: { value: '101' },
    });
    fireEvent.change(screen.getByLabelText(/Quan hệ 1/), {
      target: { value: 'SPOUSE' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    await waitFor(() => expect(createResidenceChange).toHaveBeenCalledTimes(1));
    expect(createResidenceChange).toHaveBeenLastCalledWith(
      102,
      expect.objectContaining({
        type: 'HEAD_CHANGE',
        relations: [{ residentId: 101, relationToHead: 'SPOUSE' }],
        changeDate: '2026-03-02',
      }),
    );
    expect(createResidenceChange.mock.calls[0][1]).not.toHaveProperty('previousHeadId');
  });

  it('temp absence blocks toDate<fromDate client-side and surfaces 409 keeping the form', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);

    fireEvent.click(screen.getByRole('tab', { name: 'Tạm trú/tạm vắng' }));
    fireEvent.click(screen.getByRole('button', { name: 'Tạm vắng' }));
    fireEvent.click(screen.getByRole('button', { name: 'Tạm vắng mới' }));
    fireEvent.change(screen.getByLabelText(/Mã nhân khẩu/), {
      target: { value: '101' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày bắt đầu/), {
      target: { value: '2026-02-15' },
    });
    fireEvent.change(screen.getByLabelText(/Ngày kết thúc/), {
      target: { value: '2026-02-01' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(
      await screen.findByText(/Ngày kết thúc phải vào hoặc sau ngày bắt đầu/),
    ).toBeInTheDocument();
    expect(createTempAbsence).not.toHaveBeenCalled();

    createTempAbsence.mockRejectedValueOnce(
      axiosError(409, {
        code: 'CONFLICT',
        message: 'Temp absence overlaps an existing absence',
        errors: [],
      }),
    );
    fireEvent.change(screen.getByLabelText(/Ngày kết thúc/), {
      target: { value: '2026-02-20' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(
      await screen.findByText(/Temp absence overlaps/),
    ).toBeInTheDocument();
    // Form kept open with its values.
    expect(screen.getByLabelText(/Mã nhân khẩu/)).toHaveValue(101);
    expect(screen.getByRole('button', { name: 'Lưu' })).toBeInTheDocument();
  });

  it('active household (moveOutDate null) renders an empty move-out in list and detail (M2-15 one-active-household)', async () => {
    renderWithProviders(<Settings />);
    expect(await screen.findByText(/1–1 trong 2/)).toBeInTheDocument();
    // Active household: move-out cell is the em-dash placeholder, not a date.
    expect(screen.getByText('—')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Xem' }));
    expect(await screen.findByText(/Ngày chuyển đến: 01\/02\/2024/)).toBeInTheDocument();
    expect(await screen.findByText(/Ngày chuyển đi: —/)).toBeInTheDocument();
    expect(screen.getByText(/Chủ hộ: Nguyễn Văn A/)).toBeInTheDocument();
    expect(screen.getByText(/Số nhân khẩu đang ở: 3/)).toBeInTheDocument();
  });

  it('household create surfaces a 409 active-apartment conflict keeping the form (M2-15)', async () => {
    createHousehold.mockRejectedValueOnce(
      axiosError(409, {
        code: 'CONFLICT',
        message: 'Apartment already has an active household',
        errors: [],
      }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);

    fireEvent.click(screen.getByRole('button', { name: 'Hộ gia đình mới' }));
    fireEvent.change(screen.getByLabelText(/Mã căn hộ/), { target: { value: '1' } });
    fireEvent.change(screen.getByLabelText(/Ngày chuyển đến/), { target: { value: '2024-02-01' } });
    fireEvent.change(screen.getByLabelText(/Họ và tên chủ hộ/), { target: { value: 'Nguyễn Văn A' } });
    fireEvent.change(screen.getByLabelText(/Ngày sinh của chủ hộ/), { target: { value: '1985-05-20' } });
    fireEvent.change(screen.getByLabelText(/Giới tính của chủ hộ/), { target: { value: 'MALE' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));

    expect(await screen.findByText(/already has an active household/)).toBeInTheDocument();
    expect(screen.getByLabelText(/Mã căn hộ/)).toHaveValue(1);
    expect(screen.getByRole('button', { name: 'Lưu' })).toBeInTheDocument();
  });

  it('resident change history is append-only: rows render with no edit/delete controls (M2-15)', async () => {
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('tab', { name: 'Nhân khẩu' }));
    expect((await screen.findAllByText('Nguyễn Văn A')).length).toBeGreaterThan(0);
    fireEvent.click(screen.getAllByRole('button', { name: 'Xem' })[0]);
    expect(await screen.findByText(/Thay đổi cư trú/)).toBeInTheDocument();
    expect(screen.getByText(/Chuyển hộ/)).toBeInTheDocument();
    // recordedBy {id, fullName} is rendered in the history row.
    expect(screen.getByText(/Nguyễn Thị Thu/)).toBeInTheDocument();
    // The only write affordance on the detail is adding a new change; the
    // recorded history rows themselves have no edit/delete controls.
    expect(screen.queryByRole('button', { name: /delete/i })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Thêm thay đổi' })).toBeInTheDocument();
  });

  it('STAFF sees Residents Export Excel; click exports with resident params and saves the blob (M2-13)', async () => {
    seedSession(staffMe);
    const blob = new Blob(['xlsx']);
    exportResidents.mockResolvedValue({ blob, filename: 'residents.xlsx' });
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('tab', { name: 'Nhân khẩu' }));
    expect((await screen.findAllByText('Nguyễn Văn A')).length).toBeGreaterThan(0);

    fireEvent.click(screen.getByRole('button', { name: 'Xuất Excel' }));

    await waitFor(() => expect(exportResidents).toHaveBeenCalledTimes(1));
    expect(exportResidents).toHaveBeenCalledWith(
      expect.objectContaining({
        keyword: '',
        householdId: '',
        apartmentId: '',
        status: '',
        residenceType: '',
        page: 0,
        size: 20,
      }),
    );
    await waitFor(() => expect(saveBlobAsFile).toHaveBeenCalledWith(blob, 'residents.xlsx'));
  });

  it('resident export error toasts the parsed message and keeps the list (M2-13)', async () => {
    exportResidents.mockRejectedValueOnce(axiosError(500, { message: 'Resident export failed' }));
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('tab', { name: 'Nhân khẩu' }));
    expect((await screen.findAllByText('Nguyễn Văn A')).length).toBeGreaterThan(0);
    fireEvent.click(screen.getByRole('button', { name: 'Xuất Excel' }));
    await waitFor(() => expect(parseExportError).toHaveBeenCalled());
    expect(await screen.findByText(/Resident export failed/)).toBeInTheDocument();
    expect(screen.getAllByText('Nguyễn Văn A').length).toBeGreaterThan(0);
    expect(saveBlobAsFile).not.toHaveBeenCalled();
  });

  it('household create maps nested head.idNumber and head.temporaryResidence.toDate errors to fields', async () => {
    createHousehold.mockRejectedValueOnce(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Dữ liệu không hợp lệ',
        errors: [
          { field: 'head.idNumber', message: 'CCCD phải gồm đúng 12 chữ số' },
          { field: 'head.temporaryResidence.toDate', message: 'Ngày kết thúc không được để trống' },
        ],
      }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Hộ gia đình mới' }));
    fireEvent.change(screen.getByLabelText(/Mã căn hộ/), { target: { value: '1' } });
    fireEvent.change(screen.getByLabelText(/Ngày chuyển đến/), { target: { value: '2024-02-01' } });
    fireEvent.change(screen.getByLabelText(/Họ và tên chủ hộ/), { target: { value: 'Nguyễn Văn A' } });
    fireEvent.change(screen.getByLabelText(/Ngày sinh của chủ hộ/), { target: { value: '1985-05-20' } });
    fireEvent.change(screen.getByLabelText(/Giới tính của chủ hộ/), { target: { value: 'MALE' } });
    fireEvent.change(screen.getByLabelText(/Số CCCD\/Định danh của chủ hộ/), { target: { value: '123' } });
    fireEvent.change(screen.getByLabelText(/Loại cư trú của chủ hộ/), { target: { value: 'TEMPORARY' } });
    fireEvent.change(screen.getByLabelText(/Ngày kết thúc tạm trú/), { target: { value: '2026-12-31' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    expect(await screen.findByText('CCCD phải gồm đúng 12 chữ số')).toBeInTheDocument();
    expect(await screen.findByText('Ngày kết thúc không được để trống')).toBeInTheDocument();
    expect(screen.getByLabelText(/Số CCCD\/Định danh của chủ hộ/)).toHaveValue('123');
  });

  it('resident create maps temporaryResidence.toDate error to the temp end-date field', async () => {
    createResident.mockRejectedValueOnce(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Dữ liệu không hợp lệ',
        errors: [
          { field: 'temporaryResidence.toDate', message: 'Ngày kết thúc tạm trú không được để trống' },
        ],
      }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('tab', { name: 'Nhân khẩu' }));
    fireEvent.click(screen.getByRole('button', { name: 'Nhân khẩu mới' }));
    fireEvent.change(screen.getByLabelText(/Họ và tên/), { target: { value: 'Nguyễn Văn B' } });
    fireEvent.change(screen.getByLabelText(/Ngày sinh/), { target: { value: '2015-05-20' } });
    fireEvent.change(screen.getByLabelText(/Giới tính/), { target: { value: 'MALE' } });
    fireEvent.change(screen.getByLabelText(/Loại cư trú/), { target: { value: 'TEMPORARY' } });
    fireEvent.change(screen.getByLabelText(/Ngày kết thúc tạm trú/), { target: { value: '2026-12-31' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    expect(await screen.findByText('Ngày kết thúc tạm trú không được để trống')).toBeInTheDocument();
  });

  it('resident create renders a changeType server error under the change-type select', async () => {
    createResident.mockRejectedValueOnce(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Dữ liệu không hợp lệ',
        errors: [{ field: 'changeType', message: 'Loại chuyển đến không hợp lệ' }],
      }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('tab', { name: 'Nhân khẩu' }));
    fireEvent.click(screen.getByRole('button', { name: 'Nhân khẩu mới' }));
    fireEvent.change(screen.getByLabelText(/Họ và tên/), { target: { value: 'Nguyễn Văn B' } });
    fireEvent.change(screen.getByLabelText(/Ngày sinh/), { target: { value: '2015-05-20' } });
    fireEvent.change(screen.getByLabelText(/Giới tính/), { target: { value: 'MALE' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    expect(await screen.findByText('Loại chuyển đến không hợp lệ')).toBeInTheDocument();
  });

  it('change modal renders a relations[i].relationToHead server error on the relation row', async () => {
    await openResidentDetail();
    fireEvent.change(screen.getByLabelText(/Loại thay đổi/), { target: { value: 'HEAD_CHANGE' } });
    fireEvent.change(screen.getByLabelText(/Ngày thay đổi/), { target: { value: '2026-03-02' } });
    fireEvent.change(screen.getByLabelText(/Chủ hộ mới/), { target: { value: '102' } });
    fireEvent.click(screen.getByRole('button', { name: 'Thêm quan hệ' }));
    fireEvent.change(screen.getByLabelText(/Nhân khẩu 1/), { target: { value: '101' } });
    fireEvent.change(screen.getByLabelText(/Quan hệ 1/), { target: { value: 'SPOUSE' } });
    createResidenceChange.mockRejectedValueOnce(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Dữ liệu không hợp lệ',
        errors: [{ field: 'relations[0].relationToHead', message: 'Quan hệ không hợp lệ với chủ hộ mới' }],
      }),
    );
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    expect(await screen.findByText('Quan hệ không hợp lệ với chủ hộ mới')).toBeInTheDocument();
  });

  it('household create renders a list-level newHead relations server error in existing mode', async () => {
    createHousehold.mockRejectedValueOnce(
      axiosError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Dữ liệu không hợp lệ',
        errors: [{ field: 'head.newHead.relations', message: 'Danh sách quan hệ chủ hộ mới không đầy đủ' }],
      }),
    );
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);
    fireEvent.click(screen.getByRole('button', { name: 'Hộ gia đình mới' }));
    fireEvent.change(screen.getByLabelText(/Mã căn hộ/), { target: { value: '1' } });
    fireEvent.change(screen.getByLabelText(/Ngày chuyển đến/), { target: { value: '2024-02-01' } });
    fireEvent.change(screen.getByLabelText(/Loại chủ hộ/), { target: { value: 'existing' } });
    fireEvent.change(screen.getByLabelText(/Mã nhân khẩu chủ hộ/), { target: { value: '101' } });
    fireEvent.change(screen.getByLabelText(/Mã chủ hộ mới của hộ cũ/), { target: { value: '102' } });
    fireEvent.click(screen.getByRole('button', { name: 'Thêm quan hệ chủ hộ mới' }));
    fireEvent.change(screen.getByLabelText(/Mã nhân khẩu 1/), { target: { value: '103' } });
    fireEvent.change(screen.getByLabelText(/Quan hệ 1/), { target: { value: 'CHILD' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }));
    expect(await screen.findByText('Danh sách quan hệ chủ hộ mới không đầy đủ')).toBeInTheDocument();
  });

  it('ACCOUNTANT sees reads but no write actions', async () => {
    seedSession(accountantMe);
    renderWithProviders(<Settings />);
    await screen.findByText(/1–1 trong 2/);

    fireEvent.click(screen.getByRole('tab', { name: 'Nhân khẩu' }));
    expect((await screen.findAllByText('Nguyễn Văn A')).length).toBeGreaterThan(0);
    expect(screen.queryByRole('button', { name: 'Xuất Excel' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Hộ gia đình mới' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Chuyển đi' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Nhân khẩu mới' })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('tab', { name: 'Tạm trú/tạm vắng' }));
    expect(screen.queryByRole('button', { name: 'Tạm trú mới' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Tạm vắng mới' })).not.toBeInTheDocument();
  });
});
