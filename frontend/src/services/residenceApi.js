import api from 'services/apiConfig';
import { parseApiError } from 'services/apiErrors';
import { buildPageQuery, buildQueryParams, normalizePageResponse } from 'services/pagination';

// Transport for the residence endpoints in
// docs/knowledge-base/modules/residence.md. Apartment/owner endpoints are
// 🟢 implemented per the residence.md API table (:301-306, :309-311) and Contract
// (:332-431) — mock-verified here and live-smoked 2026-12-14 (see PROGRESS M2 evidence).
// Households/residents/temp + exports remain 🟡 planned.
//
// ASSUMPTION (still planned/TODO PR2, residence.md:330): the POST /households
// body shape documented in the comment on createHousehold below, plus the
// {moveOutDate} move-out body, the residence-change body, and export params.
// Keep every whitelisted shape in this file only, so a contract correction
// lands in one place.
//
// Payloads are whitelisted by destructuring (as in identityApi) so stray
// fields (status, headResidentId, householdId on resident update, ...) are
// dropped rather than sent.

const toIdValue = (value) => {
  if (value === '' || value === null || value === undefined) return value;
  const number = Number(value);
  return Number.isNaN(number) ? value : number;
};

const emptyToNull = (value) => {
  if (value === undefined || value === null) return null;
  if (typeof value === 'string') {
    const trimmed = value.trim();
    return trimmed === '' ? null : trimmed;
  }
  return value;
};

const toNumberValue = (value) => {
  if (value === '' || value === null || value === undefined) return value;
  const number = Number(value);
  return Number.isNaN(number) ? value : number;
};

// --- Households -------------------------------------------------------------

export function listHouseholds({ keyword, apartmentId, page, size, sort } = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort,
    filters: { keyword, apartmentId },
  });
  return api
    .get('/households', { params })
    .then((response) => normalizePageResponse(response.data, params));
}

export function getHousehold(id) {
  return api.get(`/households/${id}`).then((response) => response.data);
}

// ASSUMPTION: residence.md rule 5 requires creating a household together
// with its head in one transaction, but gives no request example. The body
// shape below ({apartmentId, moveInDate, headResident:{...,
// relationToHead:'HEAD', residenceType}}) is ours pending the owner's
// example; it lives only here so it is easy to change.
export function createHousehold({
  apartmentId,
  moveInDate,
  headResident,
} = {}) {
  const head = headResident || {};
  const body = {
    apartmentId: toIdValue(apartmentId),
    moveInDate,
    headResident: {
      fullName: head.fullName,
      dateOfBirth: head.dateOfBirth,
      gender: head.gender,
      idNumber: emptyToNull(head.idNumber),
      relationToHead: head.relationToHead || 'HEAD',
      residenceType: head.residenceType,
    },
  };
  return api.post('/households', body).then((response) => response.data);
}

export function updateHousehold(
  id,
  { apartmentId, moveInDate, moveOutDate } = {},
) {
  const body = {
    apartmentId: toIdValue(apartmentId),
    moveInDate,
    moveOutDate: moveOutDate ?? null,
  };
  return api
    .put(`/households/${id}`, body)
    .then((response) => response.data);
}

// Accepts a 'yyyy-MM-dd' string or { moveOutDate }.
export function moveOutHousehold(id, moveOutDateOrPayload) {
  const moveOutDate =
    typeof moveOutDateOrPayload === 'string'
      ? moveOutDateOrPayload
      : moveOutDateOrPayload?.moveOutDate;
  return api
    .post(`/households/${id}/move-out`, { moveOutDate })
    .then((response) => response.data);
}

// --- Residents --------------------------------------------------------------

export function listResidents({
  keyword,
  householdId,
  status,
  residenceType,
  page,
  size,
  sort,
} = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort,
    filters: { keyword, householdId, status, residenceType },
  });
  return api
    .get('/residents', { params })
    .then((response) => normalizePageResponse(response.data, params));
}

export function getResident(id) {
  return api.get(`/residents/${id}`).then((response) => response.data);
}

function residentBody({ fullName, dateOfBirth, gender, idNumber, relationToHead, residenceType } = {}) {
  return {
    fullName,
    dateOfBirth,
    gender,
    // Children may not have a CCCD yet: empty idNumber is sent as null.
    idNumber: emptyToNull(idNumber),
    relationToHead,
    residenceType,
  };
}

