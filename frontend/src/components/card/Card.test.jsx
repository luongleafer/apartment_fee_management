import React from 'react';
import { screen } from '@testing-library/react';
import { renderWithProviders } from 'test/renderWithProviders';
import Card from './Card';

describe('Card', () => {
  it('renders children', () => {
    renderWithProviders(
      <Card>
        <p>Card body content</p>
      </Card>,
    );

    expect(screen.getByText('Card body content')).toBeInTheDocument();
  });

  it('forwards extra props to the underlying Box element', () => {
    renderWithProviders(
      <Card id="summary-card" data-testid="summary-card">
        <p>Summary</p>
      </Card>,
    );

    const card = screen.getByTestId('summary-card');
    expect(card).toHaveAttribute('id', 'summary-card');
    expect(card).toContainElement(screen.getByText('Summary'));
  });

  it('consumes the variant prop instead of leaking it to the DOM', () => {
    // theme/additions/card/card.js defines only baseStyle, no named variants,
    // so variant is destructured for useStyleConfig and must not reach the Box.
    renderWithProviders(
      <Card variant={undefined} data-testid="plain-card">
        Plain card
      </Card>,
    );

    const card = screen.getByTestId('plain-card');
    expect(card).toBeInTheDocument();
    expect(card).not.toHaveAttribute('variant');
    expect(card).toHaveTextContent('Plain card');
  });
});
