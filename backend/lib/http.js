export function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      'content-type': 'application/json; charset=utf-8',
      'cache-control': 'no-store',
      'x-content-type-options': 'nosniff'
    }
  });
}

export async function readJson(request) {
  const length = Number(request.headers.get('content-length') || 0);
  if (length > 16_384) throw new Error('Request body too large.');
  const raw = await request.text();
  if (raw.length > 16_384) throw new Error('Request body too large.');
  if (!raw) return {};
  let body;
  try { body = JSON.parse(raw); } catch { throw new Error('Invalid JSON body.'); }
  if (!body || typeof body !== 'object' || Array.isArray(body)) throw new Error('JSON object required.');
  return body;
}

export function methodNotAllowed(allowed) {
  return json({ error: `Method not allowed. Use ${allowed}.` }, 405);
}

export function serverError(error) {
  // Log the actual message server-side; never leak database connection strings or stack traces.
  console.error('[apex-api]', error?.stack || error);
  return json({ error: 'Internal server error.' }, 500);
}

export function isValidUsername(value) {
  return typeof value === 'string' && /^[a-zA-Z0-9_]{3,18}$/.test(value.trim());
}

export function isValidEmail(value) {
  return typeof value === 'string' && value.length <= 254 && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value);
}
