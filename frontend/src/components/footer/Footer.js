/*eslint-disable*/
import React from 'react';
import {
  Flex,
  Link,
  List,
  ListItem,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';

export default function Footer({ variant = 'admin' }) {
  const isAuth = variant === 'auth';
  const rowBreakpoint = isAuth ? 'lg' : 'xl';
  const textColor = useColorModeValue('gray.400', 'white');
  const linkColor = useColorModeValue(
    isAuth ? { base: 'gray.400', lg: 'white' } : 'gray.400',
    'white'
  );
  const ref = isAuth ? '?ref=horizon-chakra-free' : '';

  return (
    <Flex
      zIndex='3'
      flexDirection={{ base: 'column', [rowBreakpoint]: 'row' }}
      alignItems={{ base: 'center', [rowBreakpoint]: 'start' }}
      justifyContent='space-between'
      px={{ base: '30px', md: isAuth ? '0px' : '50px' }}
      pb='30px'>
      <Text
        color={textColor}
        textAlign={{ base: 'center', [rowBreakpoint]: 'start' }}
        mb={{ base: '20px', [rowBreakpoint]: '0px' }}>
        {' '}
        &copy; {1900 + new Date().getYear()}
        <Text as='span' fontWeight='500' ms='4px'>
          BlueMoon UI. All Rights Reserved.
        </Text>
      </Text>
      <List display='flex'>
        <ListItem
          me={{
            base: '20px',
            md: '44px',
          }}>
          <Link
            fontWeight='500'
            color={linkColor}
            href={`mailto:hello@simmmple.com${ref}`}>
            Support
          </Link>
        </ListItem>
        <ListItem
          me={{
            base: '20px',
            md: '44px',
          }}>
          <Link
            fontWeight='500'
            color={linkColor}
            href={`https://www.simmmple.com/licenses${ref}`}>
            License
          </Link>
        </ListItem>
        <ListItem
          me={{
            base: '20px',
            md: '44px',
          }}>
          <Link
            fontWeight='500'
            color={linkColor}
            href={`https://simmmple.com/terms-of-service${ref}`}>
            Terms of Use
          </Link>
        </ListItem>
        <ListItem>
          <Link
            fontWeight='500'
            color={linkColor}
            href={`https://www.blog.simmmple.com/${ref}`}>
            Blog
          </Link>
        </ListItem>
      </List>
    </Flex>
  );
}
