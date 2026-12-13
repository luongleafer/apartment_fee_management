import api from 'services/apiConfig';
import { buildPageQuery, normalizePageResponse } from 'services/pagination';

// Transport for the residence endpoints in
// docs/knowledge-base/modules/residence.md (all planned backend endpoints,
// built against the documented data tables and mock-verified).
//
// ASSUMPTION (pending owner examples, residence.md line 314 TODO): the
// POST /households body shape documented in the comment on createHousehold
// below, plus the {moveOutDate} move-out body and the residence-change body
// (whose required fields per type ARE documented in residence.md lines
// 185-192). Keep every whitelisted shape in this file only, so a contract
// correction lands in one place.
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
