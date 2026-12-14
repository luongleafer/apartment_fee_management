import React from 'react';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import AuthInput from './AuthInput';

describe('AuthInput', () => {
  it('shows the asterisk when isRequired', () => {
    renderWithProviders(<AuthInput label="Email" isRequired type="email" name="email" />);

    expect(screen.getByText('*')).toBeInTheDocument();
    const input = screen.getByLabelText(/Email/);
    expect(input).toBeRequired();
    expect(input).toHaveAttribute('name', 'email');
  });

  it('shows no asterisk when not required', () => {
    renderWithProviders(<AuthInput label="Email" type="email" />);

    expect(screen.queryByText('*')).not.toBeInTheDocument();
  });

  it('passes type through when not secure (default text and custom email)', () => {
    const { unmount } = renderWithProviders(<AuthInput label="Name" name="name" />);
    expect(screen.getByLabelText(/Name/)).toHaveAttribute('type', 'text');
    unmount();

    renderWithProviders(<AuthInput label="Email" type="email" name="email" />);
    expect(screen.getByLabelText(/Email/)).toHaveAttribute('type', 'email');
  });

  it('starts as password when secure and the eye icon toggles type there and back', () => {
    const { container } = renderWithProviders(
      <AuthInput label="Password" secure name="password" />,
    );

    const input = screen.getByLabelText(/Password/);
    expect(input).toHaveAttribute('type', 'password');

    const eyeToggle = screen.getByRole('button', { name: 'Hiển thị mật khẩu' });
    expect(eyeToggle).not.toBeNull();
    expect(container.querySelector('.chakra-input__right-element svg')).not.toBeNull();

    fireEvent.click(eyeToggle);
    expect(input).toHaveAttribute('type', 'text');
    expect(screen.getByRole('button', { name: 'Ẩn mật khẩu' })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Ẩn mật khẩu' }));
    expect(input).toHaveAttribute('type', 'password');
  });

  it('secure overrides an explicit type prop', () => {
    renderWithProviders(<AuthInput label="Password" secure type="email" name="password" />);

    expect(screen.getByLabelText(/Password/)).toHaveAttribute('type', 'password');
  });

  it('fires onChange for non-secure input', () => {
    const seen = [];
    const onChange = jest.fn((event) =>
      seen.push({ name: event.target.name, value: event.target.value }),
    );
    renderWithProviders(
      <AuthInput label="Email" type="email" name="email" value="" onChange={onChange} />,
    );

    fireEvent.change(screen.getByLabelText(/Email/), {
      target: { name: 'email', value: 'a@b.com' },
    });

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(seen).toEqual([{ name: 'email', value: 'a@b.com' }]);
  });
});
