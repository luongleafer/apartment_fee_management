import {
  Button,
  Flex,
  Icon,
  Menu,
  MenuButton,
  MenuItem,
  MenuList,
  Text,
  useColorMode,
  useColorModeValue,
  useToast,
} from '@chakra-ui/react';
import { FiLogOut, FiUser } from 'react-icons/fi';
import { IoMdMoon, IoMdSunny } from 'react-icons/io';
import { useNavigate } from 'react-router-dom';
import PropTypes from 'prop-types';
// Custom Components
import { SidebarResponsive } from 'components/sidebar/Sidebar';
import routes from 'routes';
import queryClient from 'queryClient';
import { filterAuthorizedRoutes } from 'constants/policy';
import { useMeQuery } from 'hooks/useMe';
import { clearSession, getStoredUser } from 'services/session';

export default function HeaderLinks(props) {
  const { secondary, routes: routesProp } = props;
  // Mobile drawer must not leak ADMIN-only routes (e.g. account admin) to
  // ACCOUNTANT/STAFF. The admin layout passes its already-filtered
  // `authorizedRoutes` down as `routesProp`; when mounted without it, filter
  // the full registry here using GET /me (fallback: stored user) — never
  // decode the JWT. Mirrors layouts/admin/index.js:Dashboard.
  const { data: me } = useMeQuery();
  const currentUser = me || getStoredUser();
  const authorizedRoutes =
    routesProp ?? filterAuthorizedRoutes(currentUser?.role, routes);
  const { colorMode, toggleColorMode } = useColorMode();
  const navigate = useNavigate();
  const toast = useToast();

  // Chakra Color Mode
  const navbarIcon = useColorModeValue('gray.400', 'white');
  const menuBg = useColorModeValue('white', 'navy.800');
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const shadow = useColorModeValue(
    '14px 17px 40px 4px rgba(112, 144, 176, 0.18)',
    '14px 17px 40px 4px rgba(112, 144, 176, 0.06)',
  );

  const handleLogout = async () => {
    try {
      // Clear the session immediately so the token is not usable during a
      // delayed window; never wipe unrelated localStorage keys.
      clearSession();
      queryClient.clear();
      toast({
        title: 'Đăng xuất thành công!',
        description: 'Bạn sẽ được chuyển hướng trong giây lát…',
        status: 'success',
        duration: 2000,
        isClosable: true,
      });
      navigate('/auth/sign-in');
    } catch (error) {
      console.error('Logout Error:', error);
    }
  };

  return (
    <Flex
      w={{ sm: '100%', md: 'auto' }}
      alignItems='center'
      flexDirection='row'
      bg={menuBg}
      flexWrap={secondary ? { base: 'wrap', md: 'nowrap' } : 'unset'}
      p='10px'
      borderRadius='30px'
      boxShadow={shadow}>
      <SidebarResponsive routes={authorizedRoutes} />
      <Button
        variant='no-hover'
        bg='transparent'
        p='0px'
        minW='unset'
        minH='unset'
        h='18px'
        w='max-content'
        onClick={toggleColorMode}>
        <Icon
          me='10px'
          h='18px'
          w='18px'
          color={navbarIcon}
          as={colorMode === 'light' ? IoMdMoon : IoMdSunny}
        />
      </Button>
      <Menu>
        <MenuButton p='0px'>
          <Icon
            mt='4px'
            me='10px'
            as={FiUser}
            color={navbarIcon}
            w='20px'
            h='20px'
          />
        </MenuButton>
        <MenuList
          boxShadow={shadow}
          p='10px'
          mt='10px'
          borderRadius='20px'
          bg={menuBg}
          border='none'
          minW='180px'>
          <MenuItem
            _hover={{ bg: 'none' }}
            _focus={{ bg: 'none' }}
            color='red.400'
            borderRadius='8px'
            px='14px'
            onClick={handleLogout}>
            <Icon as={FiLogOut} me='8px' />
            <Text fontSize='sm' color={textColor}>
              Đăng xuất
            </Text>
          </MenuItem>
        </MenuList>
      </Menu>
    </Flex>
  );
}

HeaderLinks.propTypes = {
  variant: PropTypes.string,
  fixed: PropTypes.bool,
  secondary: PropTypes.bool,
  onOpen: PropTypes.func,
  routes: PropTypes.arrayOf(PropTypes.object),
};
