import api from 'services/apiConfig';
import { parseApiError } from 'services/apiErrors';
import { buildPageQuery, buildQueryParams, normalizePageResponse } from 'services/pagination';

// Transport for the residence endpoints per NEW_residence.md
// (frontend/NEW_residence.md; wins over docs/). Apartment/owner endpoints were
// already 🟢; households/residents/changes/temp/exports are now 🟢 per NEW
// API tables — mock-verified in residenceApi.test.js (see PROGRESS M2 rows).
//
// Payloads are whitelisted by destructuring so stray fields are dropped
// rather than sent, and fields belonging to another case (e.g. changeDate
// for BIRTH, residenceType on resident update) are never included.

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

// --- Shared sort guard ------------------------------------------------------
// Drops sort fields outside the NEW allow-list (mirrors listApartments:
// invalid sort is dropped client-side instead of triggering a 400).

function guardedSort(sort, allowedFields, { allowIgnorecaseField } = {}) {
  if (sort === undefined || sort === null || sort === '') return undefined;
  if (Array.isArray(sort)) {
    const kept = sort.map((s) => guardedSort(s, allowedFields, { allowIgnorecaseField })).filter(Boolean);
    return kept.length > 0 ? kept : undefined;
  }
  if (typeof sort === 'object') {
    if (!allowedFields.has(sort.field)) return undefined;
    const ignorecase = sort.ignorecase || sort.ignoreCase;
    if (ignorecase && sort.field !== allowIgnorecaseField) return undefined;
    if (sort.direction !== 'asc' && sort.direction !== 'desc') return undefined;
    return ignorecase && sort.field === allowIgnorecaseField
      ? `${sort.field},${sort.direction},ignorecase`
      : `${sort.field},${sort.direction}`;
  }
  if (typeof sort === 'string') {
    const trimmed = sort.trim();
    if (!trimmed) return undefined;
    const parts = trimmed.split(',').map((p) => p.trim().toLowerCase());
    const field = parts[0];
    const allowedLower = new Set([...allowedFields].map((f) => f.toLowerCase()));
    if (!allowedLower.has(field)) return undefined;
    if (parts.includes('ignorecase') && field !== (allowIgnorecaseField || '').toLowerCase()) return undefined;
    return trimmed;
  }
  return undefined;
}

const omitUndefined = (obj) =>
  Object.fromEntries(Object.entries(obj).filter(([, v]) => v !== undefined));

// TemporaryResidenceInput {fromDate?, toDate, reason?} — omitted when absent.
function temporaryResidenceBody(input) {
  if (!input) return undefined;
  return omitUndefined({
    fromDate: input.fromDate,
    toDate: input.toDate,
    reason: input.reason,
  });
}

function relationsBody(relations) {
  if (!Array.isArray(relations)) return relations;
  return relations.map((r) => ({
    residentId: toIdValue(r.residentId),
    relationToHead: r.relationToHead,
  }));
}

// NewHead {residentId, relations:[{residentId, relationToHead}]}
function newHeadBody(newHead) {
  if (!newHead) return undefined;
  return {
    residentId: toIdValue(newHead.residentId),
    relations: relationsBody(newHead.relations),
  };
}

// --- Households -------------------------------------------------------------

const HOUSEHOLD_SORT_FIELDS = new Set(['apartmentCode', 'moveInDate']);

export function listHouseholds({ keyword, apartmentId, active, page, size, sort } = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort: guardedSort(sort, HOUSEHOLD_SORT_FIELDS),
    filters: { keyword, apartmentId, active },
  });
  return api
    .get('/households', { params })
    .then((response) => normalizePageResponse(response.data, params));
}

export function getHousehold(id) {
  return api.get(`/households/${id}`).then((response) => response.data);
}

// POST /households {apartmentId, moveInDate, note?, head}.
// head = new person {fullName,dateOfBirth,gender,idNumber,residenceType,
// temporaryResidence?} OR existing {residentId,residenceType?,
// temporaryResidence?,newHead?}.
export function createHousehold({ apartmentId, moveInDate, note, head } = {}) {
  const headInput = head || {};
  let headBody;
  if (headInput.residentId !== undefined && headInput.residentId !== null && headInput.residentId !== '') {
    headBody = omitUndefined({
      residentId: toIdValue(headInput.residentId),
      residenceType: headInput.residenceType,
      temporaryResidence: temporaryResidenceBody(headInput.temporaryResidence),
      newHead: newHeadBody(headInput.newHead),
    });
  } else {
    headBody = omitUndefined({
      fullName: headInput.fullName,
      dateOfBirth: headInput.dateOfBirth,
      gender: headInput.gender,
      idNumber: emptyToNull(headInput.idNumber),
      residenceType: headInput.residenceType,
      temporaryResidence: temporaryResidenceBody(headInput.temporaryResidence),
    });
  }
  const body = omitUndefined({
    apartmentId: toIdValue(apartmentId),
    moveInDate,
    note: note === undefined ? undefined : note,
    head: headBody,
  });
  return api.post('/households', body).then((response) => response.data);
}

// PUT /households/{id} sends {moveInDate} ONLY.
export function updateHousehold(id, { moveInDate } = {}) {
  return api
    .put(`/households/${id}`, { moveInDate })
    .then((response) => response.data);
}

// {moveOutDate, note?}. Also accepts a bare 'yyyy-MM-dd' string.
export function moveOutHousehold(id, moveOutDateOrPayload) {
  const payload =
    typeof moveOutDateOrPayload === 'string'
      ? { moveOutDate: moveOutDateOrPayload }
      : moveOutDateOrPayload || {};
  const body = omitUndefined({ moveOutDate: payload.moveOutDate, note: payload.note });
  return api
    .post(`/households/${id}/move-out`, body)
    .then((response) => response.data);
}

