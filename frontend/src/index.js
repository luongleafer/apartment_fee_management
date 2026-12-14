import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import './assets/css/App.css';

import App from './App';
import queryClient from './queryClient';

// Clear the pre-removal persisted dark choice so no user boots dark forever;
// the forced light config in theme.js still applies if storage is unavailable
// (privacy mode).
try {
  localStorage.removeItem('chakra-ui-color-mode');
} catch (e) {
  /* storage unavailable (privacy mode) — forced light config in theme.js still applies */
}

const root = ReactDOM.createRoot(document.getElementById('root'));

root.render(
  <QueryClientProvider client={queryClient}>
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </QueryClientProvider>,
);
