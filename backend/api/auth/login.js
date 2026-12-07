import { db } from '../../lib/db.js';
import { createSession, verifyPassword } from '../../lib/auth.js';
import { json, readJson, serverError, isValidEmail } from '../../lib/http.js';

export async function POST(request) {
  try {
    const body = await readJson(request);
    const email = String(body.email || '').trim().toLowerCase();
    const password = String(body.password || '');
    if (!isValidEmail(email) || password.length < 1 || password.length > 128) return json({ error: 'Invalid e-mail or password.' }, 400);
    const sql = db();
    const rows = await sql`SELECT id,email,username,password_hash,xp,credits FROM players WHERE email=${email} AND is_guest=FALSE LIMIT 1`;
    if (!rows[0] || !verifyPassword(password, rows[0].password_hash)) return json({ error: 'Invalid e-mail or password.' }, 401);
    const player = rows[0]; delete player.password_hash;
    const token = await createSession(sql, player.id);
    return json({ token, player, accountType: 'registered' });
  } catch (error) {
    if (error?.message?.includes('Request body') || error?.message?.includes('Invalid JSON')) return json({ error: error.message }, 400);
    return serverError(error);
  }
}
