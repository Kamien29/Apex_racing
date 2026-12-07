import test from 'node:test';
import assert from 'node:assert/strict';
import { isValidEmail, isValidUsername, json, readJson } from '../lib/http.js';

test('driver tags accept 3–18 safe characters', () => {
  assert.equal(isValidUsername('Apex_42'), true);
  assert.equal(isValidUsername('ab'), false);
  assert.equal(isValidUsername('tag with spaces'), false);
  assert.equal(isValidUsername('this_driver_tag_is_far_too_long'), false);
});

test('email validation rejects malformed and oversized values', () => {
  assert.equal(isValidEmail('driver@example.com'), true);
  assert.equal(isValidEmail('not-an-email'), false);
  assert.equal(isValidEmail('x'.repeat(250) + '@x.com'), false);
});

test('JSON request parsing accepts an object', async () => {
  const request = new Request('https://api.example.test/profile', {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify({ username: 'ApexDriver' })
  });
  assert.deepEqual(await readJson(request), { username: 'ApexDriver' });
});

test('JSON request parsing rejects invalid, non-object and oversized bodies', async () => {
  const invalid = new Request('https://api.example.test/test', { method: 'POST', body: '{bad' });
  await assert.rejects(readJson(invalid), /Invalid JSON/);

  const array = new Request('https://api.example.test/test', { method: 'POST', body: '[1,2]' });
  await assert.rejects(readJson(array), /JSON object required/);

  const huge = new Request('https://api.example.test/test', { method: 'POST', body: 'x'.repeat(17000) });
  await assert.rejects(readJson(huge), /too large/);
});

test('JSON response is no-store and carries the requested status', async () => {
  const response = json({ ok: true }, 201);
  assert.equal(response.status, 201);
  assert.equal(response.headers.get('cache-control'), 'no-store');
  assert.deepEqual(await response.json(), { ok: true });
});