// POST /households/{id}/residents. Accepts (householdId, payload) or a
// single payload object carrying householdId.
export function createResident(householdIdOrPayload, payload) {
  let householdId = householdIdOrPayload;
  let bodySource = payload;
  if (householdIdOrPayload && typeof householdIdOrPayload === 'object') {
    bodySource = householdIdOrPayload;
    householdId = householdIdOrPayload.householdId;
  }
  return api
    .post(`/households/${householdId}/residents`, residentBody(bodySource || {}))
    .then((response) => response.data);
}

// PUT /residents/{id}. householdId is NEVER sent: transfers go through
// residence changes (POST /residents/{id}/changes TRANSFER).
export function updateResident(id, payload = {}) {
  return api
    .put(`/residents/${id}`, residentBody(payload))
    .then((response) => response.data);
}

// --- Residence changes ------------------------------------------------------

// GET /residents/{id}/changes. Returns a normalized page when the response
// is paged, or the bare array otherwise (no example is documented yet).
export function listResidenceChanges(residentId, params = {}) {
  const hasPaging =
    params && (params.page !== undefined || params.size !== undefined || params.sort !== undefined);
  if (hasPaging) {
    const query = buildPageQuery({
      page: params.page,
      size: params.size,
      sort: params.sort,
    });
    return api
      .get(`/residents/${residentId}/changes`, { params: query })
      .then((response) => normalizePageResponse(response.data, query));
  }
  return api
    .get(`/residents/${residentId}/changes`)
    .then((response) => response.data);
}

// Whitelist; undefined/null/'' fields are omitted from the body. Required
// fields per type are documented in residence.md (BIRTH/MOVE_IN:
// householdId+relationToHead; DEATH/MOVE_OUT: householdId; TRANSFER:
// householdId(dest)+fromHouseholdId+relationToHead; HEAD_CHANGE:
// householdId+previousHeadId; type+changeDate always) and enforced by the
// change modal. newHeadId covers rule 6 (head leaving while others remain).
export function createResidenceChange(residentId, payload = {}) {
  const {
    type,
    householdId,
    fromHouseholdId,
    previousHeadId,
    relationToHead,
    changeDate,
    note,
    newHeadId,
  } = payload;
  const body = {};
  const put = (key, value) => {
    if (value !== undefined && value !== null && value !== '') body[key] = value;
  };
  put('type', type);
  put('householdId', toIdValue(householdId));
  put('fromHouseholdId', toIdValue(fromHouseholdId));
  put('previousHeadId', toIdValue(previousHeadId));
  put('relationToHead', relationToHead);
  put('changeDate', changeDate);
  put('note', note);
  put('newHeadId', toIdValue(newHeadId));
  return api
    .post(`/residents/${residentId}/changes`, body)
    .then((response) => response.data);
}

// --- Temporary residence / absence ------------------------------------------

export function listTempResidences({ residentId, page, size, sort } = {}) {
  const params = buildPageQuery({ page, size, sort, filters: { residentId } });
  return api
    .get('/temp-residences', { params })
    .then((response) => normalizePageResponse(response.data, params));
}

export function createTempResidence({ residentId, fromDate, toDate, reason } = {}) {
  const body = {
    residentId: toIdValue(residentId),
    fromDate,
    toDate,
    reason: emptyToNull(reason),
  };
  return api.post('/temp-residences', body).then((response) => response.data);
}

export function listTempAbsences({ residentId, page, size, sort } = {}) {
  const params = buildPageQuery({ page, size, sort, filters: { residentId } });
  return api
    .get('/temp-absences', { params })
    .then((response) => normalizePageResponse(response.data, params));
}

export function createTempAbsence({ residentId, fromDate, toDate, destination, reason } = {}) {
  const body = {
    residentId: toIdValue(residentId),
    fromDate,
    toDate,
    destination: emptyToNull(destination),
    reason: emptyToNull(reason),
  };
  return api.post('/temp-absences', body).then((response) => response.data);
}

// --- Apartments -------------------------------------------------------------
//
// Apartment list filters/sort are documented (residence.md Contract,
// GET /apartments); they live only in listApartments below. Status is derived from the active
// household (residence.md rule 2, ADR 0008), never sent. Legacy stray fields
// (apartmentNumber, roomNumber, area, status, ...) are dropped by the
// whitelist in apartmentBody.

function apartmentBody({ code, floor, areaM2, type } = {}) {
  return {
    code: emptyToNull(code),
    floor: toNumberValue(floor),
    areaM2: toNumberValue(areaM2),
    type,
  };
}

function createApartmentOwnerBody(owner = {}) {
  return {
    fullName: emptyToNull(owner.fullName),
    idNumber: emptyToNull(owner.idNumber),
    phone: emptyToNull(owner.phone),
    isPrimary: Boolean(owner.isPrimary),
    fromDate: owner.fromDate,
  };
}

