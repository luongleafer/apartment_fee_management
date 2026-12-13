# src/theme/ — Chakra theme

Parent rules: [../../AGENTS.md](../../AGENTS.md).

## Files

- `theme.js` — `extendTheme({ breakpoints }, globalStyles, badgeStyles,
  buttonStyles, linkStyles, progressStyles, sliderStyles, inputStyles,
  textareaStyles, switchStyles, CardComponent)`. Register any new theme part
  here.
- `styles.js` — color palette and global styles:
  - `brand`/`brandScheme`/`brandTabs` (primary indigo),
  - `secondaryGray`, `navy`, `red`, `blue`, `orange`, `green`, `gray`,
  - body background + `'Be Vietnam Pro'` font.
- `foundations/breakpoints.js` — `sm 320`, `2sm 380`, `md 768`, `lg 960`,
  `xl 1200`, `2xl 1600`, `3xl 1920`.
- `components/` — component style overrides:
  - `button.js` — variants `brand`, `darkBrand`, `lightBrand`, `whiteBrand`,
    `light`, `action`, `setup`. `brand`, `darkBrand` and `lightBrand` all share
    `brandSolid` (intentionally the same palette).
  - `input.js` — `Input`, `NumberInput`, `Select` variants (`main`, `auth`,
    `authSecondary`, `search`, plus select-only variants).
  - `badge.js`, `link.js`, `progress.js`, `slider.js`, `switch.js`,
    `textarea.js`.
- `additions/card/card.js` — `Card` component style (padding, radius,
  background, shadow, column layout).

## Rules

- Use tokens (`brand.500`, `secondaryGray.900`, `navy.800`, …) instead of raw
  hex values in components.
- Support dark mode with `mode(light, dark)` in theme files and
  `useColorModeValue` in components.
- To add a component style, create a file under `components/`, export a
  `components: { ... }` object, and import/register it in `theme.js`.
- The font is loaded in `assets/css/App.css`; changing font family requires
  updating both the Google Fonts import and `styles.js`.
