import React, { useContext, useState } from 'react';
import { SidebarContext } from 'contexts/SidebarContext';

// chakra imports
import {
  Box,
  Flex,
  Drawer,
  DrawerBody,
  Icon,
  useColorModeValue,
  DrawerOverlay,
  useDisclosure,
  DrawerContent,
  DrawerCloseButton,
  IconButton,
} from '@chakra-ui/react';
import Content from 'components/sidebar/components/Content';
import {
  renderThumb,
  renderTrack,
  renderView,
} from 'components/scrollbar/Scrollbar';
import { Scrollbars } from 'react-custom-scrollbars-2';
import PropTypes from 'prop-types';

// Assets
import {
  IoChevronBackOutline,
  IoChevronForwardOutline,
  IoMenuOutline,
} from 'react-icons/io5';

function Sidebar(props) {
  const { routes } = props;
  const [internalCollapsed, setInternalCollapsed] = useState(false);
  // External mode when a layout provides SidebarContext: toggleSidebar
  // === true means the sidebar is collapsed (icon rail). Without a
  // provider, fall back to the internal state above.
  const sidebarContext = useContext(SidebarContext);
  const external =
    sidebarContext &&
    typeof sidebarContext.setToggleSidebar === 'function';
  const collapsed = external
    ? sidebarContext.toggleSidebar
    : internalCollapsed;
  const setCollapsed = external
    ? sidebarContext.setToggleSidebar
    : setInternalCollapsed;

  let shadow = useColorModeValue(
    '14px 17px 40px 4px rgba(112, 144, 176, 0.08)',
    'unset',
  );
  // Chakra Color Mode
  let sidebarBg = useColorModeValue('white', 'navy.800');
  let sidebarMargins = '0px';

  // SIDEBAR
  return (
    <Box
      display={{ sm: 'none', xl: 'block' }}
      w="100%"
      position="fixed"
      minH="100%"
    >
      <Box
        id="bluemoon-sidebar"
        bg={sidebarBg}
        w={collapsed ? '80px' : '300px'}
        h="100vh"
        m={sidebarMargins}
        minH="100%"
        overflowX="hidden"
        boxShadow={shadow}
        position="relative"
      >
        <Scrollbars
          autoHide
          renderTrackVertical={renderTrack}
          renderThumbVertical={renderThumb}
          renderView={renderView}
        >
          <Content routes={routes} collapsed={collapsed} />
        </Scrollbars>
        <IconButton
          aria-label={collapsed ? 'Mở rộng thanh bên' : 'Thu gọn thanh bên'}
          aria-expanded={!collapsed}
          aria-controls="bluemoon-sidebar"
          icon={
            <Icon
              as={collapsed ? IoChevronForwardOutline : IoChevronBackOutline}
              w="24px"
              h="24px"
            />
          }
          size="md"
          borderRadius="full"
          bg={sidebarBg}
          boxShadow={shadow}
          position="absolute"
          top="16px"
          right={collapsed ? '20px' : '8px'}
          zIndex="10"
          onClick={() => setCollapsed((prev) => !prev)}
        />
      </Box>
    </Box>
  );
}

// FUNCTIONS
export function SidebarResponsive(props) {
  let sidebarBackgroundColor = useColorModeValue('white', 'navy.800');
  let menuColor = useColorModeValue('gray.400', 'white');
  // // SIDEBAR
  const { isOpen, onOpen, onClose } = useDisclosure();
  const btnRef = React.useRef();

  const { routes } = props;
  // let isWindows = navigator.platform.startsWith("Win");
  //  BRAND

  return (
    <Flex display={{ sm: 'flex', xl: 'none' }} alignItems="center">
      <Flex ref={btnRef} w="max-content" h="max-content" onClick={onOpen}>
        <Icon
          as={IoMenuOutline}
          color={menuColor}
          my="auto"
          w="20px"
          h="20px"
          me="10px"
          _hover={{ cursor: 'pointer' }}
        />
      </Flex>
      <Drawer
        isOpen={isOpen}
        onClose={onClose}
        placement="left"
        finalFocusRef={btnRef}
      >
        <DrawerOverlay />
        <DrawerContent w="285px" maxW="285px" bg={sidebarBackgroundColor}>
          <DrawerCloseButton
            zIndex="3"
            onClose={onClose}
            _focus={{ boxShadow: 'none' }}
            _hover={{ boxShadow: 'none' }}
          />
          <DrawerBody maxW="285px" px="0rem" pb="0">
            <Scrollbars
              autoHide
              renderTrackVertical={renderTrack}
              renderThumbVertical={renderThumb}
              renderView={renderView}
            >
              <Content routes={routes} />
            </Scrollbars>
          </DrawerBody>
        </DrawerContent>
      </Drawer>
    </Flex>
  );
}
// PROPS

Sidebar.propTypes = {
  logoText: PropTypes.string,
  routes: PropTypes.arrayOf(PropTypes.object),
  variant: PropTypes.string,
};

export default Sidebar;