function createApartmentBody(payload = {}) {
  return {
    ...apartmentBody(payload),
    owners: Array.isArray(payload.owners)
      ? payload.owners.map(createApartmentOwnerBody)
      : payload.owners,
  };
}

const APARTMENT_SORT_FIELDS = new Set(['code', 'floor', 'areaM2']);

function guardedApartmentSort(sort) {
  if (sort === undefined || sort === null || sort === '') return undefined;
  if (Array.isArray(sort)) {
    const kept = sort.map(guardedApartmentSort).filter(Boolean);
    return kept.length > 0 ? kept : undefined;
  }
  if (typeof sort === 'object') {
    if (!APARTMENT_SORT_FIELDS.has(sort.field)) return undefined;
    const ignorecase = sort.ignorecase || sort.ignoreCase;
    if (ignorecase && sort.field !== 'code') return undefined;
    if (sort.direction !== 'asc' && sort.direction !== 'desc') return undefined;
    const direction = sort.direction;
    // normalizeSort cannot express ignorecase; build string form.
    return ignorecase && sort.field === 'code'
      ? `code,${direction},ignorecase`
      : `${sort.field},${direction}`;
  }
  if (typeof sort === 'string') {
    const trimmed = sort.trim();
    if (!trimmed) return undefined;
    const parts = trimmed.split(',').map((p) => p.trim().toLowerCase());
    const field = parts[0];
    if (!APARTMENT_SORT_FIELDS.has(field)) return undefined;
    const hasIgnorecase = parts.includes('ignorecase');
    if (hasIgnorecase && field !== 'code') return undefined;
    return trimmed;
  }
  return undefined;
}

export function listApartments({ keyword, type, status, floor, page, size, sort } = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort: guardedApartmentSort(sort),
    filters: { keyword, type, status, floor },
  });
  return api
    .get('/apartments', { params })
    .then((response) => normalizePageResponse(response.data, params));
}

export function getApartment(id) {
  return api.get(`/apartments/${id}`).then((response) => response.data);
}

export function createApartment(payload = {}) {
  return api
    .post('/apartments', createApartmentBody(payload))
    .then((response) => response.data);
}

export function updateApartment(id, payload = {}) {
  return api
    .put(`/apartments/${id}`, apartmentBody(payload))
    .then((response) => response.data);
}

export function deleteApartment(id) {
  return api.delete(`/apartments/${id}`).then((response) => response.data);
}

// GET /apartments/floors returns a plain number[] (ascending distinct).
export function normalizeApartmentFloors(data) {
  if (!Array.isArray(data)) return [];
  return data
    .map((item) => {
      if (
        item === null ||
        item === undefined ||
        item === false ||
        (typeof item === 'string' && item.trim() === '')
      ) {
        return null;
      }
      const number = Number(item);
      return Number.isFinite(number) ? number : null;
    })
    .filter((value) => value !== null);
}

export function listApartmentFloors() {
  return api
    .get('/apartments/floors')
    .then((response) => normalizeApartmentFloors(response.data));
}

// --- Apartment owners (ADR 0008) --------------------------------------------
//
// Owner bodies per residence.md Contract :332-431 (documented): create has no
// residentId/toDate; update has no residentId/apartmentId and includes
// toDate. apartmentId is path-only on create and never sent on update.
// There is no DELETE: a transfer closes toDate on the old row and adds a
// new row (ADR 0008). Empty idNumber/phone/toDate are sent as null.

function createApartmentOwnerStandaloneBody({
  fullName,
  idNumber,
  phone,
  isPrimary,
  fromDate,
} = {}) {
  return {
    fullName: emptyToNull(fullName),
    idNumber: emptyToNull(idNumber),
    phone: emptyToNull(phone),
    isPrimary: isPrimary === undefined ? null : isPrimary,
    fromDate,
  };
}

function updateApartmentOwnerBody({
  fullName,
  idNumber,
  phone,
  isPrimary,
  fromDate,
  toDate,
} = {}) {
  return {
    fullName: emptyToNull(fullName),
    idNumber: emptyToNull(idNumber),
    phone: emptyToNull(phone),
    isPrimary: isPrimary === undefined ? null : isPrimary,
    fromDate,
    toDate: emptyToNull(toDate),
  };
}

export function listApartmentOwners(apartmentId, { current } = {}) {
  const params =
    current === true || current === 'true' ? { current: true } : {};
  return api
    .get(`/apartments/${apartmentId}/owners`, { params })
    .then((response) => (Array.isArray(response.data) ? response.data : []));
}

