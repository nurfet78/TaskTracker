import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';
import { resetCsrfToken, setUnauthorizedHandler } from '../src/lib/api-client';

afterEach(() => {
  cleanup();
  resetCsrfToken();
  setUnauthorizedHandler(null);
});