// --- Residents --------------------------------------------------------------

const RESIDENT_SORT_FIELDS = new Set(['fullName', 'dateOfBirth']);

export function listResidents({
  keyword,
  householdId,
  apartmentId,
  status,
  residenceType,
  page,
  size,
  sort,
} = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort: guardedSort(sort, RESIDENT_SORT_FIELDS),
    filters: { keyword, householdId, apartmentId, status, residenceType },
  });
  return api
    .get('/residents', { params })
    .then((response) => normalizePageResponse(response.data, params));
}

export function getResident(id) {
  return api.get(`/residents/${id}`).then((response) => response.data);
}

// POST /households/{id}/residents.
// New person: {fullName,dateOfBirth,gender,idNumber,relationToHead,
// residenceType,changeType:BIRTH|MOVE_IN,changeDate? (MOVE_IN only),note,
// temporaryResidence?}. Reactivation: {residentId,relationToHead,
// residenceType,changeType:'MOVE_IN',changeDate,note,temporaryResidence?}.
// Accepts (householdId, payload) or a payload object carrying householdId.
export function createResident(householdIdOrPayload, payload) {
  let householdId = householdIdOrPayload;
  let bodySource = payload;
  if (householdIdOrPayload && typeof householdIdOrPayload === 'object') {
    bodySource = householdIdOrPayload;
    householdId = householdIdOrPayload.householdId;
  }
  const input = bodySource || {};
  let body;
  if (input.residentId !== undefined && input.residentId !== null && input.residentId !== '') {
    body = omitUndefined({
      residentId: toIdValue(input.residentId),
      relationToHead: input.relationToHead,
      residenceType: input.residenceType,
      changeType: input.changeType || 'MOVE_IN',
      changeDate: input.changeDate,
      note: input.note,
      temporaryResidence: temporaryResidenceBody(input.temporaryResidence),
    });
  } else {
    body = omitUndefined({
      fullName: input.fullName,
      dateOfBirth: input.dateOfBirth,
      gender: input.gender,
      // Children may not have a CCCD yet: empty idNumber is sent as null.
      idNumber: emptyToNull(input.idNumber),
      relationToHead: input.relationToHead,
      residenceType: input.residenceType,
      changeType: input.changeType,
      // BIRTH never sends changeDate (server uses dateOfBirth).
      changeDate: input.changeType === 'BIRTH' ? undefined : input.changeDate,
      note: input.note,
      temporaryResidence: temporaryResidenceBody(input.temporaryResidence),
    });
  }
  return api
    .post(`/households/${householdId}/residents`, body)
    .then((response) => response.data);
}

// PUT /residents/{id}: {fullName,dateOfBirth,gender,idNumber,relationToHead}
// ONLY. residenceType/householdId/status are NEVER sent.
export function updateResident(id, payload = {}) {
  const body = {
    fullName: payload.fullName,
    dateOfBirth: payload.dateOfBirth,
    gender: payload.gender,
    idNumber: emptyToNull(payload.idNumber),
    relationToHead: payload.relationToHead,
  };
  return api
    .put(`/residents/${id}`, body)
    .then((response) => response.data);
}

// --- Residence changes ------------------------------------------------------

// GET /residents/{id}/changes returns a bare array (NEW).
export function listResidenceChanges(residentId) {
  return api
    .get(`/residents/${residentId}/changes`)
    .then((response) => response.data);
}

// POST /residents/{id}/changes accepts ONLY:
// DEATH/MOVE_OUT {type,changeDate,note,newHead?};
// TRANSFER {type,changeDate,note,toHouseholdId,relationToHead,newHead?};
// HEAD_CHANGE {type,changeDate,note,relations}.
// Server derives fromHouseholdId/previousHeadId — never sent here.
export function createResidenceChange(residentId, payload = {}) {
  const body = omitUndefined({
    type: payload.type,
    changeDate: payload.changeDate,
    note: payload.note === '' ? undefined : payload.note,
  });
  if (payload.type === 'TRANSFER') {
    body.toHouseholdId = toIdValue(payload.toHouseholdId);
    body.relationToHead = payload.relationToHead;
    const nh = newHeadBody(payload.newHead);
    if (nh !== undefined) body.newHead = nh;
  } else if (payload.type === 'HEAD_CHANGE') {
    body.relations = relationsBody(payload.relations);
  } else {
    const nh = newHeadBody(payload.newHead);
    if (nh !== undefined) body.newHead = nh;
  }
  return api
    .post(`/residents/${residentId}/changes`, body)
    .then((response) => response.data);
}

// --- Temporary residence / absence ------------------------------------------

const TEMP_SORT_FIELDS = new Set(['fromDate', 'toDate']);

export function listTempResidences({ residentId, householdId, current, page, size, sort } = {}) {
  const params = buildPageQuery({
    page,
    size,
    // NEW: only fromDate|toDate, never ignorecase; default fromDate,desc.
    sort: guardedSort(sort, TEMP_SORT_FIELDS) || 'fromDate,desc',
    filters: { residentId, householdId, current },
  });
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

export function listTempAbsences({ residentId, householdId, current, page, size, sort } = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort: guardedSort(sort, TEMP_SORT_FIELDS) || 'fromDate,desc',
    filters: { residentId, householdId, current },
  });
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
// Exports are 🟢 per NEW_residence.md PR3: same filters as the list
// endpoints + format=xlsx, no page/size/sort. Filename comes from
// Content-Disposition (server generates `<base>_yyyyMMdd_HHmmss.xlsx`).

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
  const { keyword, householdId, apartmentId, status, residenceType } = filters || {};
  const params = {
    ...buildQueryParams({ keyword, householdId, apartmentId, status, residenceType }),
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