export function createApartmentOwner(apartmentId, payload = {}) {
  return api
    .post(
      `/apartments/${apartmentId}/owners`,
      createApartmentOwnerStandaloneBody(payload),
    )
    .then((response) => response.data);
}

export function updateApartmentOwner(id, payload = {}) {
  return api
    .put(`/apartment-owners/${id}`, updateApartmentOwnerBody(payload))
    .then((response) => response.data);
}

// --- Excel exports (M2-05 apartments, M2-13 residents) ----------------------
//
// ASSUMPTION (exports still 🟡 planned): export uses the current list
// filters with no page/size/sort (pagination params must NOT be sent).
// residence.md gives no example for the export parameters or the generated
// filename, so this shapes only the documented filter names (as in
// listApartments/listResidents), format=xlsx, and the Content-Disposition
// filename.

const cleanFilename = (value) => {
  if (value === null || value === undefined) return '';
  const stripQuotes = (name) =>
    (name.startsWith('"') && name.endsWith('"')) ||
    (name.startsWith("'") && name.endsWith("'"))
      ? name.slice(1, -1).trim()
      : name;
  // Strip surrounding quotes, any directory part, then quotes again (a
  // quoted path leaves a trailing quote on its last segment).
  let name = stripQuotes(String(value).trim());
  name = name.split(/[\\/]/).pop().trim();
  name = stripQuotes(name);
  return name.split(/[\\/]/).pop().trim();
};

/**
 * Extract the download filename from a Content-Disposition header.
 * Handles `filename*=UTF-8''<percent-encoded>`, `filename="<quoted>"` and
 * `filename=<bare>`; returns `fallback` when the header is missing/empty or
 * yields no usable filename.
 */
export function parseContentDispositionFilename(header, fallback) {
  if (typeof header !== 'string' || !header.trim()) return fallback;

  let raw = null;
  const starMatch = header.match(/filename\*\s*=\s*([^;]+)/i);
  if (starMatch) {
    const starValue = starMatch[1].trim();
    const firstQuote = starValue.indexOf("'");
    const secondQuote =
      firstQuote >= 0 ? starValue.indexOf("'", firstQuote + 1) : -1;
    raw =
      secondQuote >= 0
        ? starValue.slice(secondQuote + 1)
        : starValue;
    try {
      raw = decodeURIComponent(raw);
    } catch {
      // Keep the raw encoded value when it is not valid percent-encoding.
    }
  } else {
    const match = header.match(/filename\s*=\s*("[^"]*"|[^;]+)/i);
    if (match) raw = match[1];
  }

  const filename = cleanFilename(raw);
  return filename || fallback;
}

/**
 * Parse an error from a `responseType: 'blob'` request: the server JSON
 * error arrives as a Blob in `error.response.data`. Never throws.
 */
export async function parseExportError(error) {
  try {
    const data = error?.response?.data;
    const isBlob =
      typeof Blob !== 'undefined' && data instanceof Blob;
    if (!isBlob) return parseApiError(error);
    let text;
    if (typeof data.text === 'function') {
      text = await data.text();
    } else if (typeof FileReader !== 'undefined') {
      text = await new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(reader.result);
        reader.onerror = () => reject(reader.error);
        reader.readAsText(data);
      });
    } else {
      throw new Error('Cannot read blob error body');
    }
    const parsed = JSON.parse(text);
    return parseApiError({
      response: { status: error.response?.status, data: parsed },
    });
  } catch {
    try {
      return parseApiError(error);
    } catch {
      return parseApiError(null);
    }
  }
}

export async function exportApartments(filters = {}) {
  const { keyword, type, status, floor } = filters || {};
  const params = {
    ...buildQueryParams({ keyword, type, status, floor }),
    format: 'xlsx',
  };
  const response = await api.get('/apartments/export', {
    params,
    responseType: 'blob',
  });
  return {
    blob: response.data,
    filename: parseContentDispositionFilename(
      response.headers?.['content-disposition'],
      'apartments.xlsx',
    ),
  };
}

export async function exportResidents(filters = {}) {
  const { keyword, householdId, status, residenceType } = filters || {};
  const params = {
    ...buildQueryParams({ keyword, householdId, status, residenceType }),
    format: 'xlsx',
  };
  const response = await api.get('/residents/export', {
    params,
    responseType: 'blob',
  });
  return {
    blob: response.data,
    filename: parseContentDispositionFilename(
      response.headers?.['content-disposition'],
      'residents.xlsx',
    ),
  };
}
