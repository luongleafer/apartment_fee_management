import React from 'react';
import { Icon } from '@chakra-ui/react';
import {
  MdPerson,
  MdLock,
  MdHome,
  MdPayment,
  MdReceiptLong,
  MdPeople,
  MdLocationCity,
  MdAttachMoney,
} from 'react-icons/md';

// Admin, user Imports
import Profile from 'views/common/Profile';
import Billing from 'views/admin/billing';
import FeeManagement from 'views/admin/fee';
import UserPay from 'views/user/payment';
// Auth Imports
import SignInCentered from 'views/auth/signIn';
import ChangePassword from 'views/auth/changePassword';
import AdminApartment from 'views/admin/apartment';
import UserTable from 'views/admin/user';
import Residence from 'views/admin/residence';
import HomePage from 'views/common/HomePage';
import { ACTIONS } from 'constants/policy';
// Admin routes
export const adminRoutes = [
  {
    name: 'Bảng điều khiển',
    layout: '/admin',
    path: '/dashboard',
    icon: (
      <Icon
        as={MdLocationCity}
        width="20px"
        height="20px"
        color="inherit"
      />
    ),
    component: <HomePage />,
    secondary: true,
  },
  {
    name: 'Hồ sơ',
    layout: '/admin',
    path: '/profile',
    icon: <Icon as={MdPerson} width="20px" height="20px" color="inherit" />,
    component: <Profile />,
  },
  {
    name: 'Quản lý căn hộ',
    layout: '/admin',
    path: '/apartment',
    icon: <Icon as={MdHome} width="20px" height="20px" color="inherit" />,
    component: <AdminApartment />,
  },
  {
    name: 'Quản lý tài khoản',
    layout: '/admin',
    path: '/resident',
    icon: <Icon as={MdPeople} width="20px" height="20px" color="inherit" />,
    component: <UserTable />,
    action: ACTIONS.ACCOUNT_MANAGE,
  },
  {
    name: 'Quản lý cư dân',
    layout: '/admin',
    path: '/residence',
    icon: <Icon as={MdPeople} width="20px" height="20px" color="inherit" />,
    component: <Residence />,
  },
  {
    name: 'Quản lý loại phí và đợt thu',
    layout: '/admin',
    path: '/fee',
    icon: <Icon as={MdAttachMoney} width="20px" height="20px" color="inherit" />,
    component: <FeeManagement />,
    action: ACTIONS.FEE_READ,
  },
  {
    name: 'Công nợ và thanh toán',
    layout: '/admin',
    path: '/bill',
    icon: <Icon as={MdReceiptLong} width="20px" height="20px" color="inherit" />,
    component: <Billing />,
    action: ACTIONS.BILLING_READ,
  },
];

// User routes
export const userRoutes = [
    {
    name: 'Hồ sơ người dùng',
    layout: '/user',
    path: '/profile-user',
    icon: <Icon as={MdPerson} width="20px" height="20px" color="inherit" />,
    component: <Profile />,
  },
  {
    name: 'Trang chủ người dùng',
    layout: '/user',
    path: '/profile',
    icon: <Icon as={MdPerson} width="20px" height="20px" color="inherit" />,
    component: <HomePage />,
  },
  {
    name: 'Dịch vụ thanh toán hóa đơn',
    layout: '/user',
    path: '/payment',
    icon: <Icon as={MdPayment} width="20px" height="20px" color="inherit" />,
    component: <UserPay />,
  },
];

// Auth routes
export const authRoutes = [
  {
    name: 'Đăng nhập',
    layout: '/auth',
    path: '/sign-in',
    icon: <Icon as={MdLock} width="20px" height="20px" color="inherit" />,
    component: <SignInCentered />,
  },
  {
    name: 'Đổi mật khẩu',
    layout: '/auth',
    path: '/change-password',
    component: <ChangePassword />,
  },
];

// Combine all routes
const routes = [...adminRoutes, ...userRoutes, ...authRoutes];

export default routes;
