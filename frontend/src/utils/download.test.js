import { saveBlobAsFile } from './download';

describe('saveBlobAsFile', () => {
  let createObjectURL;
  let revokeObjectURL;
  let clickSpy;
  let originalCreateObjectURL;
  let originalRevokeObjectURL;

  beforeAll(() => {
    originalCreateObjectURL = URL.createObjectURL;
    originalRevokeObjectURL = URL.revokeObjectURL;
  });

  beforeEach(() => {
    jest.useFakeTimers();
    createObjectURL = jest.fn(() => 'blob:mock-url');
    revokeObjectURL = jest.fn();
    URL.createObjectURL = createObjectURL;
    URL.revokeObjectURL = revokeObjectURL;
    clickSpy = jest
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => {});
  });

  afterEach(() => {
    jest.useRealTimers();
    jest.restoreAllMocks();
    // Plain assignments are not undone by restoreAllMocks: restore the
    // original URL helpers explicitly for test isolation.
    URL.createObjectURL = originalCreateObjectURL;
    URL.revokeObjectURL = originalRevokeObjectURL;
    document.body.innerHTML = '';
  });

  it('creates an object URL, clicks a temporary anchor with download=filename, removes it and revokes the URL', () => {
    const blob = new Blob(['xlsx'], {
      type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    });

    saveBlobAsFile(blob, 'apartments.xlsx');

    expect(createObjectURL).toHaveBeenCalledWith(blob);
    expect(clickSpy).toHaveBeenCalledTimes(1);
    // saveBlobAsFile defers revokeObjectURL via setTimeout(0) after click().
    jest.runAllTimers();
    expect(revokeObjectURL).toHaveBeenCalledWith('blob:mock-url');
    // Anchor was removed from the document.
    expect(document.querySelector('a[download="apartments.xlsx"]')).toBeNull();
  });

  it('sets href to the mocked object URL and download to the filename on the clicked anchor', () => {
    const seen = [];
    clickSpy.mockImplementation(function () {
      seen.push({ href: this.href, download: this.download });
    });

    saveBlobAsFile(new Blob(['x']), 'residents.xlsx');

    expect(seen).toEqual([{ href: 'blob:mock-url', download: 'residents.xlsx' }]);
  });

  it('does nothing for a missing blob', () => {
    saveBlobAsFile(null, 'apartments.xlsx');
    expect(createObjectURL).not.toHaveBeenCalled();
    expect(clickSpy).not.toHaveBeenCalled();
  });
});
