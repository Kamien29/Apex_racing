import { createHash, randomBytes, scryptSync, timingSafeEqual } from 'node:crypto';
import { db } from './db.js';

export function hashToken(token) {
  return createHash('sha256').update(token).digest('hex');
}

export function hashPassword(password) {
  const salt = randomBytes(16);
  const derived = scryptSync(password, salt, 64);
  return `scrypt$${salt.toString('hex')}$${derived.toString('hex')}`;
}

export function verifyPassword(password, encoded) {
  if (typeof encoded !== 'string') return false;
  const [scheme, saltHex, hashHex] = encoded.split('$');
  if (scheme !== 'scrypt' || !saltHex || !hashHex) return false;
  try {
    const expected = Buffer.from(hashHex, 'hex');
    const actual = scryptSync(password, Buffer.from(saltHex, 'hex'), expected.length);
    return expected.length === actual.length && timingSafeEqual(expected, actual);
  } catch { return false; }
}

export async function createSession(sql, playerId) {
  const token = randomBytes(32).toString('base64url');
  const days = Math.min(90, Math.max(1, Number(process.env.SESSION_DAYS || 30)));
  await sql`
    INSERT INTO player_sessions (player_id, token_hash, expires_at)
    VALUES (${playerId}, ${hashToken(token)}, NOW() + (${days}::text || ' days')::interval)
  `;
  return token;
}

export async function optionalPlayerId(request) {
  const header = request.headers.get('authorization') || '';
  const match = header.match(/^Bearer\s+([A-Za-z0-9_-]{32,})$/i);
  if (!match) return null;
  const sql = db();
  const rows = await sql`
    SELECT p.id
    FROM player_sessions s JOIN players p ON p.id=s.player_id
    WHERE s.token_hash=${hashToken(match[1])} AND s.expires_at > NOW()
    LIMIT 1
  `;
  return rows[0]?.id || null;
}

export async function requirePlayer(request) {
  const playerId = await optionalPlayerId(request);
  if (!playerId) return { error: 'Authentication required.', status: 401 };
  return { playerId };
}
