import {
  DEFAULT_PAGE,
  DEFAULT_PAGE_SIZE,
  MAX_PAGE_SIZE,
  buildPageQuery,
  buildQueryParams,
  emptyPage,
  getPageRange,
  normalizePage,
  normalizePageResponse,
  normalizePageSize,
  normalizeSort,
} from './pagination';

describe('page normalization', () => {
  it('falls back to page 0 for invalid pages', () => {
    expect(normalizePage()).toBe(0);
    expect(normalizePage('3')).toBe(3);
    expect(normalizePage(1.5)).toBe(0);
    expect(normalizePage(-2)).toBe(0);
  });

  it('keeps sizes between 1 and the contract maximum', () => {
    expect(normalizePageSize()).toBe(DEFAULT_PAGE_SIZE);
    expect(normalizePageSize('abc')).toBe(DEFAULT_PAGE_SIZE);
    expect(normalizePageSize(1.5)).toBe(DEFAULT_PAGE_SIZE);
    expect(normalizePageSize(0)).toBe(1);
    expect(normalizePageSize(-5)).toBe(1);
    expect(normalizePageSize(MAX_PAGE_SIZE)).toBe(MAX_PAGE_SIZE);
    expect(normalizePageSize(MAX_PAGE_SIZE + 1)).toBe(MAX_PAGE_SIZE);
  });
});

describe('buildPageQuery', () => {
  it('defaults to page 0 and size 20', () => {
    expect(buildPageQuery()).toEqual({ page: 0, size: 20 });
    expect(DEFAULT_PAGE).toBe(0);
    expect(DEFAULT_PAGE_SIZE).toBe(20);
  });

  it('clamps size to the contract maximum and rejects negative pages', () => {
    const query = buildPageQuery({ page: -3, size: 500 });

    expect(query.page).toBe(0);
    expect(query.size).toBe(MAX_PAGE_SIZE);
  });

  it('serializes sort and drops empty filters', () => {
    const query = buildPageQuery({
      page: 2,
      size: 20,
      sort: { field: 'createdAt', direction: 'desc' },
      filters: {
        keyword: '1203',
        status: '',
        role: null,
        unused: undefined,
      },
    });

    expect(query).toEqual({
      page: 2,
      size: 20,
      sort: 'createdAt,desc',
      keyword: '1203',
    });
  });

  it('keeps filters from overriding paging keys', () => {
    const query = buildPageQuery({
      page: 1,
      size: 50,
      filters: { page: 9, size: 999, status: 'ACTIVE' },
    });

    expect(query.page).toBe(1);
    expect(query.size).toBe(50);
    expect(query.status).toBe('ACTIVE');
  });

  it('drops sort/page/size smuggled through the filter object', () => {
    expect(
      buildPageQuery({
        page: 1,
        size: 10,
        sort: { field: 'fullName', direction: 'asc' },
        filters: { page: 9, size: 999, sort: 'hacked,asc', status: 'ACTIVE' },
      }),
    ).toEqual({
      page: 1,
      size: 10,
      sort: 'fullName,asc',
      status: 'ACTIVE',
    });

    expect(
      buildPageQuery({ filters: { sort: 'hacked,asc', status: 'ACTIVE' } }),
    ).toEqual({ page: 0, size: 20, status: 'ACTIVE' });
  });
});

describe('query and sort helpers', () => {
  it('trims strings and removes blanks', () => {
    expect(
      buildQueryParams({ keyword: ' 1203 ', empty: '', list: [] }),
    ).toEqual({ keyword: '1203' });
    expect(buildQueryParams()).toEqual({});
  });

  it('keeps falsy-but-meaningful values', () => {
    expect(
      buildQueryParams({
        page: 0,
        active: false,
        total: 0,
        missing: null,
        absent: undefined,
      }),
    ).toEqual({ page: 0, active: false, total: 0 });
  });

  it('normalizes the documented sort formats', () => {
    expect(normalizeSort('createdAt,desc')).toBe('createdAt,desc');
    expect(normalizeSort(['createdAt,desc'])).toBe('createdAt,desc');
    expect(normalizeSort({ field: 'fullName' })).toBe('fullName,desc');
    expect(normalizeSort({ field: 'fullName', direction: 'asc' })).toBe(
      'fullName,asc',
    );
    expect(normalizeSort({ field: '   ' })).toBeNull();
    expect(normalizeSort('')).toBeNull();
    expect(normalizeSort([])).toBeNull();
    expect(normalizeSort(null)).toBeNull();
  });
});

describe('normalizePageResponse', () => {
  it('keeps a documented page response intact', () => {
    const response = normalizePageResponse({
      content: [{ id: 1 }],
      page: 1,
      size: 20,
      totalElements: 21,
      totalPages: 2,
    });

    expect(response).toEqual({
      content: [{ id: 1 }],
      page: 1,
      size: 20,
      totalElements: 21,
      totalPages: 2,
    });
  });

  it('derives missing totals from the content and size', () => {
    const response = normalizePageResponse({
      content: [{ id: 1 }, { id: 2 }, { id: 3 }],
      page: 0,
      size: 2,
    });

    expect(response.totalElements).toBe(3);
    expect(response.totalPages).toBe(2);
  });

  it('tolerates a legacy bare array', () => {
    const response = normalizePageResponse([{ id: 1 }, { id: 2 }], {
      page: 0,
      size: 20,
    });

    expect(response.content).toHaveLength(2);
    expect(response.totalElements).toBe(2);
    expect(response.page).toBe(0);
  });

  it('derives the page size from a legacy bare array', () => {
    const response = normalizePageResponse([{ id: 1 }, { id: 2 }]);

    expect(response.size).toBe(2);
    expect(response.totalElements).toBe(2);
    expect(response.totalPages).toBe(1);
  });

  it('returns an empty page for missing data', () => {
    expect(normalizePageResponse(null)).toEqual(emptyPage());
  });

  it('applies the fallback page and size to missing data', () => {
    expect(normalizePageResponse(null, { page: 2, size: 10 })).toEqual({
      content: [],
      page: 2,
      size: 10,
      totalElements: 0,
      totalPages: 0,
    });
  });

  it('clamps the empty-page size to the contract range', () => {
    expect(emptyPage(MAX_PAGE_SIZE + 1).size).toBe(MAX_PAGE_SIZE);
    expect(emptyPage(0).size).toBe(1);
  });

  it('returns no pages when the reported size is zero', () => {
    expect(normalizePageResponse({ content: [], size: 0 })).toEqual({
      content: [],
      page: 0,
      size: 0,
      totalElements: 0,
      totalPages: 0,
    });
  });
});

describe('getPageRange', () => {
  it('returns a 1-based range', () => {
    expect(getPageRange({ page: 0, size: 20, totalElements: 135 })).toEqual({
      from: 1,
      to: 20,
    });
    expect(getPageRange({ page: 6, size: 20, totalElements: 135 })).toEqual({
      from: 121,
      to: 135,
    });
  });

  it('clamps the last page to the total and defaults missing arguments', () => {
    expect(getPageRange({ page: 0, size: 100, totalElements: 135 })).toEqual({
      from: 1,
      to: 100,
    });
    expect(getPageRange({ page: 0, size: 20, totalElements: 5 })).toEqual({
      from: 1,
      to: 5,
    });
    expect(getPageRange()).toEqual({ from: 0, to: 0 });
  });

  it('returns zeros for an empty list', () => {
    expect(getPageRange({ page: 0, size: 20, totalElements: 0 })).toEqual({
      from: 0,
      to: 0,
    });
  });
});
