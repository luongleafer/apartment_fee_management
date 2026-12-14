import React from 'react';
import { NavLink, useLocation } from 'react-router-dom';
// chakra imports
import { Box, Flex, HStack, Text, useColorModeValue } from '@chakra-ui/react';

// Segment-exact match: pathname equals the full route path or continues
// with '/', so e.g. '/admin/users' is not active on '/admin/residence'
// (and vice versa) merely because one is a string prefix of name/path.
export function isActivePath(pathname, fullPath) {
  const current = (pathname || '').toLowerCase();
  const target = (fullPath || '').toLowerCase();
  return current === target || current.startsWith(`${target}/`);
}

export function SidebarLinks(props) {
  //   Chakra color mode
  let location = useLocation();
  let activeColor = useColorModeValue('gray.700', 'white');
  let activeIcon = useColorModeValue('brand.500', 'white');
  let textColor = useColorModeValue('secondaryGray.500', 'white');
  let brandColor = useColorModeValue('brand.500', 'brand.400');

  const { routes } = props;

  // verifies if the route is the active one (segment-exact, see isActivePath)
  const activeRoute = (route) => {
    return isActivePath(location.pathname, `${route.layout}${route.path}`);
  };

  // this function creates the links from the secondary accordions (for example auth -> sign-in -> default)
  const createLinks = (routes) => {
    return routes.map((route, index) => {
      if (route.category) {
        return (
          <React.Fragment key={index}>
            <Text
              fontSize={'md'}
              color={activeColor}
              fontWeight="bold"
              mx="auto"
              ps={{
                sm: '10px',
                xl: '16px',
              }}
              pt="18px"
              pb="12px"
            >
              {route.name}
            </Text>
            {createLinks(route.items)}
          </React.Fragment>
        );
      } else if (
        (route.layout === '/admin' || route.layout === '/auth') &&
        route.icon // Only display routes that have an icon
      ) {
        return (
          <NavLink key={index} to={route.layout + route.path}>
            <Box>
              <HStack
                spacing={activeRoute(route) ? '22px' : '26px'}
                py="5px"
                ps="10px"
              >
                <Flex w="100%" alignItems="center" justifyContent="center">
                  <Box
                    color={activeRoute(route) ? activeIcon : textColor}
                    me="18px"
                  >
                    {route.icon}
                  </Box>
                  <Text
                    me="auto"
                    color={activeRoute(route) ? activeColor : textColor}
                    fontWeight={activeRoute(route) ? 'bold' : 'normal'}
                  >
                    {route.name}
                  </Text>
                </Flex>
                <Box
                  h="36px"
                  w="4px"
                  bg={activeRoute(route) ? brandColor : 'transparent'}
                  borderRadius="5px"
                />
              </HStack>
            </Box>
          </NavLink>
        );
      }
      return null;
    });
  };
  //  BRAND
  return createLinks(routes);
}

export default SidebarLinks;
