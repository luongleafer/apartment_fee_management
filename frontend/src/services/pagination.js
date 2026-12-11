// Helpers for the server-side pagination contract documented in
// docs/knowledge-base/04-api-conventions.md:
//   ?page=0&size=20&sort=createdAt,desc
//   { content, page, size, totalElements, totalPages }

export const DEFAULT_PAGE = 0;
export const DEFAULT_PAGE_SIZE = 20;
export const MAX_PAGE_SIZE = 100;

const isBlank = (value) =>
  value === undefined ||
  value === null ||
  (typeof value === 'string' && value.trim() === '') ||
  (Array.isArray(value) && value.length === 0);

const toNonNegativeInt = (value, fallback) => {
  const number = Number(value);
  return Number.isInteger(number) && number >= 0 ? number : fallback;
};

export function normalizePage(value) {
  return toNonNegativeInt(value, DEFAULT_PAGE);
}

export function normalizePageSize(value) {
  const number = Number(value);
  if (!Number.isInteger(number)) return DEFAULT_PAGE_SIZE;
  return Math.min(MAX_PAGE_SIZE, Math.max(1, number));
}

/**
 * Accepts `'createdAt,desc'`, `['createdAt,desc']` or
 * `{ field: 'createdAt', direction: 'desc' }`.
 */
export function normalizeSort(sort) {
  if (typeof sort === 'string' && sort.trim()) return sort.trim();

  if (Array.isArray(sort)) {
    const parts = sort.filter(
      (item) => typeof item === 'string' && item.trim(),
    );
    return parts.length > 0 ? parts.map((item) => item.trim()).join(',') : null;
  }

  if (sort && typeof sort === 'object' && typeof sort.field === 'string') {
    const field = sort.field.trim();
    if (!field) return null;
    const direction = sort.direction === 'asc' ? 'asc' : 'desc';
    return `${field},${direction}`;
  }

  return null;
}

/** Drop empty values so they are not serialized as `?keyword=`. */
export function buildQueryParams(params = {}) {
  return Object.entries(params).reduce((query, [key, value]) => {
    if (isBlank(value)) return query;
    query[key] = typeof value === 'string' ? value.trim() : value;
    return query;
  }, {});
}

/**
 * Build the query object for a paginated list request. Filters are merged in
 * after the paging keys, so they cannot override `page`/`size`/`sort`.
 */
export function buildPageQuery({ page, size, sort, filters = {} } = {}) {
  const query = {
    page: normalizePage(page),
    size: normalizePageSize(size),
  };

  const normalizedSort = normalizeSort(sort);
  if (normalizedSort) query.sort = normalizedSort;

  // Filters can add keywords/statuses, but paging keys always come from the
  // caller's view state, never from a filter object.
  const filterQuery = buildQueryParams(filters);
  delete filterQuery.page;
  delete filterQuery.size;
  delete filterQuery.sort;

  return { ...query, ...filterQuery };
}

/** Normalize a page response; also tolerates a legacy bare array. */
export function normalizePageResponse(data, fallback = {}) {
  const legacyArray = Array.isArray(data);
  const content = legacyArray
    ? data
    : Array.isArray(data?.content)
      ? data.content
      : [];

  const fallbackSize =
    Number(fallback.size) > 0
      ? Number(fallback.size)
      : legacyArray
        ? content.length
        : DEFAULT_PAGE_SIZE;

  const page = toNonNegativeInt(data?.page, normalizePage(fallback.page));
  const size = toNonNegativeInt(data?.size, fallbackSize);
  const totalElements = toNonNegativeInt(
    data?.totalElements,
    content.length,
  );
  const totalPages = toNonNegativeInt(
    data?.totalPages,
    size > 0 ? Math.ceil(totalElements / size) : 0,
  );

  return { content, page, size, totalElements, totalPages };
}

/** 1-based range of the current page, for "1–20 of 135" labels. */
export function getPageRange({ page, size, totalElements } = {}) {
  const currentPage = normalizePage(page);
  const pageSize = normalizePageSize(size);
  const total = toNonNegativeInt(totalElements, 0);

  if (total === 0) return { from: 0, to: 0 };

  const start = currentPage * pageSize;
  return {
    from: Math.min(start + 1, total),
    to: Math.min(start + pageSize, total),
  };
}

export function emptyPage(size = DEFAULT_PAGE_SIZE) {
  return {
    content: [],
    page: DEFAULT_PAGE,
    size: normalizePageSize(size),
    totalElements: 0,
    totalPages: 0,
  };
}
