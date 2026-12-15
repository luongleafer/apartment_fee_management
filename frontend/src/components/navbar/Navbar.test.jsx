import { navbarWidths } from './Navbar';

describe('navbarWidths', () => {
  it('returns the collapsed xl/2xl widths', () => {
    expect(navbarWidths(true)).toEqual({
      xl: 'calc(100vw - 130px)',
      '2xl': 'calc(100vw - 145px)',
    });
  });

  it('returns the expanded xl/2xl widths', () => {
    expect(navbarWidths(false)).toEqual({
      xl: 'calc(100vw - 350px)',
      '2xl': 'calc(100vw - 365px)',
    });
  });
});
