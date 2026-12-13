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
} from 'react-icons/md';

// Admin, user Imports
import Profile from 'views/common/Profile';
import Bill from "views/admin/bill";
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
    name: 'Admin Main Dashboard',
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
    name: 'Profile',
    layout: '/admin',
    path: '/profile',
    icon: <Icon as={MdPerson} width="20px" height="20px" color="inherit" />,
    component: <Profile />,
  },
  {
    name: 'Apartment Management',
    layout: '/admin',
    path: '/apartment',
    icon: <Icon as={MdHome} width="20px" height="20px" color="inherit" />,
    component: <AdminApartment />,
  },
  {
    name: 'Account Management',
    layout: '/admin',
    path: '/resident',
    icon: <Icon as={MdPeople} width="20px" height="20px" color="inherit" />,
    component: <UserTable />,
    action: ACTIONS.ACCOUNT_MANAGE,
  },
  {
    name: 'Residence Management',
    layout: '/admin',
    path: '/residence',
    icon: <Icon as={MdPeople} width="20px" height="20px" color="inherit" />,
    component: <Residence />,
  },
  {
    name: 'Bill Management',
    layout: '/admin',
    path: '/bill',
    icon: <Icon as={MdReceiptLong} width="20px" height="20px" color="inherit" />,
    component: <Bill />,
  },
];

// User routes
export const userRoutes = [
    {
    name: 'User Profile',
    layout: '/user',
    path: '/profile-user',
    icon: <Icon as={MdPerson} width="20px" height="20px" color="inherit" />,
    component: <Profile />,
  },
  {
    name: 'User Homepage',
    layout: '/user',
    path: '/profile',
    icon: <Icon as={MdPerson} width="20px" height="20px" color="inherit" />,
    component: <HomePage />,
  },
  {
    name: 'Bill Payment Service',
    layout: '/user',
    path: '/payment',
    icon: <Icon as={MdPayment} width="20px" height="20px" color="inherit" />,
    component: <UserPay />,
  },
];

// Auth routes
export const authRoutes = [
  {
    name: 'Sign In',
    layout: '/auth',
    path: '/sign-in',
    icon: <Icon as={MdLock} width="20px" height="20px" color="inherit" />,
    component: <SignInCentered />,
  },
  {
    name: 'Change Password',
    layout: '/auth',
    path: '/change-password',
    component: <ChangePassword />,
  },
];

// Combine all routes
const routes = [...adminRoutes, ...userRoutes, ...authRoutes];

export default routes;
