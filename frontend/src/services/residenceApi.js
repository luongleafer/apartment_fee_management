import api from 'services/apiConfig';
import { parseApiError } from 'services/apiErrors';
import { buildPageQuery, buildQueryParams, normalizePageResponse } from 'services/pagination';

// Transport for the residence endpoints in
// docs/knowledge-base/modules/residence.md (all planned backend endpoints,
// built against the documented data tables and mock-verified).
//
// ASSUMPTION (pending owner examples, residence.md line 314 TODO): the
// POST /households body shape documented in the comment on createHousehold
// below, plus the {moveOutDate} move-out body and the residence-change body
// (whose required fields per type ARE documented in residence.md lines
// 185-192), the apartment list filter param names (keyword/type/status/
// floor, kept only in listApartments), the GET /apartments/floors response
// shape (normalized in listApartmentFloors), and the apartment-owner bodies
// (whitelisted in apartmentOwnerBody). Keep every whitelisted shape in this
// file only, so a contract correction lands in one place.
//
// Payloads are whitelisted by destructuring (as in identityApi) so stray
// fields (status, headResidentId, householdId on resident update, ...) are
// dropped rather than sent.

const toIdValue = (value) => {
  if (value === '' || value === null || value === undefined) return value;
  const number = Number(value);
  return Number.isNaN(number) ? value : number;
};

const emptyToNull = (value) =>
  value === '' || value === undefined ? null : value;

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
// ASSUMPTION: residence.md gives no request/response example (line 314
// TODO), so the list filter param names keyword/type/status/floor are ours;
// they live only in listApartments below. Status is derived from the active
// household (residence.md rule 2, ADR 0008), never sent. Legacy stray fields
// (apartmentNumber, roomNumber, area, status, ...) are dropped by the
// whitelist in apartmentBody.

function apartmentBody({ code, floor, areaM2, type } = {}) {
  return {
    code,
    floor: toNumberValue(floor),
    areaM2: toNumberValue(areaM2),
    type,
  };
}

export function listApartments({ keyword, type, status, floor, page, size, sort } = {}) {
  const params = buildPageQuery({
    page,
    size,
    sort,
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
    .post('/apartments', apartmentBody(payload))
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

// ASSUMPTION: the GET /apartments/floors response shape is not exemplified
// in residence.md. Normalize tolerantly to a plain number[]: accepts a bare
// number[], string[], {floor} objects, or a {floors}|{content} wrapper.
export function normalizeApartmentFloors(data) {
  const list = Array.isArray(data)
    ? data
    : Array.isArray(data?.floors)
      ? data.floors
      : Array.isArray(data?.content)
        ? data.content
        : [];
  return list
    .map((item) => {
      const raw = item && typeof item === 'object' ? item.floor : item;
      if (
        raw === null ||
        raw === undefined ||
        raw === false ||
        (typeof raw === 'string' && raw.trim() === '')
      ) {
        return null;
      }
      const number = Number(raw);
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
// ASSUMPTION: owner body shapes are not exemplified in residence.md (TODO
// line 314); the whitelist below is ours and lives only here. apartmentId is
// path-only on create and never sent on update. There is no DELETE: a
// transfer closes toDate on the old row and adds a new row (rule 11 /
// ADR 0008 decision 5). Empty idNumber/phone/residentId/toDate are sent as
// null (residentId is nullable: an owner may live elsewhere).

function apartmentOwnerBody({
  fullName,
  idNumber,
  phone,
  residentId,
  isPrimary,
  fromDate,
  toDate,
} = {}) {
  return {
    fullName,
    idNumber: emptyToNull(idNumber),
    phone: emptyToNull(phone),
    residentId:
      residentId === '' || residentId === null || residentId === undefined
        ? null
        : toNumberValue(residentId),
    isPrimary: Boolean(isPrimary),
    fromDate,
    toDate: emptyToNull(toDate),
  };
}

export function listApartmentOwners(
  apartmentId,
  { current, page, size, sort } = {},
) {
  const params = buildPageQuery({
    page,
    size,
    sort,
    filters: { current: current === true || current === 'true' ? true : undefined },
  });
  return api
    .get(`/apartments/${apartmentId}/owners`, { params })
    .then((response) => normalizePageResponse(response.data, params));
}

export function createApartmentOwner(apartmentId, payload = {}) {
  return api
    .post(`/apartments/${apartmentId}/owners`, apartmentOwnerBody(payload))
    .then((response) => response.data);
}

export function updateApartmentOwner(id, payload = {}) {
  return api
    .put(`/apartment-owners/${id}`, apartmentOwnerBody(payload))
    .then((response) => response.data);
}

// --- Excel exports (M2-05 apartments, M2-13 residents) ----------------------
//
// ASSUMPTION: export uses the current list filters with no page/size/sort
// (pagination params must NOT be sent). residence.md gives no example for
// the export parameters or the generated filename, so this shapes only the
// documented filter names (as in listApartments/listResidents), format=xlsx,
// and the Content-Disposition filename.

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
