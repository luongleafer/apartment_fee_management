import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import FormErrors from './FormErrors';

describe('FormErrors', () => {
  it.each([
    ['undefined', undefined],
    ['null', null],
    ['an empty string', ''],
    ['an empty array', []],
  ])('renders nothing for %s', (_label, errors) => {
    const { container } = renderWithProviders(<FormErrors errors={errors} />);

    // Chakra injects its hidden #__chakra_env span, so assert on content:
    // no .chakra-text elements and no rendered box content.
    expect(container.querySelectorAll('.chakra-text')).toHaveLength(0);
    expect(container.textContent).toBe('');
  });

  it('renders a single string once', () => {
    renderWithProviders(<FormErrors errors="Something went wrong" />);

    expect(screen.getByText('Something went wrong')).toBeInTheDocument();
  });

  it('renders every item of an array', () => {
    const errors = ['Full name is required', 'Apartment is required'];

    renderWithProviders(<FormErrors errors={errors} />);

    errors.forEach((message) => {
      expect(screen.getByText(message)).toBeInTheDocument();
    });
    expect(screen.getAllByText(/is required$/)).toHaveLength(2);
  });

  it('renders errors[] objects as "field: message"', () => {
    renderWithProviders(
      <FormErrors
        errors={[
          { field: 'email', message: 'Email không hợp lệ' },
          { field: 'phone', message: 'Số điện thoại phải đủ 10 chữ số' },
        ]}
      />,
    );

    expect(screen.getByText('email: Email không hợp lệ')).toBeInTheDocument();
    expect(screen.getByText('phone: Số điện thoại phải đủ 10 chữ số')).toBeInTheDocument();
  });

  it('renders a fieldErrors object one line per field', () => {
    renderWithProviders(
      <FormErrors errors={{ currentPassword: 'Mật khẩu hiện tại không đúng' }} />,
    );

    expect(
      screen.getByText('currentPassword: Mật khẩu hiện tại không đúng'),
    ).toBeInTheDocument();
  });

  it('renders an errors[] entry without a field as just the message', () => {
    renderWithProviders(<FormErrors errors={[{ field: null, message: 'Boom' }]} />);

    expect(screen.getByText('Boom')).toBeInTheDocument();
  });
});
