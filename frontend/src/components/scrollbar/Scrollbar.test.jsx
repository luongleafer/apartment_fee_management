import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import { renderTrack, renderThumb, renderView } from './Scrollbar';

describe('Scrollbar render helpers', () => {
  it('renderTrack applies its own styles over passed style and forwards props', () => {
    renderWithProviders(
      renderTrack({
        style: { width: 99, opacity: 0.5, zIndex: 5 },
        id: 'track-el',
        'data-testid': 'track',
      }),
    );

    const track = screen.getByTestId('track');
    expect(track).toHaveAttribute('id', 'track-el');
    // Component styles win on conflicts (width/opacity), passed values survive otherwise.
    expect(track.style.width).toBe('6px');
    expect(track.style.opacity).toBe('0');
    expect(track.style.position).toBe('absolute');
    expect(track.style.background).toBe('transparent');
    expect(track.style.zIndex).toBe('5');
    expect(track.style.right).toBe('0px');
    expect(track.style.top).toBe('2px');
  });

  it('renderThumb applies its own background/borderRadius over passed style', () => {
    renderWithProviders(
      renderThumb({
        style: { background: 'red', opacity: 0.7 },
        'data-testid': 'thumb',
      }),
    );

    const thumb = screen.getByTestId('thumb');
    expect(thumb.style.background).toBe('rgba(222, 222, 222, 0.1)');
    expect(thumb.style.borderRadius).toBe('15px');
    expect(thumb.style.opacity).toBe('0.7');
  });

  it('renderView renders a Box with marginBottom -22 winning over passed style, forwarding children/props', () => {
    renderWithProviders(
      renderView({
        style: { marginBottom: 10 },
        id: 'view-el',
        'data-testid': 'view',
        children: <span>Scrollable content</span>,
      }),
    );

    const view = screen.getByTestId('view');
    expect(view).toHaveAttribute('id', 'view-el');
    expect(view.style.marginBottom).toBe('-22px');
    expect(screen.getByText('Scrollable content')).toBeInTheDocument();
    expect(view).toContainElement(screen.getByText('Scrollable content'));
  });
});
