// Chakra imports
import { Portal, Box, useDisclosure } from '@chakra-ui/react';
// Layout components
import Navbar from 'components/navbar/Navbar.js';
import Sidebar from 'components/sidebar/Sidebar.js';
import { SidebarContext } from 'contexts/SidebarContext';
import React, { useState } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { adminRoutes } from 'routes.js';
import { filterAuthorizedRoutes } from 'constants/policy';
import { useMeQuery } from 'hooks/useMe';
import { getStoredUser } from 'services/session';

export const contentWidthFor = (collapsed) =>
  collapsed ? 'calc( 100% - 80px )' : 'calc( 100% - 300px )';

// Custom Chakra theme
export default function Dashboard(props) {
  const { ...rest } = props;
  // states and functions
  const [fixed] = useState(false);
  // toggleSidebar === true means the sidebar is collapsed (icon rail);
  // false means expanded.
  const [toggleSidebar, setToggleSidebar] = useState(false);
  // Segment-exact match: pathname equals layout+path or continues with
  // '/', so '/admin/residence' never matches the '/admin/users' route (or
  // any other route that is only a string prefix of the current path).
  const isRouteActive = (route) => {
    const fullPath = `${route.layout}${route.path}`;
    const { pathname } = window.location;
    return pathname === fullPath || pathname.startsWith(`${fullPath}/`);
  };
  // functions for changing the states from components
  const getActiveRoute = (routes) => {
    let activeRoute = 'Bảng điều khiển';
    for (let i = 0; i < routes.length; i++) {
      if (routes[i].collapse) {
        let collapseActiveRoute = getActiveRoute(routes[i].items);
        if (collapseActiveRoute !== activeRoute) {
          return collapseActiveRoute;
        }
      } else if (routes[i].category) {
        let categoryActiveRoute = getActiveRoute(routes[i].items);
        if (categoryActiveRoute !== activeRoute) {
          return categoryActiveRoute;
        }
      } else {
        if (isRouteActive(routes[i]) && routes[i].layout === '/admin') {
          return routes[i].name;
        }
      }
    }
    return activeRoute;
  };
  const getActiveNavbar = (routes) => {
    let activeNavbar = false;
    for (let i = 0; i < routes.length; i++) {
      if (routes[i].collapse) {
        let collapseActiveNavbar = getActiveNavbar(routes[i].items);
        if (collapseActiveNavbar !== activeNavbar) {
          return collapseActiveNavbar;
        }
      } else if (routes[i].category) {
        let categoryActiveNavbar = getActiveNavbar(routes[i].items);
        if (categoryActiveNavbar !== activeNavbar) {
          return categoryActiveNavbar;
        }
      } else {
        if (isRouteActive(routes[i])) {
          return routes[i].secondary;
        }
      }
    }
    return activeNavbar;
  };
  const getActiveNavbarText = (routes) => {
    let activeNavbar = false;
    for (let i = 0; i < routes.length; i++) {
      if (routes[i].collapse) {
        let collapseActiveNavbar = getActiveNavbarText(routes[i].items);
        if (collapseActiveNavbar !== activeNavbar) {
          return collapseActiveNavbar;
        }
      } else if (routes[i].category) {
        let categoryActiveNavbar = getActiveNavbarText(routes[i].items);
        if (categoryActiveNavbar !== activeNavbar) {
          return categoryActiveNavbar;
        }
      } else {
        if (isRouteActive(routes[i])) {
          return routes[i].messageNavbar;
        }
      }
    }
    return activeNavbar;
  };
  const getRoutes = (routes) => {
    return routes.flatMap((route, key) => {
      if (route.layout === '/admin') {
        return <Route path={route.path} element={route.component} key={key} />;
      }
      return route.collapse ? getRoutes(route.items) : [];
    });
  };
  const { onOpen } = useDisclosure();
  // Role comes from GET /me (fallback: stored user) — never from decoding
  // the JWT. Filtering here removes both the sidebar entry and the
  // registered <Route> for unauthorized roles (e.g. account admin).
  const { data: me } = useMeQuery();
  const currentUser = me || getStoredUser();
  const authorizedRoutes = filterAuthorizedRoutes(
    currentUser?.role,
    adminRoutes,
  );
  const contentWidth = contentWidthFor(toggleSidebar);
  return (
    <Box>
      <Box>
        {/* setToggleSidebar must remain the raw useState setter because
            Sidebar invokes it with an updater function. */}
        <SidebarContext.Provider
          value={{
            toggleSidebar,
            setToggleSidebar,
          }}
        >
          <Sidebar routes={authorizedRoutes} {...rest} />
          <Box
            float="right"
            minHeight="100vh"
            height="100%"
            overflow="auto"
            position="relative"
            maxHeight="100%"
            w={{ base: '100%', xl: contentWidth }}
            maxWidth={{ base: '100%', xl: contentWidth }}
          >
            <Portal>
              <Box>
                <Navbar
                  onOpen={onOpen}
                  routes={authorizedRoutes}
                  logoText={'Bảng điều khiển BlueMoon'}
                  brandText={getActiveRoute(adminRoutes)}
                  secondary={getActiveNavbar(adminRoutes)}
                  message={getActiveNavbarText(adminRoutes)}
                  fixed={fixed}
                  {...rest}
                  collapsed={toggleSidebar}
                />
              </Box>
            </Portal>

            <Box
              mx="auto"
              p={{ base: '20px', md: '30px' }}
              pe="20px"
              minH="100vh"
              pt="50px"
            >
              <Routes>
                {getRoutes(authorizedRoutes)}
                <Route
                  path="/"
                  element={<Navigate to="/admin/dashboard" replace />}
                />
                <Route
                  path="*"
                  element={<Navigate to="/admin/dashboard" replace />}
                />
              </Routes>
            </Box>
          </Box>
        </SidebarContext.Provider>
      </Box>
    </Box>
  );
}
