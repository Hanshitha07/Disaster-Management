import assert from 'node:assert/strict';
import { Readable } from 'node:stream';
import { test } from 'node:test';
import { handleApiRequest } from './handlers.mjs';

function createRequest(url, body) {
  const request = Readable.from([Buffer.from(JSON.stringify(body))]);
  request.method = 'POST';
  request.url = url;
  return request;
}

function createResponse() {
  return {
    headers: {},
    statusCode: 200,
    body: '',
    setHeader(name, value) {
      this.headers[name] = value;
    },
    end(body) {
      this.body = body;
    },
  };
}

test('rescue registration fails closed when the server access code is missing', async () => {
  const response = createResponse();
  await handleApiRequest(
    createRequest('/api/register-rescue-member', { accessCode: 'any' }),
    response,
    {}
  );

  assert.equal(response.statusCode, 503);
  assert.deepEqual(JSON.parse(response.body), { error: 'MISSING_TEAM_ACCESS_CODE' });
});

test('rescue registration rejects an invalid access code before Firebase Admin access', async () => {
  const response = createResponse();
  await handleApiRequest(
    createRequest('/api/register-rescue-member', { accessCode: 'incorrect' }),
    response,
    { TEAM_ACCESS_CODE: 'configured-secret' }
  );

  assert.equal(response.statusCode, 403);
  assert.deepEqual(JSON.parse(response.body), { error: 'INVALID_ACCESS_CODE' });
});

test('team-code verification does not fall back to client-readable Firestore config', async () => {
  const response = createResponse();
  await handleApiRequest(
    createRequest('/api/verify-team-code', { code: 'incorrect' }),
    response,
    { TEAM_ACCESS_CODE: 'configured-secret' }
  );

  assert.equal(response.statusCode, 403);
  assert.deepEqual(JSON.parse(response.body), {
    ok: false,
    error: 'INVALID_ACCESS_CODE',
  });
});
