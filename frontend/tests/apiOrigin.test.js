import test from 'node:test';
import assert from 'node:assert/strict';
import { normalizeApiOrigin } from '../src/config/apiOrigin.js';

test('local development defaults to the Spring API', () => {
  assert.equal(normalizeApiOrigin(undefined), 'http://localhost:8080');
  assert.equal(normalizeApiOrigin('  '), 'http://localhost:8080');
});

test('a configured origin is used and trailing slashes are normalized', () => {
  assert.equal(normalizeApiOrigin(' https://example.com/// '), 'https://example.com');
});
