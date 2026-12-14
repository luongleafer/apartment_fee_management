import theme from './theme';

describe('theme', () => {
  it('forces light color mode', () => {
    // toMatchObject because extendTheme adds cssVarPrefix to theme.config.
    expect(theme.config).toMatchObject({
      initialColorMode: 'light',
      useSystemColorMode: false,
    });
  });

  it('keeps only the light navy 700 token', () => {
    expect(theme.colors.navy).toEqual({ 700: '#1B254B' });
  });
});
