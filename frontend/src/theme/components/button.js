import { mode } from "@chakra-ui/theme-tools";

/**
 * Shared colors for the solid brand buttons. Both `brand` (used by the login
 * screen) and `darkBrand` (default ActionButton) intentionally resolve to the
 * exact same palette so they behave identically and neither can become darker
 * than the other.
 */
const brandSolid = (props) => ({
  bg: mode("brand.500", "brand.400")(props),
  color: "white",
  _focus: {
    bg: mode("brand.500", "brand.400")(props),
  },
  _active: {
    bg: mode("brand.700", "brand.600")(props),
  },
  _hover: {
    bg: mode("brand.600", "brand.500")(props),
    _disabled: {
      bg: mode("brand.500", "brand.400")(props),
    },
  },
});

/**
 * Button interaction rules:
 * - resting state   -> base background
 * - hover           -> one step darker
 * - active (click)  -> one more step darker
 * - focus           -> back to the resting background (no lingering dark state)
 * - disabled        -> keeps the resting background (does not react on hover)
 *
 * `whiteBrand` is the light/secondary button used by modal Cancel/Close/Reset
 * actions. It used to be referenced by ActionButton but was never defined.
 */
export const buttonStyles = {
  components: {
    Button: {
      baseStyle: {
        borderRadius: "16px",
        boxShadow: "45px 76px 113px 7px rgba(112, 144, 176, 0.08)",
        transition: ".25s all ease",
        boxSizing: "border-box",
        _focus: {
          boxShadow: "none",
        },
        _active: {
          boxShadow: "none",
        },
      },
      variants: {
        outline: () => ({
          borderRadius: "16px",
        }),
        brand: brandSolid,
        darkBrand: brandSolid,
        lightBrand: brandSolid,
        whiteBrand: (props) => ({
          bg: mode("white", "whiteAlpha.100")(props),
          color: mode("secondaryGray.900", "white")(props),
          border: "1px solid",
          borderColor: mode("secondaryGray.400", "whiteAlpha.200")(props),
          _focus: {
            bg: mode("white", "whiteAlpha.100")(props),
          },
          _active: {
            bg: mode("secondaryGray.200", "whiteAlpha.300")(props),
          },
          _hover: {
            bg: mode("secondaryGray.400", "whiteAlpha.200")(props),
            _disabled: {
              bg: mode("white", "whiteAlpha.100")(props),
            },
          },
        }),
        light: (props) => ({
          bg: mode("secondaryGray.300", "whiteAlpha.100")(props),
          color: mode("secondaryGray.900", "white")(props),
          _focus: {
            bg: mode("secondaryGray.300", "whiteAlpha.100")(props),
          },
          _active: {
            bg: mode("secondaryGray.200", "whiteAlpha.300")(props),
          },
          _hover: {
            bg: mode("secondaryGray.400", "whiteAlpha.200")(props),
            _disabled: {
              bg: mode("secondaryGray.300", "whiteAlpha.100")(props),
            },
          },
        }),
        action: (props) => ({
          fontWeight: "500",
          borderRadius: "50px",
          bg: mode("secondaryGray.300", "brand.400")(props),
          color: mode("brand.500", "white")(props),
          _focus: {
            bg: mode("secondaryGray.300", "brand.400")(props),
          },
          _active: {
            bg: mode("secondaryGray.200", "brand.600")(props),
          },
          _hover: {
            bg: mode("secondaryGray.400", "brand.500")(props),
            _disabled: {
              bg: mode("secondaryGray.300", "brand.400")(props),
            },
          },
        }),
        setup: (props) => ({
          fontWeight: "500",
          borderRadius: "50px",
          bg: mode("transparent", "brand.400")(props),
          border: mode("1px solid", "0px solid")(props),
          borderColor: mode("secondaryGray.400", "transparent")(props),
          color: mode("secondaryGray.900", "white")(props),
          _focus: {
            bg: mode("transparent", "brand.400")(props),
          },
          _active: {
            bg: mode("secondaryGray.200", "brand.600")(props),
          },
          _hover: {
            bg: mode("secondaryGray.100", "brand.500")(props),
            _disabled: {
              bg: mode("transparent", "brand.400")(props),
            },
          },
        }),
      },
    },
  },
};
